package com.tycooncraft.missile;

import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 발사대 창: 미사일 칸, 레드스톤 블록 칸 + (화면 쪽) 좌표 입력·발사 버튼 */
public class MissileLauncherMenu extends AbstractContainerMenu {
    public final BlockPos pos;
    public final int initX, initZ;
    private final Container inv;
    private final ContainerData data;

    /** 클라이언트 */
    public MissileLauncherMenu(int id, Inventory pinv, RegistryFriendlyByteBuf buf) {
        this(id, pinv, buf.readBlockPos(), buf.readInt(), buf.readInt(), new SimpleContainer(2) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack s) {
                return slot == 0 ? s.is(ModItems.MISSILE.get()) : s.is(Items.REDSTONE_BLOCK);
            }
        }, new SimpleContainerData(1));
    }

    /** 서버 */
    public MissileLauncherMenu(int id, Inventory pinv, MissileLauncherBlockEntity be) {
        this(id, pinv, be.getBlockPos(), be.targetX(), be.targetZ(), be.inv(), new ContainerData() {
            @Override
            public int get(int i) {
                return be.cooldown();
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        });
    }

    private MissileLauncherMenu(int id, Inventory pinv, BlockPos pos, int x, int z, Container inv, ContainerData data) {
        super(ModMenus.MISSILE_LAUNCHER.get(), id);
        this.pos = pos;
        this.initX = x;
        this.initZ = z;
        this.inv = inv;
        this.data = data;
        addSlot(new Slot(inv, 0, 17, 26) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return s.is(ModItems.MISSILE.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addSlot(new Slot(inv, 1, 17, 52) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return s.is(Items.REDSTONE_BLOCK);
            }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(pinv, col + row * 9 + 9, 8 + col * 18, 94 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(pinv, col, 8 + col * 18, 152));
        addDataSlots(data);
    }

    public ItemStack missile() {
        return inv.getItem(0);
    }

    public int redstone() {
        ItemStack s = inv.getItem(1);
        return s.is(Items.REDSTONE_BLOCK) ? s.getCount() : 0;
    }

    public int cooldown() {
        return data.get(0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.is(ModItems.MISSILE.get())) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (stack.is(Items.REDSTONE_BLOCK)) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof MissileLauncherBlockEntity && player.distanceToSqr(pos.getCenter()) < 64;
    }
}
