package com.tycooncraft.mob;

import com.tycooncraft.entity.GrenadeEntity;
import com.tycooncraft.entity.RocketEntity;
import com.tycooncraft.gun.Ballistics;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v0.43.16 리메이크: 카르텔 두목 "엘 파트론" (전용 모델, 3페이즈)
 * <pre>
 *  공통   황금 미니건 (예열 후 점사) · 수류탄 투척 · 어깨 로켓 포드
 *  2페이즈(66%) 포효 → 돌격대·갱스터 호출, 돌진(벽에 부딪히면 기절 = 피해 1.5배) · 수류탄 3개
 *  3페이즈(33%) 포효 → 집행자·저격수·용병 호출, 격노(속도 +20%, 미니건 예열 짧고 길게), 공습 표식 → 로켓 낙하
 * </pre>
 * 모든 공격은 미리 보임(예열 소리·자세·붉은 연기). 폭발은 블록을 부수지 않음. 처치하면 본거지의 포로(주민·철골렘)가 풀려남.
 */
public class CartelBoss extends GunnerEntity {
    public static final int IDLE = 0, MINIGUN = 1, GRENADE = 2, ROCKET = 3, CHARGE_WIND = 4, CHARGE = 5, STUN = 6, AIRSTRIKE = 7, ROAR = 8, RELOAD = 9;
    /** v0.43.18: 미니건 사격 뒤 2초 재장전 (아무 공격도 안 함) */
    public static final int RELOAD_TICKS = 80;   // v0.43.20: 4초
    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(CartelBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CartelBoss.class, EntityDataSerializers.INT);
    private static final net.minecraft.resources.ResourceLocation ENRAGE = com.tycooncraft.TycoonCraft.id("kingpin_enrage");

    /** 미니건 한 발: 보스 피해 너프(×0.9) 뒤 최종 2.4 */
    public static final float BULLET = 2.4f / 0.9f;   // 최종 = 이 값 × ModBossNerf.CARTEL_DMG_MULT (v0.43.20: 1.54)
    private final BossBar bar = new BossBar(Component.translatable("entity.tycooncraft.cartel_boss"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, 64);
    private int attackT, gunCd = 30, nadeCd = 60, rocketCd = 80, chargeCd = 40, strikeCd = 60;
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<Integer> chargeHit = new HashSet<>();
    private final List<Vec3> strikes = new ArrayList<>();
    private boolean announced;
    // 클라이언트 표시
    public int animT, lastAttack;
    public float spin, spinO, spinSpeed;
    // 시험용 집계
    public static int shots, grenades, rockets, charges, chargeHits, stuns, airstrikes, roars, summoned, freed;

    public CartelBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level, Kind.BOSS);
        // 부모(갱단원)의 소총 사격·포탑 사냥 대신 전용 패턴
        goalSelector.removeAllGoals(g -> g instanceof RangedAttackGoal || g instanceof com.tycooncraft.turret.TurretHuntGoal);
        this.xpReward = 400;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ATTACK, IDLE);
        b.define(PHASE, 0);
    }

    public int attack() {
        return entityData.get(ATTACK);
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    public void setAttack(int a) {
        entityData.set(ATTACK, a);
        attackT = 0;
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        SpawnGroupData d = super.finalizeSpawn(level, difficulty, reason, data);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);   // 총은 모델에 붙어 있음
        setPersistenceRequired();
        return d;
    }

    // ── 몸 기준 좌표 (오른쪽+, 위, 앞) ──
    private Vec3 local(double right, double up, double fwd) {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double rx = -fz, rz = fx;
        return position().add(fx * fwd + rx * right, up, fz * fwd + rz * right);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        int a = attack();
        if (a != lastAttack) {
            lastAttack = a;
            animT = 0;
        } else animT++;
        // 미니건 총열 회전 (예열 → 최고속 → 감속)
        float want = a == MINIGUN ? (animT < spinUp() ? animT / (float) spinUp() : 1f) * 1.1f : 0f;
        spinSpeed += (want - spinSpeed) * (want > spinSpeed ? 0.25f : 0.06f);
        spinO = spin;
        spin += spinSpeed;
        if (tickCount % 9 == 0) {   // 시가 연기
            Vec3 c = local(-0.12, 2.45, 0.75);
            level().addParticle(ParticleTypes.SMOKE, c.x, c.y, c.z, 0, 0.02, 0);
        }
        if (phase() >= 2 && tickCount % 4 == 0)
            level().addParticle(new DustParticleOptions(new Vector3f(0.9f, 0.1f, 0.05f), 1.2f), getRandomX(0.8), getY() + random.nextDouble() * 2.6, getRandomZ(0.8), 0, 0.02, 0);
        if (a == STUN && tickCount % 3 == 0) {
            double ang = tickCount * 0.5;
            level().addParticle(ParticleTypes.CRIT, getX() + Math.cos(ang) * 0.6, getY() + 3.0, getZ() + Math.sin(ang) * 0.6, 0, 0, 0);
        }
    }

    public int spinUp() {
        return phase() >= 2 ? 12 : 20;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        bar.tick(this);
        if (!announced && tickCount > 5) announce(sl);
        // 페이즈 전환
        float hp = getHealth() / getMaxHealth();
        int want = hp < 0.33f ? 2 : hp < 0.66f ? 1 : 0;
        if (want > phase()) {
            entityData.set(PHASE, want);
            if (want == 2) {
                var spd = getAttribute(Attributes.MOVEMENT_SPEED);
                if (spd != null && !spd.hasModifier(ENRAGE)) spd.addPermanentModifier(new AttributeModifier(ENRAGE, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            setAttack(ROAR);
        }
        if (gunCd > 0) gunCd--;
        if (nadeCd > 0) nadeCd--;
        if (rocketCd > 0) rocketCd--;
        if (chargeCd > 0) chargeCd--;
        if (strikeCd > 0) strikeCd--;
        LivingEntity t = getTarget();
        int a = attack();
        if (a == IDLE) {
            if (t == null || !t.isAlive()) return;
            getLookControl().setLookAt(t, 30, 30);
            double d = distanceTo(t);
            boolean los = hasLineOfSight(t);
            if (d > 13 || !los) getNavigation().moveTo(t, 1.0);
            else if (d < 6) {   // 너무 붙으면 뒤로 물러남
                Vec3 away = position().subtract(t.position()).normalize().scale(4);
                getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.0);
            } else getNavigation().stop();
            int p = phase();
            List<Integer> ready = new ArrayList<>();
            if (p >= 1 && chargeCd == 0 && los && d > 5 && d < 22) ready.add(CHARGE_WIND);
            if (p >= 2 && strikeCd == 0 && d < 40) ready.add(AIRSTRIKE);
            if (gunCd == 0 && los && d < 34) ready.add(MINIGUN);
            if (nadeCd == 0 && d > 4 && d < 20) ready.add(GRENADE);
            if (rocketCd == 0 && los && d > 6 && d < 48) ready.add(ROCKET);
            if (ready.isEmpty()) return;
            int pick = ready.get(random.nextInt(ready.size()));
            setAttack(pick);
            startAttack(sl, pick);
            return;
        }
        attackT++;
        if (t != null && a != CHARGE && a != STUN) {
            getLookControl().setLookAt(t, a == MINIGUN ? 12 : 40, 40);
            yBodyRot = Mth.approachDegrees(yBodyRot, yHeadRot, a == MINIGUN ? 6f : 20f);
        }
        switch (a) {
            case MINIGUN -> tickMinigun(sl, t);
            case GRENADE -> tickGrenade(sl, t);
            case ROCKET -> tickRocket(sl, t);
            case CHARGE_WIND -> tickChargeWind(sl, t);
            case CHARGE -> tickCharge(sl);
            case STUN -> {
                getNavigation().stop();
                if (attackT >= 50) {
                    setAttack(IDLE);
                    chargeCd = 160;
                }
            }
            case AIRSTRIKE -> tickAirstrike(sl, t);
            case RELOAD -> {   // 탄띠 갈아 끼우는 2초: 제자리, 공격 없음
                getNavigation().stop();
                if (attackT == 8) playSound(ModSounds.RIFLE_RELOAD.get(), 2.2f, 0.85f);
                if (attackT >= RELOAD_TICKS) setAttack(IDLE);
            }
            case ROAR -> tickRoar(sl);
            default -> setAttack(IDLE);
        }
    }

    private void startAttack(ServerLevel sl, int a) {
        switch (a) {
            case MINIGUN -> playSound(ModSounds.MINIGUN_SPINUP.get(), 3f, 0.85f);
            case CHARGE_WIND -> playSound(SoundEvents.RAVAGER_ROAR, 3f, 0.8f);
            case AIRSTRIKE -> playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 3f, 0.6f);
            case GRENADE -> playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 2f, 0.6f);
            default -> {
            }
        }
    }

    // ── 황금 미니건 ──
    private void tickMinigun(ServerLevel sl, LivingEntity t) {
        getNavigation().stop();
        int dur = 40;   // v0.43.20: 사격 2초 (모든 페이즈)
        if (t != null && t.isAlive() && attackT > spinUp() && attackT <= spinUp() + dur && attackT % 2 == 0) {
            Vec3 muzzle = local(0.85, 1.45, 2.4);
            Vec3 aim = t.getBoundingBox().getCenter().subtract(muzzle).normalize();
            double sp = 0.078;   // v0.43.20: 퍼짐 30% 증가
            aim = aim.add(random.nextGaussian() * sp, random.nextGaussian() * sp * 0.7, random.nextGaussian() * sp).normalize();
            Ballistics.shoot(sl, this, muzzle, aim, 42, BULLET, 0, 1.4f, false, true, damageSources().mobAttack(this),
                    e -> e != this && (!(e instanceof GunnerEntity) && !(e instanceof GangTruck) || com.tycooncraft.devtest.ArenaSim.foes(this, e)));
            playSound(ModSounds.MINIGUN_FIRE.get(), 2.6f, 0.85f + random.nextFloat() * 0.08f);
            shots++;
        }
        if (attackT > spinUp() + dur) {
            playSound(ModSounds.MINIGUN_SPINDOWN.get(), 2.5f, 0.85f);
            setAttack(RELOAD);
            gunCd = phase() >= 2 ? 45 + random.nextInt(30) : 80 + random.nextInt(40);
        }
    }

    // ── 수류탄 ──
    private void tickGrenade(ServerLevel sl, LivingEntity t) {
        getNavigation().stop();
        if (attackT == 14 && t != null) {
            int n = phase() == 0 ? 1 : phase() == 1 ? 3 : 4;
            Vec3 from = local(-0.75, 2.5, 0.5);
            for (int i = 0; i < n; i++) {
                Vec3 at = t.position().add(i == 0 ? Vec3.ZERO : new Vec3(random.nextGaussian() * 3, 0, random.nextGaussian() * 3));
                GrenadeEntity g = new GrenadeEntity(ModEntities.GRENADE.get(), this, sl);
                g.setItem(new ItemStack(ModItems.FRAG_GRENADE.get()));
                g.setPos(from.x, from.y, from.z);
                g.power = 2.6f;
                g.noGrief = true;
                g.setFuse(38 + i * 5);
                Vec3 dv = at.subtract(from);
                double flight = Mth.clamp(dv.horizontalDistance() * 1.15, 12, 26);
                g.setDeltaMovement(dv.x / flight, (dv.y + 0.5 * 0.03 * flight * flight) / flight, dv.z / flight);
                sl.addFreshEntity(g);
                grenades++;
            }
            playSound(SoundEvents.WITCH_THROW, 2f, 0.6f);
        }
        if (attackT >= 26) {
            setAttack(IDLE);
            nadeCd = phase() >= 1 ? 80 + random.nextInt(50) : 110 + random.nextInt(60);
        }
    }

    // ── 어깨 로켓 포드 ──
    private void tickRocket(ServerLevel sl, LivingEntity t) {
        boolean second = phase() >= 1 && attackT == 22;
        if (t != null && (attackT == 12 || second)) {
            Vec3 from = local(-0.55, 2.75, 0.3);
            Vec3 aim = t.getBoundingBox().getCenter().add(second ? new Vec3(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5) : Vec3.ZERO).subtract(from);
            Vec3 dir = aim.normalize().add(0, aim.horizontalDistance() * 0.004, 0).normalize();
            RocketEntity r = RocketEntity.create(ModEntities.ROCKET.get(), sl, this, from.add(dir.scale(0.9)), dir.scale(1.1), RocketEntity.ROCKET, 2.4f);
            r.noGrief = true;
            sl.addFreshEntity(r);
            playSound(ModSounds.RPG_FIRE.get(), 3f, 1.05f);
            rockets++;
        }
        if (attackT >= 32) {
            setAttack(IDLE);
            rocketCd = 120 + random.nextInt(60);
        }
    }

    // ── 돌진 ──
    private void tickChargeWind(ServerLevel sl, LivingEntity t) {
        getNavigation().stop();
        if (attackT % 3 == 0) sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.1, getZ(), 3, 0.6, 0.05, 0.6, 0.01);
        if (attackT >= 22) {
            if (t == null) {
                setAttack(IDLE);
                return;
            }
            Vec3 d = t.position().subtract(position());
            chargeDir = new Vec3(d.x, 0, d.z).normalize();
            float yaw = (float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90f;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
            chargeHit.clear();
            setAttack(CHARGE);
            charges++;
            playSound(SoundEvents.RAVAGER_STEP, 3f, 0.6f);
        }
    }

    private void tickCharge(ServerLevel sl) {
        getNavigation().stop();
        double speed = phase() >= 2 ? 0.95 : 0.85;
        setDeltaMovement(chargeDir.x * speed, getDeltaMovement().y, chargeDir.z * speed);
        float yaw = (float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90f;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        var floor = sl.getBlockState(blockPosition().below());
        if (!floor.isAir() && attackT % 2 == 0)
            sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, floor), getX(), getY() + 0.1, getZ(), 8, 0.6, 0.1, 0.6, 0.1);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.7))) {
            if (e == this || (e instanceof GunnerEntity || e instanceof GangTruck) && !com.tycooncraft.devtest.ArenaSim.foes(this, e) || !chargeHit.add(e.getId())) continue;
            e.hurt(damageSources().mobAttack(this), 15f);
            e.push(chargeDir.x * 2.2, 0.7, chargeDir.z * 2.2);
            e.hurtMarked = true;
            chargeHits++;
            playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.5f, 0.6f);
        }
        if (horizontalCollision && attackT > 3) {   // 벽에 박음 → 기절 (공격 기회)
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2f, 0.5f);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.7f);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX() + chargeDir.x, getY() + 1.4, getZ() + chargeDir.z, 2, 0.3, 0.3, 0.3, 0);
            setDeltaMovement(chargeDir.scale(-0.4).add(0, 0.25, 0));
            setAttack(STUN);
            stuns++;
            return;
        }
        if (attackT >= 22) {
            setAttack(IDLE);
            chargeCd = 140 + random.nextInt(60);
        }
    }

    // ── 공습 ──
    private void tickAirstrike(ServerLevel sl, LivingEntity t) {
        getNavigation().stop();
        if (attackT == 20) {
            strikes.clear();
            Vec3 c = t != null ? t.position() : position();
            for (int i = 0; i < 3; i++) {   // v0.43.17: 공습 3발
                double ang = random.nextDouble() * Math.PI * 2, rr = i == 0 ? 0 : 3 + random.nextDouble() * 6;
                Vec3 p = c.add(Math.cos(ang) * rr, 0, Math.sin(ang) * rr);
                BlockPos b = BlockPos.containing(p.x, p.y + 3, p.z);
                for (int k = 0; k < 10 && sl.getBlockState(b.below()).isAir(); k++) b = b.below();
                strikes.add(new Vec3(p.x, b.getY(), p.z));
            }
            airstrikes++;
        }
        if (attackT > 20 && attackT < 62 && attackT % 2 == 0)
            for (Vec3 p : strikes) {
                sl.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.08f, 0.05f), 1.4f), p.x, p.y + 0.2, p.z, 3, 0.7, 0.05, 0.7, 0);
                sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, p.x, p.y + 0.3, p.z, 1, 0.1, 0.1, 0.1, 0.02);
            }
        if (attackT >= 62 && attackT < 62 + strikes.size() * 3 && (attackT - 62) % 3 == 0) {
            Vec3 p = strikes.get((attackT - 62) / 3);
            RocketEntity r = RocketEntity.create(ModEntities.ROCKET.get(), sl, this, new Vec3(p.x, p.y + 28, p.z), new Vec3(0, -2.2, 0), RocketEntity.ROCKET, 2.6f);
            r.noGrief = true;
            sl.addFreshEntity(r);
            rockets++;
        }
        if (attackT >= 62 + strikes.size() * 3 + 10) {
            setAttack(IDLE);
            strikeCd = 240 + random.nextInt(80);
        }
    }

    // ── 포효: 부하 호출 ──
    private void tickRoar(ServerLevel sl) {
        getNavigation().stop();
        if (attackT == 1) {
            roars++;
            playSound(SoundEvents.RAVAGER_ROAR, 4f, 0.7f);
            sl.sendParticles(com.tycooncraft.registry.ModParticles.SMOKE_SCREEN.get(), getX(), getY() + 1, getZ(), 30, 2.5, 0.6, 2.5, 0.01);
        }
        if (attackT == 12) {
            List<EntityType<? extends GunnerEntity>> crew = phase() >= 2
                    ? List.of(ModEntities.ENFORCER.get(), ModEntities.MARKSMAN.get())   // v0.43.20: 1명 / 2명
                    : List.of(ModEntities.BRUTE.get());
            for (var type : crew) {
                GunnerEntity g = type.create(sl);
                if (g == null) continue;
                double ang = random.nextDouble() * Math.PI * 2;
                g.moveTo(getX() + Math.cos(ang) * 4, getY(), getZ() + Math.sin(ang) * 4, random.nextFloat() * 360, 0);
                g.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
                g.setTarget(getTarget());
                for (String tg : getTags()) g.addTag(tg);
                g.getPersistentData().putBoolean("tycooncraft_boss_minion", true);
                if (sl.addFreshEntity(g)) summoned++;
            }
        }
        if (attackT >= 36) setAttack(IDLE);
    }

    /** 등장: 나팔 소리만 (v0.43.18 화면 문구 없음) */
    private void announce(ServerLevel sl) {
        announced = true;
        playSound(SoundEvents.RAID_HORN.value(), 4f, 0.7f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity src = source.getEntity();
        if (src == this || (src instanceof GunnerEntity || src instanceof GangTruck) && !com.tycooncraft.devtest.ArenaSim.foes(this, src)) return false;   // 자기 폭발·부하 오사 무시
        if (source.is(DamageTypeTags.IS_EXPLOSION)) amount *= 0.6f;
        int a = attack();
        if (a == STUN) amount *= 1.5f;
        else if (a == ROAR) amount *= 0.6f;   // v0.43.20: 포효 중 피해 감소 80% → 40%
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            freed += com.tycooncraft.world.GangHQ.onBossDeath(sl, this);
        }
    }

    /** v0.43.19 에 추가된 고급 파츠 6종 중 서로 다른 n개 */
    public static final com.tycooncraft.gun.GunPart[] ADVANCED_PARTS = {com.tycooncraft.gun.GunPart.COMPENSATOR, com.tycooncraft.gun.GunPart.HOLO_SIGHT,
            com.tycooncraft.gun.GunPart.LASER_SIGHT, com.tycooncraft.gun.GunPart.ANGLED_GRIP, com.tycooncraft.gun.GunPart.DRUM_MAG, com.tycooncraft.gun.GunPart.HOLLOW_POINT};
    public static int lootDrops;

    public static java.util.List<com.tycooncraft.gun.GunPart> randomParts(net.minecraft.util.RandomSource r, int n) {
        java.util.List<com.tycooncraft.gun.GunPart> all = new java.util.ArrayList<>(java.util.List.of(ADVANCED_PARTS));
        java.util.Collections.shuffle(all, new java.util.Random(r.nextLong()));
        return all.subList(0, Math.min(n, all.size()));
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // v0.43.25: 보상 강화 — 동전 상향, 고급 파츠 2~3개, 카르텔 금고 열쇠
        spawnAtLocation(new ItemStack(com.tycooncraft.economy.Coins.scaled(ModItems.COIN_EMERALD.get()), 10 + random.nextInt(6)));
        spawnAtLocation(new ItemStack(com.tycooncraft.economy.Coins.scaled(ModItems.COIN_GOLD.get()), 20 + random.nextInt(13)));
        for (com.tycooncraft.gun.GunPart part : randomParts(random, 2 + random.nextInt(2)))
            spawnAtLocation(new ItemStack(ModItems.GUN_PART_ITEMS.get(part).get()));
        var key = spawnAtLocation(new ItemStack(ModItems.CARTEL_KEY.get()));
        if (key != null) key.setInvulnerable(true);
        lootDrops++;
        spawnAtLocation(new ItemStack(ModItems.ROCKET.get(), 6));
        if (random.nextFloat() < 0.5f) spawnAtLocation(new ItemStack(ModItems.BLACK_MARKET_PASS.get()));
        int k = random.nextInt(3);
        spawnAtLocation(new ItemStack(k == 0 ? ModItems.VSS.get() : k == 1 ? ModItems.RPG.get() : ModItems.MINIGUN.get()));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("KingpinPhase", phase());
        tag.putBoolean("Announced", announced);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, tag.getInt("KingpinPhase"));
        announced = tag.getBoolean("Announced");
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.clear();
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return SoundEvents.PILLAGER_CELEBRATE;
    }

    @Override
    public float getVoicePitch() {
        return 0.65f;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 0.7f);
        super.playStepSound(pos, state);
    }
}
