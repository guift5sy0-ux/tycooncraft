package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModItems;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.43.49 화물차 "타이쿤 카고": 캡오버 탑차. 2인승, 짐칸 108칸 (웅크리고 우클릭으로 열기, 부서지면 짐이 쏟아짐).
 * 세단보다 느리고 둔하지만 단단하고(체력 200), 들이받기 ×1.3 고정. 보호구 장착 가능.
 */
public class TruckEntity extends CarEntity {
    public static final int CARGO = 108;
    private static final Vec3[] SEATS = {new Vec3(-14 / 32.0, 22 / 32.0, -54 / 32.0), new Vec3(14 / 32.0, 22 / 32.0, -54 / 32.0)};
    public final SimpleContainer cargo = new SimpleContainer(CARGO) {
        @Override
        public boolean stillValid(Player p) {
            return TruckEntity.this.isAlive() && p.distanceToSqr(TruckEntity.this) < 64;
        }
    };
    public static int opened;

    public TruckEntity(EntityType<? extends TruckEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected int seats() {
        return 2;
    }

    @Override
    protected Vec3 seatLocal(int index) {
        return SEATS[Math.min(index, SEATS.length - 1)];
    }

    @Override
    public Item dropItem() {
        return ModItems.TRUCK.get();
    }

    @Override
    public int maxFuel() {
        return 24000;
    }

    @Override
    public float maxHealth() {
        return 200f;   // v0.43.50: 70 → 200
    }

    @Override
    public String hudName() {
        return "hud.tycooncraft.name.truck";
    }

    @Override
    protected double maxSpeed() {
        return 0.72 * kitSpeed();
    }

    @Override
    protected double accel() {
        return 0.015;
    }

    @Override
    protected float turnBase() {
        return 5.0f;
    }

    @Override
    protected float ramMult() {
        return 1.3f;
    }

    /** v0.43.51 바퀴 6개 (TruckRenderer.WHEELS 순서): 무거워서 서스펜션이 느긋하고 오르막에 약함 */
    @Override
    protected Suspension makeSuspension() {
        return new Suspension(new float[][]{{33 / 32f, -68 / 32f}, {-33 / 32f, -68 / 32f}, {35 / 32f, 48 / 32f}, {-35 / 32f, 48 / 32f}, {35 / 32f, 69.6f / 32f}, {-35 / 32f, 69.6f / 32f}},
                20f, 14f, 0.24f, 0.58f, 0.3f).radius(0.5f);
    }

    @Override
    protected double hillGravity() {
        return 0.016;
    }

    @Override
    protected double stepLoss() {
        return 0.2;
    }

    /** v0.43.50 화물차 들이받기는 ×1.3 고정 (스파이크·불바로 더 오르지 않음) */
    @Override
    protected float kitRamMult() {
        return 1f;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() && !(player.getItemInHand(hand).getItem() instanceof VehicleKitItem) && !hasPassenger(player)) {
            if (!level().isClientSide && player instanceof ServerPlayer sp) {
                sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new TruckCargoMenu(id, inv, cargo, this), Component.translatable("container.tycooncraft.truck_cargo")),
                        buf -> buf.writeVarInt(getId()));
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_DOOR_OPEN, SoundSource.NEUTRAL, 0.8f, 0.8f);
                opened++;
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.interact(player, hand);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) Containers.dropContents(level(), blockPosition(), cargo);   // 부서지면 짐이 쏟아짐
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NonNullList<ItemStack> items = NonNullList.withSize(CARGO, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registryAccess());
        for (int i = 0; i < CARGO; i++) cargo.setItem(i, items.get(i));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        NonNullList<ItemStack> items = NonNullList.withSize(CARGO, ItemStack.EMPTY);
        for (int i = 0; i < CARGO; i++) items.set(i, cargo.getItem(i));
        ContainerHelper.saveAllItems(tag, items, registryAccess());
    }
}
