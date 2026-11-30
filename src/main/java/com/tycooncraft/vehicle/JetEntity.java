package com.tycooncraft.vehicle;

import com.tycooncraft.entity.RocketEntity;
import com.tycooncraft.gun.Ballistics;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;

/**
 * 전투기 "TC-F1": W/S 출력(스로틀) 올림·내림, 기수는 마우스(보는 방향)를 따라감.
 * 빨라야(약 65km/h 이상) 떠오르고, 느려지면 가라앉음. 좌클릭(누르고 있기) = 기관포(중탄약), 우클릭 = 미사일(로켓).
 * 세게 부딪히면 폭발.
 */
public class JetEntity extends VehicleEntity {
    // 눈이 캐노피 위로 오도록 (1인칭에서 기수·동체에 시야가 가리지 않게)
    /** v0.38.2 크기 배율 (예전 대비 1.6배: 길이 약 15블록, 날개폭 약 12.7블록) */
    public static final float S = 1.6f;
    /** 회전 중심 높이 */
    public static final double PIVOT = 1.0 * S;
    /** 조종석: 몸은 그대로라 눈높이(좌석 위 약 1.02블록)가 커진 캐노피 안에 오도록 높이를 따로 맞춤 */
    private static final Vec3 SEAT = new Vec3(0, (27 / 32.0 + 1.02) * S - 1.02, -62 / 32.0 * S);
    /** 최고 속도 130 km/h (= 130 / 72 블록/틱) */
    public static final double MAX_SPEED = 130.0 / 72.0 * 1.2, LIFT_SPEED = 0.85;   // v0.38.3 최고속도 1.2배
    private float yawVel, pitchVel;
    /** 조종자 클라이언트의 스로틀 (0~1) */
    public float throttle;
    public float roll, rollO;
    private int gunCooldown, missileCooldown;

    public JetEntity(EntityType<? extends JetEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected int seats() {
        return 1;
    }

    /** 조종석: 눈높이가 캐노피 안에 오도록 (몸은 렌더링하지 않음) */
    @Override
    protected Vec3 seatLocal(int index) {
        return SEAT;
    }

    public boolean airbrake;

    /**
     * 조종석 위치를 기체의 피치(기수 상하)까지 반영해 계산 — 렌더러는 기체를 (0, 1, 0) 을 축으로 피치 회전시키므로
     * 좌석(=시점)도 같이 돌려야 위아래로 기울 때 시점이 동체 밖/안으로 튀지 않는다.
     */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dims, float pt) {
        Vec3 s = seatLocal(0);
        double th = -getXRot() * Mth.DEG_TO_RAD;
        double y = s.y - PIVOT, z = s.z;
        double y2 = y * Math.cos(th) - z * Math.sin(th), z2 = y * Math.sin(th) + z * Math.cos(th);
        return toWorld(new Vec3(s.x, y2 + PIVOT, z2));
    }

    /**
     * v0.38.3 배럴 롤 (F): 기체가 실제로 옆으로 크게 원을 그리며 비켜남 → 판정도 같이 움직여 총알을 피함.
     * 도는 동안(+잠깐)은 다시 못 씀, 시점도 같이 돎. rollDir: 1 = 오른쪽, -1 = 왼쪽
     */
    public int rollTicks, rollDir = 1, rollCooldown;
    public static final int ROLL_TIME = 22, ROLL_COOLDOWN = 12;
    /** 원 반지름 (블록): 옆으로 최대 2R 비켜남 */
    public static final double ROLL_RADIUS = 2.6;
    public static int rollsStarted, rollsBlocked;
    /** 테스트용: 롤 중 옆으로 비켜난 최대 거리 */
    public static double maxRollSide;
    private Vec3 lastRollV = Vec3.ZERO, rollStart, rollRight;

    public void startRoll(Player p) {
        if (onGround() || level().isClientSide) return;
        if (rollTicks > 0 || rollCooldown > 0) {
            rollsBlocked++;
            return;
        }
        rollsStarted++;
        rollDir = p != null && p.xxa > 0.01f ? -1 : 1;   // A 누르고 있으면 왼쪽
        rollTicks = ROLL_TIME;
        rollCooldown = ROLL_TIME + ROLL_COOLDOWN;
        level().broadcastEntityEvent(this, rollDir > 0 ? (byte) 61 : (byte) 62);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 61 || id == 62) {
            rollTicks = ROLL_TIME;
            rollDir = id == 61 ? 1 : -1;
        } else super.handleEntityEvent(id);
    }

    public boolean rolling() {
        return rollTicks > 0;
    }

    /** 0~1 진행도 → 롤 각도 (방향 포함) */
    public float barrelRoll(float pt) {
        if (rollTicks <= 0) return 0;
        float prog = 1f - (rollTicks - pt) / ROLL_TIME;
        return Mth.clamp(prog, 0f, 1f) * 360f * rollDir;
    }

    /** 이번 틱 배럴 롤이 더하는 속도 (옆으로 원을 그림: 옆 R(1-cosθ), 위 R·sinθ) */
    Vec3 rollVelocity() {
        if (rollTicks <= 0) return Vec3.ZERO;
        double dth = Math.PI * 2 / ROLL_TIME;
        double th = (ROLL_TIME - rollTicks + 0.5) * dth;
        Vec3 right = Vec3.directionFromRotation(0, getYRot() + 90).scale(-rollDir);
        return right.scale(ROLL_RADIUS * Math.sin(th) * dth).add(0, ROLL_RADIUS * Math.cos(th) * dth, 0);
    }

    @Override
    public Item dropItem() {
        return ModItems.FIGHTER_JET.get();
    }

    @Override
    public int maxFuel() {
        return 18000;
    }

    @Override
    public float maxHealth() {
        return 80f;
    }

    @Override
    public String hudName() {
        return "hud.tycooncraft.name.jet";
    }

    @Override
    public boolean showAltitude() {
        return true;
    }

    @Override
    protected int fuelPerTick() {
        return 2;
    }

    @Override
    protected float crashPower() {
        return 7f;
    }

    @Override
    public float maxUpStep() {
        return 0.6f;
    }

    @Override
    protected boolean burning(Vec3 moved) {
        return true;
    }

    @Override
    protected void drive(VehicleHooks.Input in, boolean hasFuel) {
        boolean manned = getControllingPassenger() != null;
        if (hasFuel && manned) throttle = Mth.clamp(throttle + in.forward() * 0.012f, 0f, 1f);
        else throttle = Math.max(0, throttle - 0.01f);
        boolean brake = manned && in.down();
        if (brake) throttle = Math.max(0, throttle - 0.03f);
        // 지난 틱 배럴 롤이 더한 속도는 빼고 계산 (안 그러면 롤 할 때마다 속도가 불어남)
        Vec3 dm = getDeltaMovement().subtract(lastRollV);
        double speed = dm.length();
        double target = throttle * MAX_SPEED;
        speed += (target - speed) * (target > speed ? 0.02 : 0.012);
        // 에어브레이크 (Ctrl / Z): 강하게 감속, 지상에선 바퀴 브레이크
        if (brake) speed *= onGround() ? 0.88 : 0.95;
        airbrake = brake;
        // 기수 방향: 조종자가 보는 쪽으로 천천히
        float yaw = getYRot(), pitch = getXRot();
        boolean grounded = onGround();
        double gs = Math.sqrt(dm.x * dm.x + dm.z * dm.z);
        if (grounded) {
            // v0.20.0 지상 활주: 앞바퀴 조향처럼 속도에 비례해 천천히 돌고(멈춰 있으면 거의 안 돎),
            // 기수는 수평 고정 → 이륙 속도에 도달해야 조종자가 위를 볼 때 최대 15° 까지 들림
            float steer = (float) Mth.clamp(gs / 0.3, 0.15, 1.0);
            float dy = manned ? Mth.wrapDegrees(in.lookYaw() - yaw) : 0;
            yawVel += (Mth.clamp(dy * 0.06f, -2.2f, 2.2f) * steer - yawVel) * 0.35f;
            float targetPitch = manned && speed >= LIFT_SPEED * 0.8 ? Mth.clamp(in.lookPitch(), -15f, 0f) : 0f;
            pitchVel = (targetPitch - pitch) * 0.12f;
        } else if (manned) {
            float dy = Mth.wrapDegrees(in.lookYaw() - yaw);
            float dp = in.lookPitch() - pitch;
            float agility = (float) Mth.clamp(speed / LIFT_SPEED, 0.25, 1.0);
            // 회전 속도 자체를 부드럽게 보간 → 급격한 꺾임 없이 미끄러지듯
            float agility2 = Math.max(agility, 0.45f);
            yawVel += (Mth.clamp(dy * 0.16f, -7.5f, 7.5f) * agility2 - yawVel) * 0.32f;
            pitchVel += (Mth.clamp(dp * 0.16f, -6.0f, 6.0f) * agility2 - pitchVel) * 0.32f;
        } else {
            yawVel *= 0.8f;
            pitchVel *= 0.8f;
        }
        yaw += yawVel;
        pitch += pitchVel;
        boolean flying = speed > LIFT_SPEED * 0.8;
        pitch = Mth.clamp(pitch, -70f, 70f);
        deltaRotation = 0;
        setYRot(yaw);
        setXRot(pitch);
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        double lift = Mth.clamp(speed / LIFT_SPEED, 0, 1);
        // 속도 방향은 기수 방향을 살짝 늦게 따라감 (관성)
        Vec3 cur = dm.lengthSqr() > 1e-4 ? dm.normalize() : dir;
        Vec3 v = cur.scale(0.25).add(dir.scale(0.75)).normalize().scale(speed);
        double sink = (1 - lift) * 0.35;
        if (grounded && !flying) v = new Vec3(v.x, Math.min(v.y, 0), v.z);
        double vy = v.y - sink * (grounded ? 0 : 1) - (grounded ? 0.04 : 0);
        // v0.20.0 착륙 보조: 지면 가까이에서 기수가 심하게 숙여지지 않았으면 하강 속도를 부드럽게 줄임 (지면 효과·플레어)
        if (!grounded && vy < 0) {
            double agl = heightAboveGround(8);
            if (agl < 6 && pitch < 25f) {
                double maxDescent = -0.08 - agl * 0.035;
                if (vy < maxDescent) vy += (maxDescent - vy) * 0.5;
            }
        }
        Vec3 rv = rollVelocity();
        if (rollTicks > 0) {
            if (rollTicks == ROLL_TIME || rollStart == null) {
                rollStart = position();
                rollRight = Vec3.directionFromRotation(0, getYRot() + 90);
            }
            maxRollSide = Math.max(maxRollSide, Math.abs(position().subtract(rollStart).dot(rollRight)));
        } else rollStart = null;
        lastRollV = rv;
        setDeltaMovement(new Vec3(v.x, vy, v.z).add(rv));
        // 지상: 스로틀을 내리면 굴러가며 서서히 멈춤 (브레이크는 위에서 강하게)
        if (grounded && throttle < 0.05) setDeltaMovement(getDeltaMovement().multiply(0.96, 1, 0.96));
        lastAgl = grounded ? 0 : heightAboveGround(8);
    }

    public double lastAgl;

    /** 바로 아래 지면까지 높이 (max 를 넘으면 max) */
    public double heightAboveGround(double max) {
        var hit = level().clip(new net.minecraft.world.level.ClipContext(position(), position().add(0, -max, 0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, this));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? max : getY() - hit.getLocation().y;
    }

    @Override
    protected void afterMove(Vec3 v) {
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        // v0.20.0: 착륙이 너무 어려워서 기준 완화 (세게 박을 때만 폭발)
        if ((horizontalCollision && h > 1.0) || (verticalCollision && v.y < -0.9)) crash();
    }

    @Override
    public void tick() {
        super.tick();
        if (gunCooldown > 0) gunCooldown--;
        if (missileCooldown > 0) missileCooldown--;
        if (rollCooldown > 0) rollCooldown--;
        if (!level().isClientSide && rollTicks > 0) rollTicks--;
        if (level().isClientSide) {
            if (rollTicks > 0) rollTicks--;
            rollO = roll;
            float bank = onGround() ? 0f : Mth.clamp(-yawRate * 9f, -60f, 60f);   // 지상에선 기울지 않음
            roll += (bank - roll) * (onGround() ? 0.3f : 0.15f);
        }
    }

    @Override
    public void handleAction(ServerPlayer player, int action) {
        super.handleAction(player, action);
        if (getControllingPassenger() != player) return;
        Vec3 dir = Vec3.directionFromRotation(getXRot(), getYRot());
        Vec3 nose = position().add(0, PIVOT, 0).add(dir.scale(4.5 * S));
        if (action == ACTION_FIRE && gunCooldown == 0) {
            if (!player.getAbilities().instabuild && !take(player, ModItems.HEAVY_AMMO.get())) {
                {} /* v0.18.9: 전투 안내 문구 제거 */
                return;
            }
            gunCooldown = 2;
            for (int k = -1; k <= 1; k += 2) {
                Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(k * 0.6 * S);
                Vec3 spread = dir.add(random.nextGaussian() * 0.012, random.nextGaussian() * 0.012, random.nextGaussian() * 0.012).normalize();
                Ballistics.nextKind = 3;
                Ballistics.nextSpeed = 34f;
                Ballistics.shoot((ServerLevel) level(), player, nose.add(side), spread, 120, 6f * GunItem.DAMAGE_SCALE, 0, 1.5f, false, true,
                        level().damageSources().playerAttack(player), e -> e != this && !hasPassenger(e));
            }
            level().playSound(null, nose.x, nose.y, nose.z, ModSounds.RIFLE_FIRE.get(), SoundSource.PLAYERS, 3.0f, 1.35f);
        } else if (action == ACTION_FIRE2 && missileCooldown == 0) {
            if (!player.getAbilities().instabuild && !take(player, ModItems.ROCKET.get())) {
                {} /* v0.18.9: 전투 안내 문구 제거 */
                return;
            }
            missileCooldown = 30;
            Vec3 v = getDeltaMovement().add(dir.scale(2.2));
            level().addFreshEntity(RocketEntity.create(ModEntities.ROCKET.get(), level(), player, nose.add(0, -0.8 * S, 0), v, RocketEntity.MISSILE, 4.0f));
            level().playSound(null, nose.x, nose.y, nose.z, ModSounds.RPG_FIRE.get(), SoundSource.PLAYERS, 3.0f, 1.2f);
        }
    }

    private static boolean take(ServerPlayer p, Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 g = airDismount(passenger);
        return g != null ? g : super.getDismountLocationForPassenger(passenger);
    }
}
