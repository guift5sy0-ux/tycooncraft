package com.tycooncraft.vehicle.bench;

import com.tycooncraft.registry.ModItems;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.43.63 차량 제작기 전용 레시피 (차량·차량 부품·차량 보호구). 칸 하나 = 재료 1개, 16칸, 배치 모양은 상관없음.
 * 값은 PriceTable 이 이 목록으로 계산: 부품 ×1.25, 차량 ×1.15×VEHICLE_MARKUP.
 * 목표(권총 4,550 = 1): 세단 ≈10 · 화물차 ≈20 · 헬기 ≈37 · 전차 ≈60 · 전투기 ≈80
 */
public final class VehicleCrafting {
    public record Recipe(ItemStack result, Map<Item, Integer> needs) {
        public int size() {
            return needs.values().stream().mapToInt(Integer::intValue).sum();
        }
    }

    private static List<Recipe> recipes;

    private static Recipe r(Item result, int count, Object... in) {
        Map<Item, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < in.length; i += 2) m.merge((Item) in[i], (Integer) in[i + 1], Integer::sum);
        return new Recipe(new ItemStack(result, count), m);
    }

    public static List<Recipe> all() {
        if (recipes == null) {
            Item chassis = ModItems.CHASSIS_FRAME.get(), susp = ModItems.SUSPENSION.get(), trans = ModItems.TRANSMISSION.get(), ecu = ModItems.ECU.get(),
                    heavy = ModItems.HEAVY_ENGINE.get(), glass = ModItems.ARMORED_GLASS.get(), track = ModItems.TANK_TRACK.get(), rotor = ModItems.ROTOR.get(),
                    jet = ModItems.JET_ENGINE.get(), plate = ModItems.STEEL_PLATE.get(), rod = ModItems.STEEL_ROD.get();
            List<Recipe> l = new ArrayList<>();
            // 0 차량
            l.add(r(ModItems.CAR_MINI.get(), 1, chassis, 1, ModItems.ENGINE.get(), 1, ModItems.WHEEL.get(), 4, Items.GLASS, 1));   // 권총 ×4.7
            l.add(r(ModItems.CAR.get(), 1, chassis, 1, ModItems.ENGINE.get(), 1, trans, 1, susp, 2, ModItems.WHEEL.get(), 4, Items.GLASS, 1, plate, 4));   // 권총 ×11
            l.add(r(ModItems.CAR_LUX.get(), 1, chassis, 1, heavy, 2, trans, 1, susp, 2, ecu, 1, ModItems.WHEEL.get(), 4, Items.GLASS, 2, Items.LEATHER, 2, Items.GOLD_INGOT, 1));   // 권총 ×34
            l.add(r(ModItems.SUV.get(), 1, chassis, 2, ModItems.ENGINE.get(), 2, trans, 1, susp, 2, ModItems.WHEEL.get(), 5, Items.GLASS, 2, Items.CHEST, 1));   // 권총 ×15 (16칸)
            l.add(r(ModItems.PICKUP.get(), 1, chassis, 2, heavy, 1, trans, 1, susp, 2, ModItems.WHEEL.get(), 4, Items.GLASS, 1, Items.CHEST, 1));
            l.add(r(ModItems.TRUCK.get(), 1, chassis, 2, heavy, 2, trans, 1, susp, 2, ModItems.WHEEL.get(), 4, Items.CHEST, 1));   // 권총 ×30 (v0.43.68)
            l.add(r(ModItems.HELICOPTER.get(), 1, chassis, 1, heavy, 2, rotor, 1, ecu, 2, glass, 1));
            l.add(r(ModItems.TANK.get(), 1, chassis, 2, heavy, 2, track, 2, ModItems.KIT_PLATES.get(), 2, ModItems.GUN_BARREL.get(), 2, ecu, 2, glass, 2, Items.NETHERITE_INGOT, 1));
            l.add(r(ModItems.FIGHTER_JET.get(), 1, chassis, 1, jet, 2, ecu, 2, glass, 1, Items.DIAMOND, 4));
            // 1 차량 부품
            l.add(r(chassis, 1, plate, 6, rod, 3));
            l.add(r(susp, 1, rod, 2, ModItems.STEEL_GEAR.get(), 1, ModItems.RUBBER.get(), 2));
            l.add(r(trans, 1, ModItems.STEEL_GEAR.get(), 4, ModItems.MECHANISM.get(), 2, ModItems.CIRCUIT.get(), 1));
            l.add(r(ecu, 1, ModItems.CIRCUIT.get(), 2, ModItems.ADVANCED_CIRCUIT.get(), 1, ModItems.GOLD_WIRE.get(), 4));
            l.add(r(heavy, 1, ModItems.ENGINE.get(), 2, ModItems.ADVANCED_CIRCUIT.get(), 1, plate, 4));
            l.add(r(glass, 1, Items.GLASS, 4, plate, 1, Items.IRON_BLOCK, 1));
            l.add(r(track, 1, ModItems.WHEEL.get(), 6, plate, 3, ModItems.RUBBER.get(), 4));
            l.add(r(rotor, 1, rod, 6, plate, 2, ModItems.MECHANISM.get(), 1));
            l.add(r(jet, 1, heavy, 1, Items.BLAZE_ROD, 4, Items.NETHERITE_INGOT, 1));
            // 2 차량 보호구 (예전 작업대 레시피와 같은 재료)
            l.add(r(ModItems.KIT_SPIKES.get(), 1, Items.IRON_INGOT, 3, rod, 2, plate, 3));
            l.add(r(ModItems.KIT_PLATES.get(), 1, plate, 8, Items.IRON_BLOCK, 1));
            l.add(r(ModItems.KIT_BULLBAR.get(), 1, rod, 5, Items.IRON_BARS, 2));
            // 3 v0.43.71 세단 모양 스킨 키트 (보호구 탭)
            l.add(r(ModItems.SKIN_KIT_MINI_CROSS.get(), 1, plate, 4, ModItems.WHEEL.get(), 1, ModItems.RUBBER.get(), 2, Items.BLUE_DYE, 2, rod, 2));
            l.add(r(ModItems.SKIN_KIT_CAR_WAGON.get(), 1, plate, 5, Items.GLASS, 3, rod, 2, Items.LIGHT_GRAY_DYE, 2));
            l.add(r(ModItems.SKIN_KIT_LUX_SPORT.get(), 1, plate, 4, ecu, 1, ModItems.RUBBER.get(), 3, Items.RED_DYE, 3, Items.BLACK_DYE, 1));
            l.add(r(ModItems.SKIN_KIT_LUX_WEDGE.get(), 1, plate, 8, Items.IRON_BLOCK, 2, Items.GLOWSTONE_DUST, 2, ecu, 1));
            recipes = List.copyOf(l);
        }
        return recipes;
    }

    /** 0 차량, 1 차량 부품, 2 보호구 */
    public static int category(Recipe rc) {
        Item it = rc.result().getItem();
        if (it instanceof com.tycooncraft.vehicle.VehicleItem) return 0;
        if (it instanceof com.tycooncraft.vehicle.VehicleKitItem || it instanceof com.tycooncraft.vehicle.CarSkinKitItem) return 2;
        return 1;
    }

    private static java.util.Set<Item> made;

    /** 이 제작기에서만 만드는 결과물인가 (툴팁) */
    public static boolean isMadeHere(Item it) {
        if (made == null) {
            java.util.Set<Item> m = new java.util.HashSet<>();
            for (Recipe rc : all()) m.add(rc.result().getItem());
            made = m;
        }
        return made.contains(it);
    }

    public static Item key(ItemStack s) {
        return s.getItem();
    }

    public static int sets(Recipe rc, Map<Item, Integer> have) {
        int n = Integer.MAX_VALUE;
        for (Map.Entry<Item, Integer> e : rc.needs().entrySet()) n = Math.min(n, have.getOrDefault(e.getKey(), 0) / e.getValue());
        return n == Integer.MAX_VALUE ? 0 : n;
    }

    public static Recipe match(Container grid) {
        Map<Item, Integer> have = new LinkedHashMap<>();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (!s.isEmpty()) have.merge(key(s), 1, Integer::sum);
        }
        if (have.isEmpty()) return null;
        for (Recipe rc : all()) if (rc.needs().equals(have)) return rc;
        return null;
    }

    private VehicleCrafting() {}
}
