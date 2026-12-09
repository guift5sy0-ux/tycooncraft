package com.tycooncraft.devtest;

import com.tycooncraft.economy.PriceTable;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.vehicle.bench.VehicleCrafting;
import com.tycooncraft.vehicle.bench.VehicleWorkbenchBlock;
import com.tycooncraft.vehicle.bench.VehicleWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** v0.43.63 차량 제작기: 차량·부품은 여기서만, 값은 총보다 훨씬 비쌈 */
public final class VehicleWorkbenchTest {
    static BlockPos pos;

    static int count(ServerPlayer sp, Item item) {
        int n = 0;
        for (ItemStack s : sp.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    static void put(VehicleWorkbenchMenu m, VehicleCrafting.Recipe rc) {
        int slot = 0;
        for (int i = 0; i < 16; i++) m.grid.setItem(i, ItemStack.EMPTY);
        for (Map.Entry<Item, Integer> e : rc.needs().entrySet())
            for (int n = 0; n < e.getValue(); n++) m.grid.setItem(slot++, new ItemStack(e.getKey()));
    }

    static void run(ServerPlayer sp) {
        var sl = sp.serverLevel();
        sp.getInventory().clearContent();
        pos = sp.blockPosition().relative(sp.getDirection(), 2);
        sl.setBlockAndUpdate(pos, ModBlocks.VEHICLE_WORKBENCH.get().defaultBlockState());
        sp.openMenu(ModBlocks.VEHICLE_WORKBENCH.get().defaultBlockState().getMenuProvider(sl, pos));
        if (!(sp.containerMenu instanceof VehicleWorkbenchMenu m)) {
            System.out.println("[AUTOTEST] v4363 vehicle workbench menu NOT open");
            return;
        }
        // 모든 레시피가 격자 16칸 안에 들어가고, 격자에 놓으면 결과가 뜸
        int fits = 0, shows = 0;
        for (var rc : VehicleCrafting.all()) {
            if (rc.size() <= 16) fits++;
            put(m, rc);
            if (ItemStack.isSameItem(m.getSlot(0).getItem(), rc.result())) shows++;
        }
        // 세단 하나 실제로 만들기 (쉬프트 클릭)
        var car = VehicleCrafting.all().get(0);
        put(m, car);
        m.clicked(0, 0, ClickType.QUICK_MOVE, sp);
        boolean gridEmpty = true;
        for (int i = 0; i < 16; i++) gridEmpty &= m.grid.getItem(i).isEmpty();
        // 보관함에서 재료 채우기
        var chassis = VehicleCrafting.all().get(5);
        sp.getInventory().add(new ItemStack(ModItems.STEEL_PLATE.get(), 12));
        sp.getInventory().add(new ItemStack(ModItems.STEEL_ROD.get(), 6));
        m.fill(sp, 5, true);
        boolean filled = ItemStack.isSameItem(m.getSlot(0).getItem(), chassis.result());
        // 작업대로는 이제 안 됨
        var rm = sl.getRecipeManager();
        List<ItemStack> any = new ArrayList<>();
        for (int i = 0; i < 9; i++) any.add(new ItemStack(i < 4 ? ModItems.WHEEL.get() : i == 4 ? ModItems.ENGINE.get() : i < 7 ? ModItems.STEEL_PLATE.get() : i == 7 ? Items.GLASS : ModItems.CIRCUIT.get()));
        boolean vanillaCar = rm.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, any), sl).isPresent();
        boolean bench = rm.getAllRecipesFor(RecipeType.CRAFTING).stream().anyMatch(h -> h.value().getResultItem(sl.registryAccess()).is(ModItems.VEHICLE_WORKBENCH.get()));
        boolean vanillaTank = rm.getAllRecipesFor(RecipeType.CRAFTING).stream().anyMatch(h -> h.value().getResultItem(sl.registryAccess()).is(ModItems.TANK.get()));
        double pistol = PriceTable.basePrice(ModItems.PISTOL.get());
        StringBuilder pr = new StringBuilder();
        for (Item it : List.of(ModItems.CAR.get(), ModItems.TRUCK.get(), ModItems.HELICOPTER.get(), ModItems.TANK.get(), ModItems.FIGHTER_JET.get()))
            pr.append(' ').append(Math.round(PriceTable.basePrice(it) / pistol * 10) / 10.0);
        System.out.println("[AUTOTEST] v4363 vwb recipes=" + VehicleCrafting.all().size() + " fits=" + fits + " shows=" + shows + " car=" + count(sp, ModItems.CAR.get())
                + " gridEmpty=" + gridEmpty + " filled=" + filled + " vanillaCar=" + vanillaCar + " vanillaTank=" + vanillaTank + " benchRecipe=" + bench
                + " xPistol=" + pr.toString().trim());
        for (int i = 0; i < 16; i++) m.grid.setItem(i, ItemStack.EMPTY);
        sp.getInventory().clearContent();
        // 화면용: 재료 넉넉히
        for (var rc : VehicleCrafting.all())
            if (VehicleCrafting.category(rc) != 0) for (var e : rc.needs().entrySet()) sp.getInventory().add(new ItemStack(e.getKey(), Math.min(64, e.getValue() * 2)));
        for (Item it : List.of(ModItems.CHASSIS_FRAME.get(), ModItems.ENGINE.get(), ModItems.TRANSMISSION.get(), ModItems.SUSPENSION.get(), ModItems.WHEEL.get()))
            sp.getInventory().add(new ItemStack(it, 4));
    }

    static void showcase(ServerPlayer sp) {
        var sl = sp.serverLevel();
        sp.closeContainer();
        if (pos != null) sl.removeBlock(pos, false);
        sp.getInventory().clearContent();
        BlockPos base = BlockPos.containing(-30, sp.getY(), -60);
        Direction[] d = {Direction.NORTH, Direction.EAST, Direction.WEST};
        for (int i = 0; i < 3; i++) {
            sl.setBlockAndUpdate(base.offset(i * 2 - 2, 0, 0), ModBlocks.VEHICLE_WORKBENCH.get().defaultBlockState().setValue(VehicleWorkbenchBlock.FACING, d[i]));
            sl.setBlockAndUpdate(base.offset(i * 2 - 2, 0, 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        sp.teleportTo(sl, base.getX() + 0.5, base.getY() + 0.3, base.getZ() - 2.8, 0f, 30f);
        Item[] parts = {ModItems.VEHICLE_WORKBENCH.get().asItem(), ModItems.CHASSIS_FRAME.get(), ModItems.SUSPENSION.get(), ModItems.TRANSMISSION.get(), ModItems.ECU.get(),
                ModItems.HEAVY_ENGINE.get(), ModItems.ARMORED_GLASS.get(), ModItems.TANK_TRACK.get(), ModItems.ROTOR.get()};
        for (int i = 0; i < 9; i++) sp.getInventory().setItem(i, new ItemStack(parts[i]));
        sp.getInventory().setItem(9, new ItemStack(ModItems.JET_ENGINE.get()));
        sp.getInventory().selected = 0;
    }

    static void cleanup(ServerPlayer sp) {
        var sl = sp.serverLevel();
        BlockPos base = BlockPos.containing(-30, sp.getY(), -60);
        for (int i = 0; i < 3; i++) sl.removeBlock(base.offset(i * 2 - 2, 0, 0), false);
        sp.getInventory().clearContent();
    }

    private VehicleWorkbenchTest() {}
}
