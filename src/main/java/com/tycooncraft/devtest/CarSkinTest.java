package com.tycooncraft.devtest;

import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.vehicle.CarEntity;
import com.tycooncraft.vehicle.CarSkinDefs;
import com.tycooncraft.vehicle.CarSkinKitItem;
import com.tycooncraft.vehicle.PassengerCar;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** v0.43.71 세단 모양 스킨: 전시장 사진 · 키트 해금 · H 순환 · 아이템 회수 유지 · GT 성능 */
public final class CarSkinTest {
    record Show(EntityType<? extends CarEntity> type, int skin) {}

    static List<Show> shows() {
        return List.of(new Show(ModEntities.CAR_MINI.get(), 1), new Show(ModEntities.CAR.get(), 1),
                new Show(ModEntities.CAR_LUX.get(), 1), new Show(ModEntities.CAR_LUX.get(), 2));
    }

    static void spawn(ServerPlayer sp, int i) {
        var sl = sp.serverLevel();
        sl.getEntitiesOfClass(CarEntity.class, sp.getBoundingBox().inflate(40)).forEach(Entity::discard);
        var at = AutoTestClient.hill;
        Show s = shows().get(i);
        CarEntity c = s.type().create(sl);
        c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() - 12.5, 0f, 0f);
        c.setYRot(0f);
        c.readItem(stackWith(s.type(), s.skin()));
        sl.addFreshEntity(c);
        AutoTestClient.hillVeh = c.getId();
        sp.teleportTo(sl, at.getX() + 0.5, at.getY() + 1, at.getZ() - 2.5, 180f, 10f);
        System.out.println("[AUTOTEST] v4371 show " + CarSkinDefs.of(s.type()).get(s.skin()).id() + " skin=" + c.skin());
    }

    static ItemStack stackWith(EntityType<?> t, int skin) {
        var st = new ItemStack(ModItems.CAR.get());
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("Skin", skin);
        tag.putInt("Skins", 1 | (1 << skin));
        st.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return st;
    }

    /** 키트로 해금 → H 순환 → 회수 아이템에 남음 → 다시 놓으면 그대로 · GT 성능 */
    static void logic(ServerPlayer sp) {
        var sl = sp.serverLevel();
        sl.getEntitiesOfClass(CarEntity.class, sp.getBoundingBox().inflate(40)).forEach(Entity::discard);
        PassengerCar lux = (PassengerCar) ModEntities.CAR_LUX.get().create(sl);
        lux.moveTo(sp.getX() + 3, sp.getY(), sp.getZ(), 0f, 0f);
        sl.addFreshEntity(lux);
        double baseSpeed = speed(lux);
        float baseHp = lux.maxHealth();
        // 다른 차종 키트 → 거부
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SKIN_KIT_CAR_WAGON.get()));
        lux.interact(sp, InteractionHand.MAIN_HAND);
        boolean wrongRejected = lux.skin() == 0 && sp.getMainHandItem().getCount() == 1;
        // GT 키트 → 해금·입힘·소모
        boolean wasCreative = sp.getAbilities().instabuild;
        sp.getAbilities().instabuild = false;
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SKIN_KIT_LUX_SPORT.get()));
        lux.interact(sp, InteractionHand.MAIN_HAND);
        boolean applied = lux.skin() == 1 && sp.getMainHandItem().isEmpty();
        double sportSpeed = speed(lux);
        float sportHp = lux.maxHealth();
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SKIN_KIT_LUX_WEDGE.get()));
        lux.interact(sp, InteractionHand.MAIN_HAND);
        sp.getAbilities().instabuild = wasCreative;
        // H 순환: 2(웨지) → 0 → 1 → 2
        StringBuilder cyc = new StringBuilder("" + lux.skin());
        for (int k = 0; k < 3; k++) { lux.cycleSkin(sp); cyc.append(">").append(lux.skin()); }
        // 회수 → 아이템 → 다시 놓기
        lux.setSkin(1);
        ItemStack drop = lux.dropStack();
        PassengerCar again = (PassengerCar) ModEntities.CAR_LUX.get().create(sl);
        again.readItem(drop);
        // 기본 차는 스킨 하나라 H 안내만
        CarEntity plain = ModEntities.CAR.get().create(sl);
        int before = plain.skin();
        plain.cycleSkin(sp);
        System.out.printf("[AUTOTEST] v4371 skinlogic wrongRejected=%s applied=%s owned=%d cycle=%s dropSkin=%d againSkin=%d againOwned=%d plainStays=%s speed=%.3f->%.3f hp=%.0f->%.0f kitsApplied=%d defs=%d/%d/%d%n",
                wrongRejected, applied, lux.skinsOwned(), cyc, drop.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getInt("Skin"),
                again.skin(), again.skinsOwned(), plain.skin() == before, baseSpeed, sportSpeed, baseHp, sportHp, CarSkinKitItem.applied,
                CarSkinDefs.of(ModEntities.CAR_MINI.get()).size(), CarSkinDefs.of(ModEntities.CAR.get()).size(), CarSkinDefs.of(ModEntities.CAR_LUX.get()).size());
        lux.discard();
        sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    static double speed(PassengerCar c) {
        try {
            var m = PassengerCar.class.getDeclaredMethod("maxSpeed");
            m.setAccessible(true);
            return (double) m.invoke(c);
        } catch (Exception e) {
            return -1;
        }
    }

    private CarSkinTest() {}
}
