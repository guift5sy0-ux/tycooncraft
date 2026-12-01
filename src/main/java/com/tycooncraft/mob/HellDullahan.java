package com.tycooncraft.mob;

import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.vehicle.HellBikeEntity;
import com.tycooncraft.vehicle.VehicleHooks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * v0.40: 헬 듀라한 — 머리 없는 지옥 기사가 헬파이어 바이크를 몰고 다님.
 * 네더 용암 바다의 스트라이더 중 약 10%가 이 녀석으로 바뀌어 나타남.
 * - 바이크를 타고 있으면: 플레이어를 향해 달려와 들이받고(불붙음) 지나쳐 돌아와 또 돌진.
 *   스쳐 지나갈 때는 낫 같은 칼로 베고, 뒤쪽에 적이 있으면 배기구 불기둥(포효).
 * - 왼손에는 자기 투구 머리를 들고 다님 (렌더러), 잘린 목에서 영혼불이 피어오름.
 * - 쓰러지면 바이크도 같이 불타 사라짐 (0.1% 확률로 헬파이어 바이크 아이템).
 * - 바이크를 잃으면 걸어서 칼싸움.
 */
public class HellDullahan extends Monster {
    public static int RAMS, SLASHES, BIKE_DROPS, REVS, SCRAP_DROPS;
    /** 테스트용: 바이크 드롭 확률 강제 (NaN = 기본 0.1%) */
    public static double dropChanceOverride = Double.NaN;

    private int slashCd, stuck, reverse, revCd = 60, wanderTurn, wanderTicks;
    private float wanderBias;

    public HellDullahan(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 70).add(Attributes.ARMOR, 10).add(Attributes.ARMOR_TOUGHNESS, 2)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 56)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return !(getVehicle() instanceof HellBikeEntity) && super.canUse();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, HellDullahan.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ── 스폰: 항상 바이크를 끌고 나옴 ──
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData d = super.finalizeSpawn(level, diff, reason, data);
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.GOLDEN_SWORD));
        setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0f);
        if (getVehicle() == null) {
            HellBikeEntity bike = ModEntities.HELL_BIKE.get().create(level.getLevel());
            if (bike != null) {
                bike.moveTo(getX(), getY(), getZ(), getYRot(), 0);
                bike.makeWild();
                level.addFreshEntity(bike);
                startRiding(bike, true);
            }
        }
        return d;
    }

    public HellBikeEntity bike() {
        return getVehicle() instanceof HellBikeEntity b ? b : null;
    }

    /** 바이크 AI 입력 (서버, 바이크 tick 에서 불림) */
    public VehicleHooks.Input bikeInput(HellBikeEntity bike) {
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t.distanceToSqr(this) > 64 * 64 || (t instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            setTarget(null);
            t = null;
        }
        float speed = Math.abs(bike.forwardSpeed);
        // 벽에 막힘: 잠깐 후진하며 핸들을 꺾음
        if (reverse > 0) {
            reverse--;
            return new VehicleHooks.Input(-1f, wanderBias, false, false);
        }
        float yaw = bike.getYRot();
        if (t != null) {
            Vec3 d = t.position().subtract(bike.position());
            float want = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
            float diff = Mth.wrapDegrees(want - yaw);
            double dist = d.horizontalDistance();
            // 가까이에서 지나쳤으면(뒤에 있음) 크게 돌아 다시 돌진 — 그동안 뒤쪽 적에게 배기 불기둥
            if (Math.abs(diff) > 110 && dist < 5 && revCd <= 0) {
                bike.revAi();
                revCd = 70;
                REVS++;
            }
            float steer = Mth.clamp(-diff / 22f, -1f, 1f);
            float throttle = Math.abs(diff) > 120 && dist < 4 ? 0.6f : 1f;
            stuckCheck(speed, throttle, steer);
            return new VehicleHooks.Input(throttle, steer, false, false);
        }
        // 순찰: 느리게 굽이굽이
        if (--wanderTicks <= 0) {
            wanderTicks = 40 + random.nextInt(80);
            wanderBias = (random.nextFloat() - 0.5f) * 1.2f;
        }
        float steer = wanderBias * (0.6f + 0.4f * Mth.sin(tickCount * 0.05f));
        stuckCheck(speed, 0.45f, steer);
        return new VehicleHooks.Input(0.45f, steer, false, false);
    }

    private void stuckCheck(float speed, float throttle, float steer) {
        if (throttle > 0 && speed < 0.04f) stuck++;
        else stuck = Math.max(0, stuck - 2);
        if (stuck > 25) {
            stuck = 0;
            reverse = 18;
            wanderBias = steer >= 0 ? -1f : 1f;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            // 잘린 목에서 피어오르는 영혼불 + 그을음
            Vec3 neck = neckPos();
            if (random.nextInt(2) == 0)
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, neck.x + (random.nextDouble() - 0.5) * 0.2, neck.y, neck.z + (random.nextDouble() - 0.5) * 0.2,
                        0, 0.008 + random.nextDouble() * 0.012, 0);
            if (random.nextInt(5) == 0)
                level().addParticle(ParticleTypes.SMOKE, neck.x, neck.y + 0.1, neck.z, 0, 0.02, 0);
            return;
        }
        if (slashCd > 0) slashCd--;
        if (revCd > 0) revCd--;
        LivingEntity t = getTarget();
        HellBikeEntity bike = bike();
        if (bike != null) {
            if (t != null) getLookControl().setLookAt(t, 30f, 30f);
            // 스쳐 지나가며 베기
            if (t != null && slashCd <= 0 && distanceToSqr(t) < 3.2 * 3.2 && hasLineOfSight(t)) {
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                if (doHurtTarget(t)) {
                    t.igniteForSeconds(4);
                    SLASHES++;
                }
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
                slashCd = 22;
            }
        }
        if (tickCount % 20 == 0) clearFire();
    }

    public Vec3 neckPos() {
        return position().add(0, 1.5, 0);
    }

    /** 바이크 들이받기 집계 (HellBikeEntity.onRam 에서) */
    public static void countRam() {
        RAMS++;
    }

    // ── 죽음: 바이크도 지옥불에 타 사라짐 ──
    @Override
    public void die(DamageSource source) {
        HellBikeEntity bike = bike();
        super.die(source);
        if (!level().isClientSide && bike != null) bike.burnAway();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.MAGMA_CREAM, 1 + random.nextInt(3)));
        spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 1 + random.nextInt(2)));
        spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.BLAZE_ROD, 2 + random.nextInt(3)));      // 2~4개 확정
        spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.SOUL_CAMPFIRE));                        // 확정
        double scrap = Double.isNaN(dropChanceOverride) ? 0.002 : dropChanceOverride;
        if (recentlyHit && random.nextDouble() < scrap) {                                                    // 0.2%
            spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.NETHERITE_SCRAP));
            SCRAP_DROPS++;
        }
        double chance = Double.isNaN(dropChanceOverride) ? 0.001 : dropChanceOverride;
        if (recentlyHit && random.nextDouble() < chance) {
            spawnAtLocation(new ItemStack(ModItems.HELL_BIKE.get()));
            BIKE_DROPS++;
        }
    }

    // ── 성질 ──
    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) {
        return e.getEffect() != net.minecraft.world.effect.MobEffects.WITHER && super.canBeAffected(e);
    }

    /** 바이크에 타고 있어도 멀어지면 사라질 수 있게 (바닐라는 탑승 중인 몹을 영구 보존) */
    @Override
    public boolean requiresCustomPersistence() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_SKELETON_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55f + random.nextFloat() * 0.1f;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean ok = super.doHurtTarget(target);
        if (ok) target.igniteForSeconds(3);
        return ok;
    }

    @Override
    public void playAmbientSound() {
        if (isPassenger()) level().playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.4f, 0.6f);
        else super.playAmbientSound();
    }
}
