package com.tycooncraft.vehicle;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** v0.43.71 차량 스킨 키트: 들고 그 차종에 우클릭하면 그 차에 스킨이 해금되고 바로 입혀짐 (타고 H 로 바꾸기) */
public class CarSkinKitItem extends Item {
    public final String target, skin;
    public static int applied;

    /** @param target 차종 id (car_mini · car · car_lux) · @param skin 스킨 id (CarSkinDefs) */
    public CarSkinKitItem(Properties p, String target, String skin) {
        super(p.stacksTo(16));
        this.target = target;
        this.skin = skin;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.tycooncraft.skin_kit.for", Component.translatable("entity.tycooncraft." + target)).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.tycooncraft.skin_kit." + skin).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.tycooncraft.skin_kit.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
