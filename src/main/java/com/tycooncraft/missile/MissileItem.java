package com.tycooncraft.missile;

import com.tycooncraft.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * v0.42 TC-600 탄도 미사일. 미사일 발사대에 넣고 좌표를 입력해 쏨.
 * 제작할 때 3% 확률로 불발탄이 되고, 바로 이름·설명에 표시됨 (떨어져도 터지지 않음).
 */
public class MissileItem extends Item {
    public static final double DUD_CHANCE = 0.03;

    public MissileItem(Properties p) {
        super(p);
    }

    public static boolean isDud(ItemStack s) {
        return Boolean.TRUE.equals(s.get(ModComponents.MISSILE_DUD.get()));
    }

    @Override
    public Component getName(ItemStack stack) {
        return isDud(stack) ? Component.translatable("item.tycooncraft.missile.dud").withStyle(ChatFormatting.RED) : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.tycooncraft.missile", MissileLauncherBlockEntity.MAX_RANGE, MissileLauncherBlockEntity.REDSTONE_COST)
                .withStyle(ChatFormatting.GRAY));
        if (isDud(stack)) tip.add(Component.translatable("tooltip.tycooncraft.missile.dud").withStyle(ChatFormatting.RED));
    }
}
