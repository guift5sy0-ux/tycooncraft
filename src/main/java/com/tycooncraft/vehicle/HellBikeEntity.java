package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.36: 헬파이어 바이크 — 지옥불 초퍼. 2인승, 자동차보다 빠르고 날렵하게 꺾임.
 * 불에 타지 않고 용암 위를 달림, 들이받은 적에게 불을 붙임. 바퀴와 배기구에서 불꽃.
 */
public class HellBikeEntity extends CarEntity {
    /** 좌석: 운전자 엉덩이가 시트(높이 16.6/16) 위, 동승자는 뒷 패드 위 */
    private static final Vec3[] SEATS = {new Vec3(0, 0.8875, 0.406), new Vec3(0, 0.96, 0.79)};

    // ── 클라이언트 표시 상태 ──
    /** 코너 기울기(도, + = 왼쪽), 윌리(앞바퀴 들림, 도) */
    public float lean, leanO, wheelie, wheelieO;
    /** 시동이 걸린 틱 (불길이 확 치솟는 연출) */
    public int ignitedAt = -9999;
    public boolean wasOn;
    /** 땅에 남는 불자국: {x, y, z, 생긴 게임 시간} */
    public final java.util.ArrayDeque<double[]> trail = new java.util.ArrayDeque<>();
    /** 자동 테스트 전용: 플레이어가 아닌 탑승자도 시동 켠 것으로 보고, 기울기·윌리를 고정 */
    public static boolean demo;
    public static float demoLean = Float.NaN, demoWheelie = Float.NaN;

    private int revCd;
    public int revAt = -9999;
    public static final byte EV_REV = 61;

    /** 스페이스: 스로틀 블립 — 배기구에서 불기둥이 뿜어져 뒤쪽 적에게 불을 붙임 */
    public void rev(net.minecraft.world.entity.player.Player p) {
        if (getControllingPassenger() != p || getFuel() <= 0 || tickCount - revCd < 24) return;
        revCd = tickCount;
        level().playSound(null, getX(), getY(), getZ(), com.tycooncraft.registry.ModSounds.HELL_BIKE_REV.get(), net.minecraft.sounds.SoundSource.NEUTRAL, 3.0f, 0.95f + random.nextFloat() * 0.1f);
        level().broadcastEntityEvent(this, EV_REV);
        Vec3 tail = position().add(toWorld(new Vec3(0.3, 0.6, 1.9)));
        for (Entity e : level().getEntities(this, new net.minecraft.world.phys.AABB(tail, tail).inflate(1.6), e -> e instanceof net.minecraft.world.entity.LivingEntity && !hasPassenger(e)))
            e.igniteForSeconds(4);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EV_REV) revAt = tickCount;
        else super.handleEntityEvent(id);
    }

    /** 플레이어가 아닌 탑승자(몹)도 플레이어와 같은 높이에 앉게 보정 */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dim, float pt) {
        Vec3 base = super.getPassengerAttachmentPoint(passenger, dim, pt);
        return base.add(0, passenger.getVehicleAttachmentPoint(this).y - 0.6, 0);
    }

    @Override
    public boolean engineRunning() {
        return super.engineRunning() || (getFirstPassenger() instanceof com.tycooncraft.mob.HellDullahan && getFuel() > 0)
                || (demo && getFirstPassenger() != null && getFuel() > 0);
    }

    // ── v0.40: 헬 듀라한이 모는 야생 바이크 ──
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> WILD =
            net.minecraft.network.syncher.SynchedEntityData.defineId(HellBikeEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private int riderless;

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(WILD, false);
    }

    /** 듀라한 전용: 플레이어가 탈 수 없고, 부서져도 아이템을 남기지 않으며, 기수가 죽으면 타 사라짐 */
    public void makeWild() {
        entityData.set(WILD, true);
        setFuel(maxFuel());
    }

    public boolean isWild() {
        return entityData.get(WILD);
    }

    /** 듀라한도 운전자 */
    @org.jetbrains.annotations.Nullable
    @Override
    public net.minecraft.world.entity.LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof com.tycooncraft.mob.HellDullahan d ? d : super.getControllingPassenger();
    }

    @Override
    protected VehicleHooks.Input aiInput() {
        return getFirstPassenger() instanceof com.tycooncraft.mob.HellDullahan d && d.isAlive() && !d.isNoAi() ? d.bikeInput(this) : VehicleHooks.Input.NONE;
    }

    /** 듀라한의 포효: 배기구 불기둥 (뒤쪽 적에게 불) */
    public void revAi() {
        if (tickCount - revCd < 24) return;
        revCd = tickCount;
        level().playSound(null, getX(), getY(), getZ(), com.tycooncraft.registry.ModSounds.HELL_BIKE_REV.get(), net.minecraft.sounds.SoundSource.HOSTILE, 3.0f, 0.85f + random.nextFloat() * 0.1f);
        level().broadcastEntityEvent(this, EV_REV);
        Vec3 tail = position().add(toWorld(new Vec3(0.3, 0.6, 1.9)));
        for (Entity e : level().getEntities(this, new net.minecraft.world.phys.AABB(tail, tail).inflate(1.8), e -> e instanceof net.minecraft.world.entity.LivingEntity && !hasPassenger(e)))
            e.igniteForSeconds(5);
    }

    /** 기수가 쓰러짐: 지옥불에 휩싸여 무너져 내림 (아이템 없음) */
    public void burnAway() {
        if (level().isClientSide || isRemoved()) return;
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.8, getZ(), 40, 0.8, 0.5, 1.2, 0.04);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, getX(), getY() + 0.6, getZ(), 14, 0.6, 0.3, 1.0, 0.1);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 30, 0.7, 0.5, 1.1, 0.02);
        }
        level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.BLAZE_DEATH, net.minecraft.sounds.SoundSource.HOSTILE, 2.0f, 0.5f);
        level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 0.7f);
        ejectPassengers();
        discard();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (isWild() && !(passenger instanceof com.tycooncraft.mob.HellDullahan)) return false;
        return super.canAddPassenger(passenger);
    }

    @Override
    public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (isWild()) return net.minecraft.world.InteractionResult.PASS;
        return super.interact(player, hand);
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (isWild() && !level().isClientSide && !isRemoved()) {
            // 야생 바이크: 크리에이티브 맨손 한 방이나 체력이 다하면 그냥 불타 사라짐 (아이템 X)
            Entity a = source.getEntity();
            if (a != null && hasPassenger(a)) return false;
            if (a instanceof net.minecraft.world.entity.player.Player p && p.getAbilities().instabuild && source.getDirectEntity() == p) {
                burnAway();
                return true;
            }
            setDamage(getDamage() + amount);
            if (getDamage() >= maxHealth()) burnAway();
            return true;
        }
        return super.hurt(source, amount);
    }

    public HellBikeEntity(EntityType<? extends HellBikeEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected int seats() {
        return 2;
    }

    @Override
    protected Vec3 seatLocal(int index) {
        return SEATS[Math.min(index, 1)];
    }

    @Override
    public Item dropItem() {
        return ModItems.HELL_BIKE.get();
    }

    @Override
    public int maxFuel() {
        return 24000;
    }

    @Override
    public float maxHealth() {
        return 55f;
    }

    @Override
    public String hudName() {
        return "hud.tycooncraft.name.hell_bike";
    }

    @Override
    protected double maxSpeed() {
        return 1.25;
    }

    @Override
    protected double accel() {
        return 0.034;
    }

    @Override
    protected float turnBase() {
        return 8.5f;
    }

    /** 용암 위에서도 땅처럼 방향을 틈 */
    @Override
    protected boolean canSteer() {
        return onGround() || isInLava() || level().getFluidState(blockPosition().below()).is(net.minecraft.tags.FluidTags.LAVA);
    }

    /** 용암 위를 달림 */
    @Override
    protected double liftY(double vy) {
        return isInLava() ? Math.max(vy, 0.12) : vy;
    }

    @Override
    protected void onRam(Entity e) {
        e.igniteForSeconds(6);
        if (getFirstPassenger() instanceof com.tycooncraft.mob.HellDullahan) com.tycooncraft.mob.HellDullahan.countRam();
    }

    /** 타고 있으면 지옥불에 타지 않음 */
    @Override
    protected void serverTick(Vec3 moved) {
        super.serverTick(moved);
        if (isWild()) {
            if (getFuel() < maxFuel() / 2) setFuel(maxFuel());
            if (getFirstPassenger() instanceof com.tycooncraft.mob.HellDullahan) riderless = 0;
            else if (++riderless > 100) burnAway();   // 기수가 사라짐(디스폰 등)
        }
        if (tickCount % 20 == 0) for (Entity p : getPassengers())
            if (p instanceof net.minecraft.world.entity.LivingEntity le) {
                le.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
                le.clearFire();
            }
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Wild", isWild());
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(WILD, tag.getBoolean("Wild"));
    }
}
