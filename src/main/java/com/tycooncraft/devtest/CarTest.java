package com.tycooncraft.devtest;

import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.vehicle.PassengerCar;
import com.tycooncraft.vehicle.VehicleEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** v0.43.68 승용차 4종: 언덕 주행 · 트렁크 열기/부서지면 쏟아짐 · 나란히 세운 사진 */
public final class CarTest {
    static List<EntityType<? extends VehicleEntity>> types() {
        return List.of(ModEntities.CAR_MINI.get(), ModEntities.CAR_LUX.get(), ModEntities.SUV.get(), ModEntities.PICKUP.get());
    }

    static void clearRide(ServerPlayer sp) {
        if (sp.getVehicle() != null) { var old = sp.getVehicle(); sp.stopRiding(); old.discard(); }
    }

    /** 내려서 웅크리고 우클릭 → 트렁크 열림? 다이아 넣고 부수면 쏟아짐? */
    static void storage(ServerPlayer sp) {
        if (!(sp.getVehicle() instanceof PassengerCar car)) { System.out.println("[AUTOTEST] v4368 storage noCar"); return; }
        sp.stopRiding();
        sp.teleportTo(car.getX() + 2.2, car.getY(), car.getZ());
        sp.setShiftKeyDown(true);
        int before = PassengerCar.opened;
        car.interact(sp, InteractionHand.MAIN_HAND);
        sp.setShiftKeyDown(false);
        boolean open = sp.containerMenu instanceof ChestMenu;
        int slots = open ? ((ChestMenu) sp.containerMenu).getRowCount() * 9 : 0;
        if (open) sp.containerMenu.getSlot(0).set(new ItemStack(Items.DIAMOND, 3));
        System.out.println("[AUTOTEST] v4368 storage " + EntityType.getKey(car.getType()).getPath() + " open=" + open + " slots=" + slots + " opened+" + (PassengerCar.opened - before)
                + " maxHp=" + car.maxHealth() + " fuel=" + car.maxFuel() + " seats=" + car.getPassengers().size());
    }

    static void storageBreak(ServerPlayer sp) {
        sp.closeContainer();
        var cars = sp.serverLevel().getEntitiesOfClass(PassengerCar.class, sp.getBoundingBox().inflate(8));
        for (PassengerCar c : cars) {
            var box = c.getBoundingBox().inflate(3);
            c.remove(Entity.RemovalReason.KILLED);
            int d = sp.serverLevel().getEntitiesOfClass(ItemEntity.class, box).stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum();
            System.out.println("[AUTOTEST] v4368 storageDrop diamonds=" + d);
            sp.serverLevel().getEntitiesOfClass(ItemEntity.class, box).forEach(Entity::discard);
        }
    }

    /** 다섯 대를 나란히 (미니 · 세단 · 프레스티지 · SUV · 픽업) */
    static void lineup(ServerPlayer sp) {
        clearRide(sp);
        var sl = sp.serverLevel();
        var at = AutoTestClient.hill;
        List<EntityType<? extends VehicleEntity>> all = List.of(ModEntities.CAR_MINI.get(), ModEntities.CAR.get(), ModEntities.CAR_LUX.get(), ModEntities.SUV.get(), ModEntities.PICKUP.get());
        for (int i = 0; i < all.size(); i++) {
            var v = all.get(i).create(sl);
            v.moveTo(at.getX() + 0.5 + (i - 2) * 3.8, at.getY(), at.getZ() - 12.5, 0f, 0f);
            v.setYRot(0f);
            if (i >= 2) v.setKits(VehicleEntity.KIT_SPIKES | VehicleEntity.KIT_BULLBAR | VehicleEntity.KIT_PLATES);   // 긴 차들 보호구 위치 확인
            sl.addFreshEntity(v);
        }
        sp.teleportTo(sl, at.getX() + 0.5, at.getY() + 3.2, at.getZ() - 1.5, 180f, 18f);
        System.out.println("[AUTOTEST] v4368 lineup placed=" + all.size());
    }

    static void lineupClear(ServerPlayer sp) {
        sp.serverLevel().getEntitiesOfClass(VehicleEntity.class, sp.getBoundingBox().inflate(30)).forEach(Entity::discard);
        sp.setInvulnerable(false);
    }

    private CarTest() {}
}
