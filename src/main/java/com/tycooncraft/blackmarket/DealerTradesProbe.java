package com.tycooncraft.blackmarket;

import net.minecraft.world.item.Items;

/** 테스트용: 드래곤의 숨결 브로커가 vs 장물아비 매입가 (4개) */
public final class DealerTradesProbe {
    public static String breath() {
        long broker = DealerTrades.brokerPrice(Items.DRAGON_BREATH, 4);
        long pay = 0;
        for (DealerTrades.E e : DealerTrades.bossLoot())
            if (e.item() == Items.DRAGON_BREATH) pay = DealerTrades.buy(e, DealerTrades.BOSS_PAY, 4, net.minecraft.util.RandomSource.create()).getResult().getCount()
                    * ((com.tycooncraft.economy.CoinItem) DealerTrades.buy(e, DealerTrades.BOSS_PAY, 4, net.minecraft.util.RandomSource.create()).getResult().getItem()).getValue();
        return broker + "/" + pay + (pay < broker ? "ok" : "BAD");
    }

    private DealerTradesProbe() {}
}
