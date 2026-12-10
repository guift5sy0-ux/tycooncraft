package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 세단 "타이쿤 S": 4인승. W/S 가속·브레이크(후진), A/D 조향(움직일 때만), 스페이스 경적.
 * 1칸 턱은 그대로 올라감. 빠르게 들이받으면 몹에게 피해.
 */
public class CarEntity extends VehicleEntity {
    public static final double MAX_SPEED = 0.95, MAX_REVERSE = 0.3, ACCEL = 0.022;
    private static final Vec3[] SEATS = {
            new Vec3(-14 / 32.0, 14 / 32.0, 5 / 32.0), new Vec3(14 / 32.0, 14 / 32.0, 5 / 32.0),
            new Vec3(-14 / 32.0, 14 / 32.0, 27 / 32.0), new Vec3(14 / 32.0, 14 / 32.0, 27 / 32.0)};

    /** 클라이언트 표시: 바퀴 회전각, 조향각 */
    public float wheelAngle, wheelAngleO, steer, steerO;

    public CarEntity(EntityType<? extends CarEntity> type, Level level) {
        super(type, level);
    }

    // ── v0.43.71 모양 스킨: 지금 입은 번호(동기화) + 해금된 번호들(비트) ──
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> SKIN =
            net.minecraft.network.syncher.SynchedEntityData.defineId(CarEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private int skinsOwned = 1;
    public static int skinCycles;

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN, 0);
    }

    public int skin() {
        return entityData.get(SKIN);
    }

    public int skinsOwned() {
        return skinsOwned;
    }

    public CarSkinDefs.Def skinDef() {
        var l = CarSkinDefs.of(getType());
        int i = skin();
        return i >= 0 && i < l.size() ? l.get(i) : CarSkinDefs.NONE;
    }

    /** 스킨 바꾸기 (체력 비율은 그대로) */
    public void setSkin(int i) {
        float frac = 1f - getDamage() / effMaxHealth();
        entityData.set(SKIN, i);
        setDamage(effMaxHealth() * (1 - frac));
    }

    /** 다음 해금된 스킨으로 (H) */
    public void cycleSkin(net.minecraft.world.entity.player.Player p) {
        var l = CarSkinDefs.of(getType());
        if (l.size() < 2 || Integer.bitCount(skinsOwned) < 2) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.skin.none"), true);
            return;
        }
        int i = skin();
        do i = (i + 1) % l.size(); while ((skinsOwned & (1 << i)) == 0);
        setSkin(i);
        skinCycles++;
        level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.8f, 1.3f);
        p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.skin.changed",
                net.minecraft.network.chat.Component.translatable(l.get(i).nameKey()), Integer.bitCount(skinsOwned & ((2 << i) - 1)), Integer.bitCount(skinsOwned)), true);
    }

    @Override
    public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof CarSkinKitItem kit) {
            if (!level().isClientSide) {
                int i = CarSkinDefs.index(getType(), kit.skin);
                if (i < 0 || !kit.target.equals(net.minecraft.world.entity.EntityType.getKey(getType()).getPath())) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.skin.wrong_car",
                            net.minecraft.network.chat.Component.translatable("entity.tycooncraft." + kit.target)), true);
                } else if ((skinsOwned & (1 << i)) != 0) {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.skin.already"), true);
                } else {
                    skinsOwned |= 1 << i;
                    setSkin(i);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    CarSkinKitItem.applied++;
                    level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f);
                    level().playSound(null, getX(), getY(), getZ(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.NEUTRAL, 0.5f, 1.4f);
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.skin.applied",
                            net.minecraft.network.chat.Component.translatable(CarSkinDefs.of(getType()).get(i).nameKey())), true);
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }

    /** 아이템으로 회수해도 스킨 유지 */
    @Override
    public net.minecraft.world.item.ItemStack dropStack() {
        var st = super.dropStack();
        if (skinsOwned > 1 || skin() != 0) {
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putInt("Skin", skin());
            tag.putInt("Skins", skinsOwned);
            st.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        }
        return st;
    }

    @Override
    public net.minecraft.world.item.ItemStack getPickResult() {
        return dropStack();
    }

    /** 놓을 때 아이템의 스킨 정보 읽기 */
    public void readItem(net.minecraft.world.item.ItemStack st) {
        var cd = st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (cd == null) return;
        var tag = cd.copyTag();
        skinsOwned = tag.getInt("Skins") | 1;
        int i = tag.getInt("Skin");
        entityData.set(SKIN, (skinsOwned & (1 << i)) != 0 && i < Math.max(1, CarSkinDefs.of(getType()).size()) ? i : 0);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        skinsOwned = tag.getInt("Skins") | 1;
        entityData.set(SKIN, tag.getInt("Skin"));
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Skins", skinsOwned);
        tag.putInt("Skin", skin());
    }

    @Override
    protected int seats() {
        return 4;
    }

    /** v0.43.77 승용차 · 화물차는 X 로 시동을 걸어야 달림 */
    @Override
    public boolean usesIgnition() {
        return true;
    }

    @Override
    protected Vec3 seatLocal(int index) {
        return SEATS[Math.min(index, SEATS.length - 1)].add(0, skinDef().seatDy(), 0);   // v0.43.72 스킨마다 좌석 높이
    }

    @Override
    public Item dropItem() {
        return ModItems.CAR.get();
    }

    @Override
    public int maxFuel() {
        return 18000;
    }

    @Override
    public float maxHealth() {
        return 40f;
    }

    @Override
    public String hudName() {
        return "hud.tycooncraft.name.car";
    }

    @Override
    protected void drive(VehicleHooks.Input in, boolean hasFuel) {
        Vec3 dm = getDeltaMovement();
        Vec3 fwd = forward();
        double speed = dm.x * fwd.x + dm.z * fwd.z;
        float throttle = hasFuel ? in.forward() : 0;
        if (throttle > 0) {
            speed = speed < 0 ? Math.min(0, speed + 0.06) : speed + accel() * (1 - speed / maxSpeed());
        } else if (throttle < 0) {
            speed = speed > 0 ? Math.max(0, speed - 0.06) : speed - ACCEL * 0.6 * (1 + speed / MAX_REVERSE);
        } else {
            speed *= canSteer() ? 0.975 : 0.995;
        }
        if (isInWater()) speed *= 0.85;
        speed = applyHill(speed, throttle);   // v0.43.51 오르막 저항·내리막 가속
        speed = Math.min(speed, maxSpeed() * 1.05);
        if (Math.abs(speed) < 0.003) speed = 0;

        float grip = (float) Math.min(1.0, Math.abs(speed) / 0.05);
        float turnRate = turnBase() - 2.6f * (float) Math.min(1.0, Math.abs(speed) / maxSpeed());
        float turn = canSteer() ? -in.strafe() * turnRate * grip * (speed >= 0 ? 1 : -1) : 0;
        deltaRotation = turn;
        setYRot(getYRot() + turn);

        Vec3 nf = forward();
        double vy = (dm.y - 0.08) * 0.98;
        if (isInWater()) vy = Math.max(vy, -0.06);
        vy = liftY(vy);
        // 약간의 미끄러짐: 옆 방향 속도를 조금 남긴다
        double along = dm.x * fwd.x + dm.z * fwd.z;
        double latX = (dm.x - fwd.x * along) * 0.25, latZ = (dm.z - fwd.z * along) * 0.25;
        setDeltaMovement(nf.x * speed + latX, vy, nf.z * speed + latZ);
    }

    /** v0.43.51 세단 바퀴 4개 (CarRenderer.WHEELS 와 같은 순서, 1/32 블록) */
    @Override
    protected Suspension makeSuspension() {
        return new Suspension(new float[][]{{31 / 32f, -47 / 32f}, {-31 / 32f, -47 / 32f}, {31 / 32f, 47 / 32f}, {-31 / 32f, 47 / 32f}}, 24f, 16f, 0.32f, 0.52f, 0.28f);
    }

    /** 바퀴가 바닥을 딛고 있어 방향을 틀 수 있음 */
    protected boolean canSteer() {
        return onGround();
    }

    protected void onRam(Entity e) {
    }

    /** 세단·화물차는 보호구를 달 수 있음 (갱단 트럭 같은 하위 몹 차량 제외) */
    @Override
    public boolean acceptsKits() {
        return getClass() == CarEntity.class || this instanceof TruckEntity || this instanceof PassengerCar;
    }

    protected double kitSpeed() {
        return hasKit(KIT_PLATES) ? PLATE_SPEED : 1.0;
    }

    protected double maxSpeed() {
        return MAX_SPEED * kitSpeed();
    }

    /** 들이받는 힘 (차종) */
    protected float ramMult() {
        return 1f;
    }

    public static int spikeHits, rams;

    /** 보호구 들이받기 배율: 스파이크 ×1.6, 불바 ×1.4 (화물차는 고정) */
    protected float kitRamMult() {
        return (hasKit(KIT_SPIKES) ? 1.6f : 1f) * (hasKit(KIT_BULLBAR) ? 1.4f : 1f);
    }

    protected double accel() {
        return ACCEL;
    }

    protected float turnBase() {
        return 6.8f;
    }

    protected double liftY(double vy) {
        return vy;
    }

    /** 빠르게 달리다 부딪힌 생명체에게 피해 */
    @Override
    protected void serverTick(Vec3 moved) {
        double sp = moved.horizontalDistance();
        LivingEntity driver = getControllingPassenger();
        if (driver == null) return;
        boolean spikes = hasKit(KIT_SPIKES), bar = hasKit(KIT_BULLBAR);
        // v0.43.49 스파이크: 천천히 움직여도 옆에 닿은 것을 긁음 (0.5초마다 3, 사람은 출혈)
        if (spikes && sp > 0.08 && tickCount % 10 == 0) {
            for (Entity e : level().getEntities(this, getBoundingBox().inflate(0.45), e -> e instanceof LivingEntity && e.isAlive() && !hasPassenger(e))) {
                if (e.hurt(damageSources().mobAttack(driver), 3f)) {
                    com.tycooncraft.gear.Injuries.bleed((LivingEntity) e, 200);
                    spikeHits++;
                }
            }
        }
        double min = spikes ? 0.25 : 0.35;
        if (sp < min) return;
        Vec3 dir = new Vec3(moved.x, 0, moved.z).normalize();
        float mult = ramMult() * kitRamMult();
        for (Entity e : level().getEntities(this, getBoundingBox().inflate(0.3), e -> e instanceof LivingEntity && e.isAlive() && !hasPassenger(e))) {
            if (e.hurt(damageSources().mobAttack(driver), (float) (sp * 14) * mult)) {
                onRam(e);
                rams++;
                double kb = bar ? 2.3 : 1.6;
                e.push(dir.x * sp * kb, 0.35 + (bar ? 0.15 : 0), dir.z * sp * kb);
                if (spikes && e instanceof LivingEntity le) com.tycooncraft.gear.Injuries.bleed(le, 300);
            }
        }
    }
}
