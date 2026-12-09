package com.tycooncraft.economy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * v0.43.66 상점·암상인 결제: 거래를 고르면 바닐라가 맞는 동전을 먼저 채우고,
 * 모자라면 다른 단위 현금 → 지갑 → 카드(본인 → 남의 카드 한도 안) 순으로 정확한 금액을 채운다.
 * (덤: 단위가 안 맞아 돈이 있어도 못 사던 문제도 해결)
 */
public final class MerchantPay {
    public static int FILLS;

    public static void fill(ServerPlayer sp, Container pay, MerchantOffer o) {
        ItemCost[] costs = {o.getItemCostA(), o.getItemCostB().orElse(null)};
        for (int i = 0; i < 2; i++) {
            ItemCost c = costs[i];
            if (c == null || !(c.item().value() instanceof CoinItem coin)) continue;
            ItemStack cur = pay.getItem(i);
            if (c.test(cur) && cur.getCount() >= c.count()) continue;
            long need = coin.getValue() * c.count();
            if (!cur.isEmpty()) {   // 모자란 동전은 다시 가방으로 (현금에 합쳐서 계산)
                pay.setItem(i, ItemStack.EMPTY);
                sp.getInventory().placeItemBackInInventory(cur);
            }
            if (!Cards.pay(sp, need, "shop")) {
                sp.displayClientMessage(Component.translatable("message.tycooncraft.pay.short", Coins.format(need), Coins.format(Cards.funds(sp)))
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            pay.setItem(i, c.itemStack().copy());
            FILLS++;
        }
    }

    private MerchantPay() {}
}
