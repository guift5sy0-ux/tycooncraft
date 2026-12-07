package com.tycooncraft.vehicle;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/** v0.43.49 차량 보호구: 세단·화물차에 들고 우클릭하면 장착 (회수하면 돌려받음) */
public class VehicleKitItem extends Item {
    private static final List<VehicleKitItem> ALL = new ArrayList<>();
    public final int bit;
    final String tip;

    public VehicleKitItem(Properties p, int bit, String tip) {
        super(p);
        this.bit = bit;
        this.tip = tip;
        ALL.add(this);
    }

    public static List<VehicleKitItem> all() {
        return ALL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(tip).withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.tycooncraft.kit_how").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
