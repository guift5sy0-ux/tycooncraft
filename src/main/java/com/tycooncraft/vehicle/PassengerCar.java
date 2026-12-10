package com.tycooncraft.vehicle;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * v0.43.68 승용차 공용: 사양(Spec)만 다른 새 차종 (저가형 세단 미니 · 고가형 세단 프레스티지 · SUV · 픽업).
 * 기존 세단 "타이쿤 S"(CarEntity)가 중간 등급. 보호구 장착 가능. 트렁크·짐칸이 있으면 웅크리고 우클릭으로 연다.
 * 스킨(모양) 업데이트: 성능은 이 사양 그대로, 그리는 모양만 바뀜 (클라이언트 CarSkins).
 */
public class PassengerCar extends CarEntity {
    /**
     * @param wheels  바퀴 접지점 (블록, 앞 = -Z) — 서스펜션 계산용
     * @param seats   좌석 (블록)
     * @param storage 트렁크·짐칸 칸 수 (0, 9, 18, 27)
     */
    public record Spec(String id, Supplier<Item> item, double maxSpeed, double accel, float turn, float hp, int fuel, float ram,
                       Vec3[] seats, float[][] wheels, float wheelRadius, float maxPitch, float maxRoll, float stiff, float damp, double hillGravity, double stepLoss,
                       int storage, String hud) {}

    public final Spec spec;
    public final SimpleContainer storage;
    public static int opened;

    public PassengerCar(EntityType<? extends PassengerCar> type, Level level, Spec spec) {
        super(type, level);
        this.spec = spec;
        this.storage = new SimpleContainer(Math.max(1, spec.storage())) {
            @Override
            public boolean stillValid(Player p) {
                return PassengerCar.this.isAlive() && p.distanceToSqr(PassengerCar.this) < 64;
            }
        };
    }

    @Override
    protected int seats() {
        return spec.seats().length;
    }

    @Override
    protected Vec3 seatLocal(int index) {
        return spec.seats()[Math.min(index, spec.seats().length - 1)].add(0, skinDef().seatDy(), 0);
    }

    @Override
    public Item dropItem() {
        return spec.item().get();
    }

    @Override
    public int maxFuel() {
        return spec.fuel();
    }

    @Override
    public float maxHealth() {
        return spec.hp() * skinDef().health();
    }

    @Override
    public String hudName() {
        return spec.hud();
    }

    @Override
    protected double maxSpeed() {
        return spec.maxSpeed() * kitSpeed() * skinDef().speed();   // v0.43.71 GT 스포츠 스킨만 빠름
    }

    @Override
    protected double accel() {
        return spec.accel();
    }

    @Override
    protected float turnBase() {
        return spec.turn();
    }

    @Override
    protected float ramMult() {
        return spec.ram();
    }

    @Override
    protected double hillGravity() {
        return spec.hillGravity();
    }

    @Override
    protected double stepLoss() {
        return spec.stepLoss();
    }

    @Override
    protected Suspension makeSuspension() {
        if (spec == null) return null;   // 부모 생성자에서 먼저 불릴 때
        return new Suspension(spec.wheels(), spec.maxPitch(), spec.maxRoll(), spec.stiff(), spec.damp(), 0.28f).radius(spec.wheelRadius());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (spec.storage() > 0 && player.isSecondaryUseActive() && !(player.getItemInHand(hand).getItem() instanceof VehicleKitItem) && !hasPassenger(player)) {
            if (!level().isClientSide && player instanceof ServerPlayer sp) {
                int rows = spec.storage() / 9;
                MenuType<ChestMenu> mt = rows <= 1 ? MenuType.GENERIC_9x1 : rows == 2 ? MenuType.GENERIC_9x2 : MenuType.GENERIC_9x3;
                sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(mt, id, inv, storage, rows),
                        Component.translatable("container.tycooncraft.car_storage." + spec.id())));
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_DOOR_OPEN, SoundSource.NEUTRAL, 0.6f, 1.2f);
                opened++;
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy() && spec.storage() > 0) Containers.dropContents(level(), blockPosition(), storage);
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (spec.storage() <= 0) return;
        NonNullList<ItemStack> items = NonNullList.withSize(spec.storage(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registryAccess());
        for (int i = 0; i < spec.storage(); i++) storage.setItem(i, items.get(i));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (spec.storage() <= 0) return;
        NonNullList<ItemStack> items = NonNullList.withSize(spec.storage(), ItemStack.EMPTY);
        for (int i = 0; i < spec.storage(); i++) items.set(i, storage.getItem(i));
        ContainerHelper.saveAllItems(tag, items, registryAccess());
    }
}
