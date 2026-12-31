package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * 자폭 드론 (FPV). 조종자는 드론 카메라로 화면이 바뀌고, 조종자의 클라이언트가 직접 드론을 움직인다.
 * W = 보는 방향(위아래 포함)으로 비행, A/D 옆으로, 스페이스 상승, Ctrl 하강.
 * 좌·우클릭 = 폭파, 빠르게 부딪히면 폭발, Shift = 조종 끝(천천히 내려앉음, 맨손으로 치면 회수).
 * 배터리 45초, 조종 거리 100블록. 배터리가 다 되면 추락 → 충돌 폭발.
 */
public class DroneEntity extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> PILOTED = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DIVING = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.BOOLEAN);
    private Vec3 diveDir = Vec3.ZERO, diveStart = Vec3.ZERO;
    private int diveTicks;
    public static int DIVES;
    public static String LAST_DIVE_END = "";
    private static final EntityDataAccessor<Integer> BATTERY = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);

    /** 1 = 자폭 드론, 2 = 고성능 (MK2): 더 빠르고, 오래 날고, 멀리 가고, 더 크게 터짐 */
    public int tier() {
        return entityData.get(TIER);
    }

    public void setTier(int t) {
        entityData.set(TIER, t);
        entityData.set(BATTERY, maxBattery());
    }

    public int maxBattery() {
        return tier() >= 2 ? 1800 : 900;
    }

    public double maxRange() {
        return tier() >= 2 ? 180 : 100;
    }

    public float power() {
        return tier() >= 2 ? 5.5f : 3.2f;
    }

    private double speedMul() {
        return tier() >= 2 ? 1.6 : 1.0;
    }

    /** 조종 중인 내 클라이언트에서만 true: 서버 위치로 덮어쓰지 않는다 */
    public boolean localPilot;
    public float propAngle, propAngleO, tilt, tiltO, roll, rollO;
    private int idleTicks;

    public DroneEntity(EntityType<? extends DroneEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, Optional.empty());
        builder.define(PILOTED, false);
        builder.define(DIVING, false);
        builder.define(BATTERY, 900);
        builder.define(TIER, 1);
    }

    public void setOwner(Player p) {
        entityData.set(OWNER, Optional.of(p.getUUID()));
    }

    @Nullable
    public UUID ownerId() {
        return entityData.get(OWNER).orElse(null);
    }

    @Nullable
    public Player owner() {
        UUID id = ownerId();
        return id == null ? null : level().getPlayerByUUID(id);
    }

    public boolean isPiloted() {
        return entityData.get(PILOTED);
    }

    private int silentTicks;

    public void setPiloted(boolean b) {
        silentTicks = 0;
        entityData.set(PILOTED, b);
    }

    public int battery() {
        return entityData.get(BATTERY);
    }

    // ── 조종 (조종자 클라이언트) ──────────────────────────────────
    /** 입력으로 한 틱 비행. 충돌로 터져야 하면 true */
    public boolean flyLocal(VehicleHooks.Input in, float yaw, float pitch) {
        setYRot(yaw);
        setXRot(pitch);
        boolean powered = battery() > 0;
        Vec3 v = getDeltaMovement();
        if (powered) {
            Vec3 look = Vec3.directionFromRotation(pitch, yaw);
            Vec3 flat = Vec3.directionFromRotation(0, yaw);
            Vec3 right = new Vec3(-flat.z, 0, flat.x);
            double m = speedMul();
            Vec3 target = look.scale(in.forward() * 1.05 * m)
                    .add(right.scale(-in.strafe() * 0.6 * m))
                    .add(0, ((in.up() ? 0.55 : 0) - (in.down() ? 0.55 : 0)) * Math.sqrt(m), 0);
            v = v.add(target.subtract(v).scale(0.14 * Math.sqrt(m)));
        } else {
            v = v.add(0, -0.06, 0).scale(0.98);
        }
        double speed = v.length();
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        tickVisuals(in);
        return (horizontalCollision || verticalCollision) && speed > 0.38;
    }

    public boolean isDiving() {
        return entityData.get(DIVING);
    }

    /** 우클릭 돌진: 조종을 놓고(조종자는 바로 다른 드론 사용 가능) 바라본 방향으로 곧장 날아가 부딪히면 폭발 */
    public void startDive(float yaw, float pitch) {
        if (level().isClientSide || isRemoved() || isDiving()) return;
        diveDir = Vec3.directionFromRotation(pitch, yaw).normalize();
        diveStart = position();
        diveTicks = 0;
        setYRot(yaw);
        setXRot(pitch);
        setPiloted(false);
        entityData.set(DIVING, true);
        DIVES++;
        level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH, net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 0.7f);
    }

    private void diveTick() {
        double sp = Math.min(1.5, 0.85 * speedMul());   // 일반 17m/s, Mk2 27m/s
        Vec3 v = diveDir.scale(sp);
        var ship = com.tycooncraft.ship.ShipCollisions.clip(level(), position(), position().add(v));
        if (ship != null) {
            setPos(ship.point().x, ship.point().y, ship.point().z);
            endDive("ship");
            return;
        }
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (level() instanceof ServerLevel sl && tickCount % 2 == 0)
            sl.sendParticles(com.tycooncraft.registry.ModParticles.SMOKE.get(), getX(), getY() + 0.1, getZ(), 1, 0.05, 0.05, 0.05, 0);
        Player owner = owner();
        if (horizontalCollision || verticalCollision) {
            endDive("block");
            return;
        }
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(0.4), e -> e instanceof LivingEntity && e.isAlive() && e != owner)) {
            endDive("entity");
            return;
        }
        // 사정거리 끝: 조종자(없으면 출발점)에서 최대 거리에 닿으면 자동 폭발
        double dist = owner != null && owner.level() == level() ? distanceTo(owner) : position().distanceTo(diveStart);
        if (dist >= maxRange() || ++diveTicks > 600) endDive("range");
    }

    private void endDive(String why) {
        Player owner = owner();
        LAST_DIVE_END = why + String.format(" dist=%.1f", owner != null ? distanceTo(owner) : position().distanceTo(diveStart));
        detonate();
    }

    public boolean isMk2() {
        return tier() >= 2;
    }

    private void tickVisuals(VehicleHooks.Input in) {
        tiltO = tilt;
        rollO = roll;
        tilt += (-in.forward() * 18f - tilt) * 0.2f;
        roll += (in.strafe() * 16f - roll) * 0.2f;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (localPilot) return;
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    /** EMP: 배터리가 나가고 조종이 끊겨 추락한다 */
    public void emp() {
        entityData.set(BATTERY, 0);
        setPiloted(false);
    }

    // ── 틱 ────────────────────────────────────────────────────────
    @Override
    public void tick() {
        super.tick();
        propAngleO = propAngle;
        if (level().isClientSide) {
            propAngle += (battery() > 0 && (isPiloted() || !onGround())) ? 1.9f : 0f;
            if (!localPilot) {
                tiltO = tilt;
                rollO = roll;
                Vec3 f = Vec3.directionFromRotation(0, getYRot());
                double fw = (getX() - xo) * f.x + (getZ() - zo) * f.z;
                double side = (getX() - xo) * -f.z + (getZ() - zo) * f.x;
                tilt += (Mth.clamp((float) (-fw * 40), -22f, 22f) - tilt) * 0.2f;
                roll += (Mth.clamp((float) (-side * 40), -20f, 20f) - roll) * 0.2f;
            }
            VehicleHooks.client.tick(this);
            if (isPiloted() && tickCount % 10 == 0) {
                level().addParticle(com.tycooncraft.registry.ModParticles.SMOKE.get(), getX(), getY() + 0.1, getZ(), 0, -0.02, 0);
            }
            return;
        }
        if (fuse >= 0 && --fuse <= 0) {
            fuse = -1;
            detonate();
            return;
        }
        if (isDiving()) {
            diveTick();
            return;
        }
        // v0.43.88 조종 신호가 5초 넘게 없으면 조종이 풀려 내려앉음 (공중에 멈춘 채 쌓이지 않게)
        if (isPiloted() && ++silentTicks > 100) setPiloted(false);
        if (battery() > 0 && (isPiloted() || !onGround())) entityData.set(BATTERY, battery() - 1);
        Player owner = owner();
        if (isPiloted()) {
            if (owner == null || !owner.isAlive() || owner.level() != level() || distanceTo(owner) > maxRange() + 20) {
                // 한 번 띄운 자폭 드론은 무조건 터진다: 신호가 끊기면 그 자리에서 폭발
                if (owner != null) {} /* v0.18.9: 전투 안내 문구 제거 */
                detonate();
                return;
            }
            // 생명체와 부딪히면 폭발
            for (Entity e : level().getEntities(this, getBoundingBox().inflate(0.25), e -> e instanceof LivingEntity && e.isAlive() && e != owner)) {
                detonate();
                return;
            }
        } else {
            // 조종 안 할 때: 배터리가 있으면 천천히 내려앉고, 없으면 추락 (충돌 시 폭발)
            Vec3 v = getDeltaMovement();
            double fallCap = battery() > 0 ? -0.12 : -1.5;
            v = new Vec3(v.x * 0.9, Math.max(fallCap, v.y - 0.05), v.z * 0.9);
            double speed = v.length();
            setDeltaMovement(v);
            move(MoverType.SELF, v);
            if ((horizontalCollision || verticalCollision) && speed > 0.38) {
                detonate();
                return;
            }
            if (onGround() && battery() <= 0 && ++idleTicks > 1200) discard();
        }
    }

    /** 서버: 조종자 클라이언트가 보낸 위치·방향 반영 */
    public static int WALL_STOPS;

    public void applyPilotUpdate(ServerPlayer from, double x, double y, double z, float yaw, float pitch) {
        if (!isPiloted() || !from.getUUID().equals(ownerId())) return;
        silentTicks = 0;
        Vec3 to = new Vec3(x, y, z);
        if (to.distanceToSqr(position()) > 25 * 25) return;   // 말도 안 되는 순간이동 무시
        Vec3 from0 = position();
        // v0.43.65 벽 통과 막기: 서버에서도 바닐라 충돌로 이동 (변조 클라이언트가 벽 너머 좌표를 보내도 벽 앞에서 멈춤)
        Vec3 want = to.subtract(from0);
        Vec3 ok = net.minecraft.world.entity.Entity.collideBoundingBox(this, want, getBoundingBox(), level(), java.util.List.of());
        if (ok.distanceToSqr(want) > 1e-4) WALL_STOPS++;
        to = from0.add(ok);
        setPos(to.x, to.y, to.z);
        setDeltaMovement(ok);
        setYRot(yaw);
        setXRot(pitch);
        if (from.distanceTo(this) > maxRange()) {
            {} /* v0.18.9: 전투 안내 문구 제거 */
            detonate();
        }
    }

    public static int DETONATIONS;
    /** v0.43.88 한 틱에 터질 수 있는 드론 수 (넘치면 다음 틱으로 미룸 → 수십 대가 겹쳐 터져도 서버가 멈추지 않음) */
    static final int MAX_PER_TICK = 4;
    private static int budgetTick = -1, budgetUsed;
    private boolean exploding;
    /** 0 이상이면 그 틱 수 뒤에 터짐 (다른 폭발에 휘말림 · 한 틱 한도 초과) */
    private int fuse = -1;

    public void detonate() {
        if (level().isClientSide || isRemoved() || exploding) return;
        int now = level().getServer().getTickCount();
        if (now != budgetTick) {
            budgetTick = now;
            budgetUsed = 0;
        }
        if (budgetUsed >= MAX_PER_TICK) {
            fuse = 1;
            return;
        }
        budgetUsed++;
        exploding = true;   // 폭발이 이 드론을 다시 때려도 또 터지지 않게 (예전엔 드론 둘이 서로를 끝없이 터뜨려 서버가 꺼졌음)
        DETONATIONS++;
        Player owner = owner();
        DamageSource src = damageSources().explosion(this, owner);
        // 조종자 본인(제자리에 서 있는 몸)은 자기 드론 폭발에 다치지 않는다
        net.minecraft.world.level.ExplosionDamageCalculator calc = new net.minecraft.world.level.ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(net.minecraft.world.level.Explosion explosion, Entity entity) {
                return entity != owner;
            }

            @Override
            public float getKnockbackMultiplier(Entity entity) {
                return entity == owner ? 0f : 1f;
            }
        };
        level().explode(this, src, calc, getX(), getY() + 0.2, getZ(), power(), false, Level.ExplosionInteraction.MOB);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        }
        discard();
    }

    // ── 상호작용 ──────────────────────────────────────────────────
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isPiloted() || isDiving() || !player.getUUID().equals(ownerId()) || battery() <= 0) return InteractionResult.PASS;
        if (!level().isClientSide && player instanceof ServerPlayer sp) DroneItem.startPiloting(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level().isClientSide || isRemoved() || exploding) return true;
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {   // v0.43.88 연쇄 폭발은 바로가 아니라 1~4틱 뒤에 차례로
            if (fuse < 0) fuse = 1 + random.nextInt(4);
            return true;
        }
        Entity attacker = source.getEntity();
        // 주인이 맨손으로 치면 회수, 그 외 피해는 폭발
        if (attacker instanceof Player p && p.getUUID().equals(ownerId()) && source.getDirectEntity() == p && !isPiloted()) {
            if (!p.getAbilities().instabuild && battery() > 0) spawnAtLocation(new ItemStack(isMk2() ? ModItems.DRONE_MK2.get() : ModItems.DRONE.get()));
            discard();
            return true;
        }
        detonate();
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void playerTouch(Player player) {
    }

    public void armSound() {
        level().playSound(null, getX(), getY(), getZ(), ModSounds.DRONE_ARM.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    public float batteryFraction() {
        return Mth.clamp(battery() / (float) maxBattery(), 0f, 1f);
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(isMk2() ? ModItems.DRONE_MK2.get() : ModItems.DRONE.get());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) entityData.set(OWNER, Optional.of(tag.getUUID("Owner")));
        entityData.set(TIER, Math.max(1, tag.getInt("Tier")));
        entityData.set(BATTERY, tag.getInt("Battery"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID id = ownerId();
        if (id != null) tag.putUUID("Owner", id);
        tag.putInt("Battery", battery());
        tag.putInt("Tier", tier());
    }
}
