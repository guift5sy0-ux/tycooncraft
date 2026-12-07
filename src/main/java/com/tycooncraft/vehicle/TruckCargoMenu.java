package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** v0.43.49 화물차 짐칸: 12칸 × 9줄 = 108칸 + 내 인벤토리 */
public class TruckCargoMenu extends AbstractContainerMenu {
    public static final int COLS = 12, ROWS = 9, W = 230, H = 276;
    public static final int GRID_X = 8, GRID_Y = 18, INV_X = 35, INV_Y = 18 + ROWS * 18 + 14;
    final Container cargo;
    @Nullable final TruckEntity truck;

    public TruckCargoMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(TruckEntity.CARGO), inv.player.level().getEntity(buf.readVarInt()) instanceof TruckEntity t ? t : null);
    }

    public TruckCargoMenu(int id, Inventory inv, Container cargo, @Nullable TruckEntity truck) {
        super(ModMenus.TRUCK_CARGO.get(), id);
        this.cargo = cargo;
        this.truck = truck;
        cargo.startOpen(inv.player);
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++) addSlot(new Slot(cargo, c + r * COLS, GRID_X + c * 18, GRID_Y + r * 18));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        int n = TruckEntity.CARGO;
        if (index < n) {
            if (!moveItemStackTo(s, n, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(s, 0, n, false)) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return cargo.stillValid(p);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        cargo.stopOpen(p);
    }
}
