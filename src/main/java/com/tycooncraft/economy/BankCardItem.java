package com.tycooncraft.economy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** v0.43.66 은행 카드 (은행 창에서 발급). 우클릭: 결제 가능 금액 보기 */
public class BankCardItem extends Item {
    public BankCardItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!level.isClientSide && p instanceof ServerPlayer sp) {
            if (!Cards.valid(sp.server, s))
                sp.displayClientMessage(Component.translatable("message.tycooncraft.card.dead").withStyle(ChatFormatting.RED), true);
            else
                sp.displayClientMessage(Component.translatable(sp.getUUID().equals(Cards.owner(s)) ? "message.tycooncraft.card.own" : "message.tycooncraft.card.other",
                        Coins.format(Cards.available(sp.server, sp, s))).withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        if (Cards.owner(s) == null) {
            tip.add(Component.translatable("tooltip.tycooncraft.card.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        tip.add(Component.translatable("tooltip.tycooncraft.card.owner", Cards.name(s)).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("tooltip.tycooncraft.card.no", String.format("%04d", Cards.serial(s) * 7919 % 10000), Cards.serial(s)).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.tycooncraft.card.use", Coins.format(Cards.OTHERS_DAILY)).withStyle(ChatFormatting.GRAY));
    }
}
