package com.tycooncraft.blackmarket;

import com.tycooncraft.economy.Coins;
import com.tycooncraft.economy.MarketData;
import com.tycooncraft.economy.PriceTable;
import com.tycooncraft.world.StructureBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * 개발용: 모든 아이템의 값을 CSV로 (1개당, v0.43.65부터 고정가: 상점 f=1.05 / 암상인 1.0).
 * 이름은 클라이언트 언어로 (클라이언트 스레드에서 부를 것).
 */
public final class PriceDump {
    static final String[] TRADERS = {"food", "builder", "gear", "gun", "machines", "engineer", "miner", "chemist", "vehicle", "pharmacist", "buyer", "scrap_buyer"};
    static final double F = 1.05, BM_F = 1.0;

    static final class Row {
        double base;
        final Map<String, Double> shopSell = new LinkedHashMap<>(), shopBuy = new LinkedHashMap<>();
        double bmSell = 0, bmBuy = 0;
        String bmSellWho = "", bmBuyWho = "";
    }

    static void minPut(Map<String, Double> m, String k, double v) {
        m.merge(k, v, Math::min);
    }

    public static Path dump(Path out) throws Exception {
        Map<Item, Row> rows = new LinkedHashMap<>();
        for (Item it : BuiltInRegistries.ITEM) {
            double b = PriceTable.basePrice(it);
            if (b > 0) rows.computeIfAbsent(it, k -> new Row()).base = b;
        }
        for (String t : TRADERS) {
            String key = "trader.tycooncraft." + t;
            List<MerchantOffer> pool = StructureBuilder.traderOffers(key);
            if (pool == null) continue;
            boolean buyer = t.endsWith("buyer");
            for (MerchantOffer o : pool) {
                if (buyer) {   // 상인이 사 줌: 낸 물건 1개당 받는 돈
                    Item it = o.getItemCostA().item().value();
                    int n = o.getItemCostA().count();
                    double p = PriceTable.basePrice(it);
                    double won = p > 0 ? p * n * StructureBuilder.TRADER_PAY * (2.1 - F) : StructureBuilder.face(o) * PriceTable.ECON * (2.1 - F);
                    rows.computeIfAbsent(it, k -> new Row()).shopBuy.merge(t, won / n, Math::max);
                } else {
                    ItemStack r = o.getResult();
                    Item it = r.getItem();
                    int n = r.getCount();
                    double h = StructureBuilder.hours(it), p = PriceTable.basePrice(it), won;
                    if (h > 0) won = h * PriceTable.MANUAL_HOUR * StructureBuilder.HOURS_BUY * StructureBuilder.usableMult(it) * n * F;
                    else if (p > 0) won = p * n * StructureBuilder.TRADER_MARKUP * StructureBuilder.usableMult(it) * F;
                    else {
                        var a = o.getItemCostA();
                        won = StructureBuilder.face(o) * PriceTable.ECON * StructureBuilder.usableMult(it) * F;
                    }
                    minPut(rows.computeIfAbsent(it, k -> new Row()).shopSell, t, won / n);
                }
            }
        }
        // 암상인
        for (DealerTrades.E e : DealerTrades.armsPool()) {
            double h = StructureBuilder.hours(e.item());
            double won = h > 0 ? h * PriceTable.MANUAL_HOUR * DealerTrades.SMUGGLE
                    : e.won() > 0 ? e.won() : PriceTable.basePrice(e.item()) * e.count() * StructureBuilder.TRADER_MARKUP * DealerTrades.SMUGGLE;
            won *= StructureBuilder.usableMult(e.item()) * DealerTrades.PRICE_CUT * BM_F;
            bmSell(rows, e, won, "무기 밀수꾼");
        }
        for (DealerTrades.E e : DealerTrades.brokerPool())
            bmSell(rows, e, (e.won() > 0 ? e.won() : DealerTrades.base(e) * DealerTrades.BROKER_MARKUP) * DealerTrades.PRICE_CUT * BM_F, "희귀품 브로커");
        for (DealerTrades.E e : DealerTrades.fenceSalePool())
            bmSell(rows, e, (e.won() > 0 ? e.won() : DealerTrades.base(e) * DealerTrades.FENCE_SALE) * DealerTrades.PRICE_CUT * BM_F, "장물아비(특가)");
        for (DealerTrades.E e : DealerTrades.fenceBuyPool()) bmBuy(rows, e, payOf(e, DealerTrades.FENCE_PAY), "장물아비");
        for (DealerTrades.E e : DealerTrades.bossLoot()) bmBuy(rows, e, payOf(e, DealerTrades.BOSS_PAY), "장물아비(보스 전리품)");

        Files.createDirectories(out.getParent());
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out, StandardCharsets.UTF_8))) {
            w.println("id\tname\tmod\tbase\tsell_station\tshop_sell\tshop_sell_who\tshop_buy\tshop_buy_who\tbm_sell\tbm_sell_who\tbm_buy\tbm_buy_who");
            for (var en : rows.entrySet()) {
                Item it = en.getKey();
                Row r = en.getValue();
                String id = BuiltInRegistries.ITEM.getKey(it).toString();
                String name = Component.translatable(it.getDescriptionId()).getString();
                String ss = "", ssw = "", sb = "", sbw = "";
                if (!r.shopSell.isEmpty()) {
                    var best = Collections.min(r.shopSell.entrySet(), Map.Entry.comparingByValue());
                    ss = fmt(best.getValue());
                    ssw = String.join("/", r.shopSell.keySet());
                }
                if (!r.shopBuy.isEmpty()) {
                    var best = Collections.max(r.shopBuy.entrySet(), Map.Entry.comparingByValue());
                    sb = fmt(best.getValue());
                    sbw = String.join("/", r.shopBuy.keySet());
                }
                w.println(String.join("\t", id, name.replace('\t', ' '), id.startsWith("tycooncraft:") ? "모드" : "바닐라",
                        r.base > 0 ? fmt(r.base) : "", r.base > 0 && !Coins.isCoin(new ItemStack(it)) ? fmt(Math.max(1, Math.round(r.base * (1 - MarketData.SELL_FEE)))) : "",
                        ss, ssw, sb, sbw, r.bmSell > 0 ? fmt(r.bmSell) : "", r.bmSellWho, r.bmBuy > 0 ? fmt(r.bmBuy) : "", r.bmBuyWho));
            }
        }
        return out;
    }

    static void bmSell(Map<Item, Row> rows, DealerTrades.E e, double won, String who) {
        Row r = rows.computeIfAbsent(e.item(), k -> new Row());
        double per = won / e.count();
        if (r.bmSell == 0 || per < r.bmSell) { r.bmSell = per; r.bmSellWho = who; }
    }

    static void bmBuy(Map<Item, Row> rows, DealerTrades.E e, double won, String who) {
        Row r = rows.computeIfAbsent(e.item(), k -> new Row());
        double per = won / e.count();
        if (per > r.bmBuy) { r.bmBuy = per; r.bmBuyWho = who; }
    }

    /** v0.43.66 1개당 값도 100원 단위로 표시 (묶음 거래 총액은 원래 100원 단위) */
    static String fmt(double v) {
        return String.valueOf(com.tycooncraft.economy.Money.unit(v));
    }

    private PriceDump() {}

    /** 실제 거래와 같은 계산 (브로커 판매가 80% 상한 포함) */
    static double payOf(DealerTrades.E e, double rate) {
        long won = Math.max(1, Math.round(DealerTrades.base(e) * rate));
        long cap = DealerTrades.brokerPrice(e.item(), e.count());
        if (cap > 0) won = Math.min(won, cap * 8 / 10);
        return won;
    }
}
