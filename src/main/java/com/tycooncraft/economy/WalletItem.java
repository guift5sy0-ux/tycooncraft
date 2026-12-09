package com.tycooncraft.economy;

import com.tycooncraft.registry.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * v0.43.66 지갑: 현금을 한 칸에 금액으로 담는다.
 * 가지고 있으면 줍는 동전·받는 돈이 자동으로 들어가고, 상점에서도 여기서 바로 낸다.
 * 우클릭: 가방의 현금을 지갑에 정리 · 웅크리고 우클릭: 100만원(남은 게 적으면 전부) 꺼내기
 */
public class WalletItem extends Item {
    public static final long TAKE_OUT = 1_000_000;

    public WalletItem(Properties p) {
        super(p);
    }

    public static long money(ItemStack s) {
        return s.getOrDefault(ModComponents.WALLET_MONEY.get(), 0L);
    }

    public static void setMoney(ItemStack s, long v) {
        s.set(ModComponents.WALLET_MONEY.get(), Math.max(0, v));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack w = p.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(w);
        if (p.isShiftKeyDown()) {
            long n = Math.min(TAKE_OUT, money(w));
            if (n <= 0) {
                p.displayClientMessage(Component.translatable("message.tycooncraft.wallet.empty"), true);
                return InteractionResultHolder.fail(w);
            }
            setMoney(w, money(w) - n);
            for (ItemStack c : Coins.toStacks(n)) Coins.giveLoose(p, c);
            p.displayClientMessage(Component.translatable("message.tycooncraft.wallet.out", Coins.format(n), Coins.format(money(w))).withStyle(ChatFormatting.GOLD), true);
        } else {
            long n = Coins.takeLoose(p);
            setMoney(w, money(w) + n);
            p.displayClientMessage(Component.translatable("message.tycooncraft.wallet.in", Coins.format(n), Coins.format(money(w))).withStyle(ChatFormatting.GOLD), true);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7f, 1.3f);
        return InteractionResultHolder.consume(w);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.tycooncraft.wallet.money", Coins.format(money(s))).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("tooltip.tycooncraft.wallet").withStyle(ChatFormatting.GRAY));
    }
}
