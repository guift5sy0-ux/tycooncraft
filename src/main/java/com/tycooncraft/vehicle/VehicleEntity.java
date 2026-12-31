package com.tycooncraft.vehicle;

import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 자동차·헬리콥터 공통: 연료, 내구도, 좌석, 탑승, 운전석 클라이언트가 직접 움직이는 방식(보트와 같음).
 * 로컬 좌표: 앞 = -Z, 오른쪽 = +X (모델과 같음)
 */
public abstract class VehicleEntity extends Entity implements FueledVehicle {
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> HURT = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMP = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    /** v0.43.77 시동: 0 꺼짐 · 1 시동 거는 중 (스타터) · 2 켜짐 */
    private static final EntityDataAccessor<Byte> IGN = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BYTE);
    public static final int CRANK_TICKS = 22;
    /** 자동 검사용: 운전석에 앉으면 바로 시동 (기존 검사들이 그대로 돌게) */
    public static boolean autoIgnition;
    private int crankT;
    /** v0.43.49 보호구 (비트): 1 스파이크, 2 장갑판, 4 불바 */
    private static final EntityDataAccessor<Byte> KITS = SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BYTE);
    public static final int KIT_SPIKES = 1, KIT_PLATES = 2, KIT_BULLBAR = 4;
    public static int kitsInstalled;
    /** 장갑판: 차체 체력 ×1.6, 받는 피해 ×0.7(폭발 제외), 최고 속도 ×0.9 */
    public static final float PLATE_HP = 1.6f, PLATE_DMG = 0.7f, PLATE_SPEED = 0.9f;

    protected float deltaRotation;
    private Vec3 lastServerPos;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot, lerpXRot;

    /** 클라이언트 표시용: 앞 방향 속도(블록/틱), 회전 속도(도/틱) */
    public float forwardSpeed, forwardSpeedO, yawRate;

    protected VehicleEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    // ── 차종별 사양 ───────────────────────────────────────────────
    protected abstract int seats();

    /** 좌석 위치(블록 단위, 로컬 좌표) — 탑승자 엉덩이 높이 */
    protected abstract Vec3 seatLocal(int index);

    public abstract Item dropItem();

    /** 회수할 때 나오는 아이템 (v0.43.71 승용차는 스킨 정보를 담음) */
    public ItemStack dropStack() {
        return new ItemStack(dropItem());
    }

    /** 조종하는 쪽(운전자 클라이언트 / 무인일 땐 서버)에서 속도와 방향을 정한다 */
    protected abstract void drive(VehicleHooks.Input in, boolean hasFuel);

    /** 이번 틱에 연료를 태우는지 (서버) */
    protected boolean burning(Vec3 moved) {
        return moved.horizontalDistanceSqr() > 1.0E-4;
    }

    protected int fuelPerTick() {
        return 1;
    }

    public abstract float maxHealth();

    // ── 동기화 데이터 ─────────────────────────────────────────────
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FUEL, 0);
        builder.define(DAMAGE, 0f);
        builder.define(HURT, 0);
        builder.define(EMP, 0);
        builder.define(KITS, (byte) 0);
        builder.define(IGN, (byte) 0);
    }

    // ── v0.43.77 시동 ─────────────────────────────────────────────
    /** 시동을 따로 거는 탈것 (승용차 · 화물차) */
    public boolean usesIgnition() {
        return false;
    }

    public int ignition() {
        return entityData.get(IGN);
    }

    public void setIgnition(int v) {
        entityData.set(IGN, (byte) v);
        crankT = 0;
    }

    /** 운전자가 시동 키 (X): 꺼져 있으면 스타터를 돌리고, 켜져 있으면 끔 */
    public void toggleIgnition(Player p) {
        if (!usesIgnition() || getControllingPassenger() != p) return;
        if (ignition() == 0) {
            if (getFuel() <= 0) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("hud.tycooncraft.no_fuel"), true);
                return;
            }
            if (empTicks() > 0) return;
            setIgnition(1);
        } else {
            setIgnition(0);
        }
    }

    private void ignitionTick() {
        if (!usesIgnition()) return;
        int ign = ignition();
        boolean driver = getControllingPassenger() instanceof Player;
        if (!driver || getFuel() <= 0 || empTicks() > 0) {
            if (ign != 0) setIgnition(0);
            return;
        }
        if (ign == 0 && autoIgnition) setIgnition(2);
        if (ign == 1 && ++crankT >= CRANK_TICKS) setIgnition(2);
    }

    public int kits() {
        return entityData.get(KITS);
    }

    public boolean hasKit(int k) {
        return (kits() & k) != 0;
    }

    public void setKits(int k) {
        float frac = healthFraction();
        entityData.set(KITS, (byte) k);
        setDamage(effMaxHealth() * (1 - frac));   // 장갑판을 달거나 떼도 체력 비율은 그대로
    }

    /** 보호구를 달 수 있는 탈것 (바퀴 달린 차) */
    public boolean acceptsKits() {
        return false;
    }

    /** 보호구까지 반영한 차체 체력 */
    public float effMaxHealth() {
        return maxHealth() * (hasKit(KIT_PLATES) ? PLATE_HP : 1f);
    }

    /** EMP 로 먹통인 남은 틱 (조작·엔진 모두 정지) */
    public int empTicks() {
        return entityData.get(EMP);
    }

    public void emp(int ticks) {
        entityData.set(EMP, Math.max(empTicks(), ticks));
    }

    @Override
    public int getFuel() {
        return entityData.get(FUEL);
    }

    public void setFuel(int fuel) {
        entityData.set(FUEL, Mth.clamp(fuel, 0, maxFuel()));
    }

    public float getDamage() {
        return entityData.get(DAMAGE);
    }

    public void setDamage(float d) {
        entityData.set(DAMAGE, Math.max(0, d));
    }

    public int getHurtTime() {
        return entityData.get(HURT);
    }

    @Override
    public float healthFraction() {
        return Mth.clamp(1f - getDamage() / effMaxHealth(), 0f, 1f);
    }

    /** 운전자가 있고 연료가 있으면 시동이 걸린 상태 (양쪽에서 같게 계산됨) */
    public boolean engineRunning() {
        return getFirstPassenger() instanceof Player && getFuel() > 0 && (!usesIgnition() || ignition() == 2);
    }

    // ── 좌표 ──────────────────────────────────────────────────────
    public Vec3 toWorld(Vec3 local) {
        return new Vec3(-local.x, local.y, -local.z).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    public Vec3 forward() {
        return toWorld(new Vec3(0, 0, -1));
    }

    // ── v0.43.51 서스펜션·지형 ─────────────────────────────────────
    private Suspension susp;
    private boolean suspMade;

    /** 지상 탈것만: 접지점·스프링 (null = 없음, 헬기·제트기·바이크) */
    protected Suspension makeSuspension() {
        return null;
    }

    public Suspension susp() {
        if (!suspMade) { suspMade = true; susp = makeSuspension(); }
        return susp;
    }

    /** 경사 중력 (블록/틱² · 경사 1 당). 무거울수록 오르막에서 더 느려짐 */
    protected double hillGravity() {
        return 0.012;
    }

    /** 1칸 턱을 올라설 때 잃는 속도 비율 */
    protected double stepLoss() {
        return 0.12;
    }

    /** 주행 속도에 오르막 저항·내리막 가속을 더함 (조종하는 쪽, 바닥에 있을 때) */
    protected double applyHill(double speed, float throttle) {
        Suspension s = susp();
        if (s == null || !onGround() || isInWater()) return speed;
        if (throttle == 0 && Math.abs(speed) < 0.02) return speed;   // 멈춰 있으면 굴러내려가지 않음 (주차 브레이크)
        double slope = Mth.clamp(s.slope(this), -0.6, 0.6);
        return speed - hillGravity() * slope;
    }

    // ── 틱 ────────────────────────────────────────────────────────
    @Override
    public void tick() {
        if (getHurtTime() > 0) entityData.set(HURT, getHurtTime() - 1);
        super.tick();
        tickLerp();
        preDrive();
        if (isControlledByLocalInstance()) {
            boolean manned = getControllingPassenger() != null;
            boolean dead = empTicks() > 0;
            VehicleHooks.Input in = manned && level().isClientSide && !dead ? VehicleHooks.client.input() : VehicleHooks.Input.NONE;
            drive(in, getFuel() > 0 && !dead && (!usesIgnition() || ignition() == 2));   // v0.43.77 시동이 걸려야 감
            Vec3 before = getDeltaMovement();
            boolean wasGround = onGround();
            double y0 = getY();
            move(MoverType.SELF, before);
            if (susp() != null) groundFollow(wasGround, y0);
            afterMove(before);
        } else {
            deltaRotation = 0;
        }
        // 서버는 운전자 클라이언트가 보낸 위치로 순간 이동하므로(xo도 같이 바뀜) 직접 기억한 위치와 비교
        Vec3 moved;
        if (level().isClientSide) {
            moved = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
        } else {
            Vec3 now = position();
            moved = lastServerPos == null ? Vec3.ZERO : now.subtract(lastServerPos);
            lastServerPos = now;
        }
        Vec3 fwd = forward();
        forwardSpeedO = forwardSpeed;
        forwardSpeed = (float) (moved.x * fwd.x + moved.z * fwd.z);
        yawRate = Mth.wrapDegrees(getYRot() - yRotO);
        if (empTicks() > 0) {
            if (!level().isClientSide) entityData.set(EMP, empTicks() - 1);
            else if (tickCount % 3 == 0)
                level().addParticle(com.tycooncraft.registry.ModParticles.SPARK.get(), getX() + (random.nextDouble() - 0.5) * getBbWidth(),
                        getY() + random.nextDouble() * getBbHeight(), getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 0, 0.05, 0);
        }
        if (level().isClientSide) {
            if (susp() != null) susp().tick(this, forwardSpeed);
            VehicleHooks.client.tick(this);
        } else {
            if (getControllingPassenger() != null && getFuel() > 0 && burning(moved)) setFuel(getFuel() - fuelPerTick());
            ignitionTick();
            serverTick(moved);
            waterTick();
        }
    }

    public static int snaps, stepSlows;

    /**
     * 이동 직후: ① 내리막 붙잡기 — 1칸 이하로 낮아지는 곳은 공중에 뜨지 않고 지면에 붙어 내려감 (2칸 이상 절벽만 낙하)
     * ② 턱을 올라서면 속도를 조금 잃음
     */
    private void groundFollow(boolean wasGround, double y0) {
        Vec3 dm = getDeltaMovement();
        if (wasGround && !onGround() && dm.y <= 0 && !isInWater()
                && !level().noCollision(this, getBoundingBox().move(0, -1.05, 0))) {
            move(MoverType.SELF, new Vec3(0, -1.05, 0));
            setDeltaMovement(dm.x, 0, dm.z);
            snaps++;
        } else if (onGround() && getY() - y0 > 0.35) {
            double k = 1 - stepLoss() * Math.min(1, (getY() - y0));
            setDeltaMovement(dm.x * k, dm.y, dm.z * k);
            stepSlows++;
        }
    }

    // ── 침수 고장: 물에 잠기면 3초 카운트다운 후 고장 ─────────────────
    private int floodTicks;
    public static final int FLOOD_TIME = 60;

    private void waterTick() {
        boolean flooded = getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 0.45;
        if (!flooded) {
            if (floodTicks > 0) {
                floodTicks = 0;
                for (Entity p : getPassengers()) if (p instanceof Player pl)
                    pl.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.vehicle.flood_safe").withStyle(net.minecraft.ChatFormatting.GREEN), true);
            }
            return;
        }
        if (floodTicks % 20 == 0) {
            int left = 3 - floodTicks / 20;
            for (Entity p : getPassengers()) if (p instanceof Player pl)
                pl.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.vehicle.flood", left).withStyle(net.minecraft.ChatFormatting.RED), true);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.0f, 0.7f);
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel sl)
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE, getX(), getY() + 0.8, getZ(), 6, getBbWidth() * 0.3, 0.3, getBbWidth() * 0.3, 0.05);
        if (++floodTicks >= FLOOD_TIME) floodWreck();
    }

    /** 침수로 엔진 고장: 탑승자를 내리고 연기와 함께 차량이 망가진다 (폭발 없음) */
    protected void floodWreck() {
        if (isRemoved()) return;
        for (Entity p : getPassengers()) if (p instanceof Player pl)
            pl.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.vehicle.flood_dead").withStyle(net.minecraft.ChatFormatting.DARK_RED), true);
        ejectPassengers();
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.5f, 0.6f);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.7f, 0.5f);
        if (level() instanceof net.minecraft.server.level.ServerLevel sl)
            sl.sendParticles(com.tycooncraft.registry.ModParticles.SMOKE_LARGE.get(), getX(), getY() + 1, getZ(), 40, getBbWidth() * 0.4, 0.6, getBbWidth() * 0.4, 0.02);
        // 고철 몇 장은 건진다
        spawnAtLocation(new ItemStack(ModItems.STEEL_PLATE.get(), 2));
        discard();
    }

    // ── 충돌·행동 ─────────────────────────────────────────────────
    public static final int ACTION_CRASH = 1, ACTION_FIRE = 2, ACTION_FIRE2 = 3;
    private boolean crashed;

    /** 이동 직후(조종하는 쪽): 충돌 판정 등 */
    protected void afterMove(Vec3 velocityBefore) {
    }

    /** 큰 충돌: 운전자 클라이언트면 서버에 알리고, 서버면 바로 폭발 */
    protected void crash() {
        if (crashed) return;
        crashed = true;
        if (level().isClientSide) VehicleHooks.client.sendAction(this, ACTION_CRASH);
        else explodeWreck();
    }

    /** v0.43.88 터지는 중: 이 폭발에 휘말린 다른 차·드론이 다시 이 차를 터뜨리는 무한 반복을 막음 */
    private boolean exploding;

    public void explodeWreck() {
        if (level().isClientSide || isRemoved() || exploding) return;
        exploding = true;
        level().explode(this, getX(), getY() + 1.0, getZ(), crashPower(), Level.ExplosionInteraction.MOB);
        discard();
    }

    protected float crashPower() {
        return 6.0f;
    }

    /** 서버: 탑승자가 보낸 행동 */
    public void handleAction(net.minecraft.server.level.ServerPlayer player, int action) {
        if (action == ACTION_CRASH && getControllingPassenger() == player) explodeWreck();
    }

    /** 하늘에 떠 있어도 내릴 때는 옆 땅바닥으로 (아래로 내려가며 설 자리를 찾음) */
    protected Vec3 groundDismount(LivingEntity passenger) {
        int seat = Math.max(0, getPassengers().indexOf(passenger));
        double side = seatLocal(seat).x <= 0 ? -1 : 1;
        for (double s : new double[]{side, -side}) {
            Vec3 base = position().add(toWorld(new Vec3(s * (getBbWidth() / 2 + 0.8), 0, seatLocal(seat).z)));
            BlockPos p = BlockPos.containing(base.x, getY() + 1, base.z);
            for (int i = 0; i < 320 && p.getY() > level().getMinBuildHeight(); i++, p = p.below()) {
                BlockPos below = p.below();
                if (level().getBlockState(below).getCollisionShape(level(), below).isEmpty() && level().getFluidState(below).isEmpty()) continue;
                Vec3 at = new Vec3(base.x, p.getY(), base.z);
                if (level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(at))) return at;
                break;
            }
        }
        return null;
    }

    /** 공중이면 기체 바로 아래(약 3칸)에 내려준다. 땅이 가까우면 옆 지면에. */
    protected Vec3 airDismount(LivingEntity passenger) {
        for (double dy : new double[]{3.0, 3.5, 4.0}) {
            Vec3 at = position().add(0, -dy, 0);
            boolean clear = true;
            // 기체와 내릴 곳 사이에 땅이 있으면 (착륙 상태) 지면 하차
            for (int i = 0; i <= (int) dy + 1; i++) {
                BlockPos bp = BlockPos.containing(at.x, getY() - i, at.z);
                if (!level().getBlockState(bp).getCollisionShape(level(), bp).isEmpty()) { clear = false; break; }
            }
            if (clear && level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(at))) return at;
        }
        return groundDismount(passenger);
    }

    /** 모든 쪽에서 운전 계산 전에 (헬기 로터 회전 등) */
    protected void preDrive() {
    }

    protected void serverTick(Vec3 moved) {
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYRot = yRot;
        lerpXRot = xRot;
        lerpSteps = 3;
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetXRot() {
        return lerpSteps > 0 ? lerpXRot : getXRot();
    }

    @Override
    public float lerpTargetYRot() {
        return lerpSteps > 0 ? lerpYRot : getYRot();
    }

    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, lerpXRot);
            lerpSteps--;
        }
    }

    // ── 탑승 ──────────────────────────────────────────────────────
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < seats();
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        int i = Math.max(0, getPassengers().indexOf(passenger));
        if (level().isClientSide && susp() != null) {   // 차체 기울기·높이를 따라 앉음: 눈 높이까지 같이 기울여 머리가 차체와 한 몸
            double eye = passenger.getEyeHeight() * 0.62;
            Vec3 p = susp().pose(seatLocal(i).add(0, eye, 0), getY(), partialTick).subtract(0, eye, 0);
            return toWorld(p);
        }
        return toWorld(seatLocal(i));
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        super.positionRider(passenger, callback);
        if (!hasPassenger(passenger)) return;
        passenger.setYRot(passenger.getYRot() + deltaRotation);
        passenger.setYHeadRot(passenger.getYHeadRot() + deltaRotation);
        clampRotation(passenger);
    }

    protected void clampRotation(Entity passenger) {
        passenger.setYBodyRot(getYRot());
        float f = Mth.wrapDegrees(passenger.getYRot() - getYRot());
        float g = Mth.clamp(f, -120.0F, 120.0F);
        passenger.yRotO += g - f;
        passenger.setYRot(passenger.getYRot() + g - f);
        passenger.setYHeadRot(passenger.getYRot());
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        clampRotation(passenger);
    }

    /** 내릴 때는 차 옆으로 */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        int seat = Math.max(0, getPassengers().indexOf(passenger));
        double side = seatLocal(seat).x <= 0 ? -1 : 1;
        for (double s : new double[]{side, -side}) {
            Vec3 base = position().add(toWorld(new Vec3(s * (getBbWidth() / 2 + 0.7), 0, seatLocal(seat).z)));
            for (double dy : new double[]{0, 1, -1}) {
                Vec3 p = base.add(0, dy, 0);
                AABB box = passenger.getDimensions(Pose.STANDING).makeBoundingBox(p);
                if (level().noCollision(passenger, box) && !level().getBlockState(BlockPos.containing(p).below()).isAir()) return p;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Fuel.value(stack) > 0) {
            if (!level().isClientSide) Fuel.refuel(this, player, hand, getFuel(), maxFuel(), this::setFuel);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.getItem() instanceof VehicleKitItem kit && acceptsKits()) {   // v0.43.49 보호구 달기
            if (!level().isClientSide) {
                if (hasKit(kit.bit)) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.kit_already"), true);
                } else {
                    setKits(kits() | kit.bit);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.8f, 0.9f);
                    level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.NEUTRAL, 1f, 0.8f);
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.kit_installed", stack.isEmpty() ? kit.getDescription() : stack.getHoverName()), true);
                    kitsInstalled++;
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (stack.is(ModItems.STEEL_PLATE.get()) && getDamage() > 0) {
            if (!level().isClientSide) {
                setDamage(getDamage() - effMaxHealth() * 0.25f);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.6f, 1.4f);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide) return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return canAddPassenger(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    // ── 피해 ──────────────────────────────────────────────────────
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) return false;
        if (level().isClientSide || isRemoved() || exploding) return true;
        Entity attacker = source.getEntity();
        if (attacker != null && hasPassenger(attacker)) return false;
        boolean melee = attacker instanceof Player p && source.getDirectEntity() == p && !(p.getMainHandItem().getItem() instanceof GunItem);
        if (melee && ((Player) attacker).getAbilities().instabuild) {
            ejectPassengers();
            discard();
            return true;
        }
        entityData.set(HURT, 10);
        if (!melee && hasKit(KIT_PLATES) && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) amount *= PLATE_DMG;   // 장갑판
        setDamage(getDamage() + (melee ? amount * 6f + 2f : amount));
        gameEvent(GameEvent.ENTITY_DAMAGE, attacker);
        if (getDamage() >= effMaxHealth()) {
            exploding = true;
            ejectPassengers();
            if (melee) {
                spawnAtLocation(dropStack());
                for (VehicleKitItem k : VehicleKitItem.all()) if (hasKit(k.bit)) spawnAtLocation(new ItemStack(k));   // 회수하면 보호구도 돌려받음
            } else {
                level().explode(this, getX(), getY() + 0.6, getZ(), 2.5f, Level.ExplosionInteraction.NONE);
            }
            discard();
        }
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public float maxUpStep() {
        return 1.0f;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(dropItem());
    }

    // ── 저장 ──────────────────────────────────────────────────────
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(FUEL, tag.getInt("Fuel"));
        entityData.set(KITS, tag.getByte("Kits"));
        setDamage(tag.getFloat("Damage"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Fuel", getFuel());
        tag.putFloat("Damage", getDamage());
        tag.putByte("Kits", (byte) kits());
    }
}
