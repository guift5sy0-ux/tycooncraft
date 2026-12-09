package com.tycooncraft.economy;

import com.tycooncraft.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 금액(₩) ↔ 동전 변환 */
public final class Coins {

    /** 큰 단위부터 */
    public static List<CoinItem> denominations() {
        return List.of(ModItems.GOLD_BAR_1M.get(), ModItems.CHECK_100K.get(), ModItems.BILL_50K.get(), ModItems.COIN_DIAMOND.get(),
                ModItems.BILL_5K.get(), ModItems.COIN_EMERALD.get(), ModItems.COIN_SILVER.get(), ModItems.COIN_GOLD.get());   // v0.43.66 1·10원 삭제
    }

    public static boolean isCoin(ItemStack stack) {
        return stack.getItem() instanceof CoinItem;
    }

    public static long valueOf(ItemStack stack) {
        return stack.getItem() instanceof CoinItem coin ? coin.getValue() * stack.getCount() : 0;
    }

    public static List<ItemStack> toStacks(long amount) {
        amount = Money.floor(amount);   // v0.43.66 100원 미만은 없음
        List<ItemStack> result = new ArrayList<>();
        for (CoinItem coin : denominations()) {
            long count = amount / coin.getValue();
            amount -= count * coin.getValue();
            while (count > 0) {
                int n = (int) Math.min(count, coin.getDefaultMaxStackSize());
                result.add(new ItemStack(coin, n));
                count -= n;
            }
        }
        return result;
    }

    /** 지급: 지갑이 있으면 지갑에 (v0.43.66), 없으면 동전. 인벤토리가 차면 바닥에 떨어뜨린다. */
    public static void give(Player player, long amount) {
        amount = Money.floor(amount);
        if (amount <= 0) return;
        ItemStack w = firstWallet(player);
        if (!w.isEmpty()) {
            WalletItem.setMoney(w, WalletItem.money(w) + amount);
            return;
        }
        for (ItemStack stack : toStacks(amount)) giveStack(player, stack);
    }

    /** 동전 아이템 그대로 (지갑을 거치지 않음) */
    public static void giveLoose(Player player, ItemStack stack) {
        giveStack(player, stack);
    }

    // ── v0.43.66 지갑 ──
    public static List<ItemStack> wallets(Player player) {
        var inv = player.getInventory();
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : inv.items) if (s.getItem() instanceof WalletItem) out.add(s);
        for (ItemStack s : inv.offhand) if (s.getItem() instanceof WalletItem) out.add(s);
        return out;
    }

    public static ItemStack firstWallet(Player player) {
        List<ItemStack> w = wallets(player);
        return w.isEmpty() ? ItemStack.EMPTY : w.get(0);
    }

    /** 가방(+왼손)에 흩어진 동전만 걷음 (지갑은 그대로) */
    public static long takeLoose(Player player) {
        var inv = player.getInventory();
        long total = 0;
        for (int i = 0; i < inv.items.size(); i++)
            if (isCoin(inv.items.get(i))) { total += valueOf(inv.items.get(i)); inv.items.set(i, ItemStack.EMPTY); }
        for (int i = 0; i < inv.offhand.size(); i++)
            if (isCoin(inv.offhand.get(i))) { total += valueOf(inv.offhand.get(i)); inv.offhand.set(i, ItemStack.EMPTY); }
        return total;
    }

    public static void giveStack(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    /** 몹이 떨구는 동전 배율: v0.26.0 ×10, v0.43.57 ×10, v0.43.66 ×40 */
    public static final long DROP_X = 100 * Money.X;

    /** 몹·보스 동전 드롭: 적어 둔 동전 count 개 × DROP_X 만큼을 동전으로 */
    public static List<ItemStack> scaledStacks(long faceValue, int count) {
        return toStacks(faceValue * count * DROP_X);
    }

    /** faceValue = 예전 동전 액면가(구리 1·철 10·금 100·에메랄드 1000·다이아 10000) */
    public static void dropScaled(net.minecraft.world.entity.Entity e, long faceValue, int count) {
        for (ItemStack s : scaledStacks(faceValue, count)) e.spawnAtLocation(s);
    }

    /** 같은 개수로 10배 가치인 동전 (1→10→100→1000→1만→10만→100만) */
    static Item step(Item coin) {
        if (coin == ModItems.COIN_GOLD.get()) return ModItems.COIN_EMERALD.get();
        if (coin == ModItems.COIN_SILVER.get()) return ModItems.BILL_5K.get();
        if (coin == ModItems.COIN_EMERALD.get()) return ModItems.COIN_DIAMOND.get();
        if (coin == ModItems.BILL_5K.get()) return ModItems.BILL_50K.get();
        if (coin == ModItems.COIN_DIAMOND.get()) return ModItems.CHECK_100K.get();
        if (coin == ModItems.CHECK_100K.get()) return ModItems.GOLD_BAR_1M.get();
        return coin;
    }

    public static Item coinFor(long value) {
        for (CoinItem coin : denominations()) if (coin.getValue() == value) return coin;
        return ModItems.COIN_GOLD.get();
    }

    /** 가진 현금 합계: 가방(+왼손)의 동전 + 지갑 (v0.43.66) */
    public static long wallet(Player player) {
        var inv = player.getInventory();
        long total = 0;
        for (int i = 0; i < inv.items.size(); i++) total += valueOf(inv.items.get(i));
        for (ItemStack s : inv.offhand) total += valueOf(s);
        for (ItemStack w : wallets(player)) total += WalletItem.money(w);
        return total;
    }

    /** 현금(동전 + 지갑)을 전부 걷어서 합계를 돌려준다. 거스름돈은 give 로 (지갑이 있으면 지갑에) */
    public static long takeAll(Player player) {
        long total = takeLoose(player);
        for (ItemStack w : wallets(player)) {
            total += WalletItem.money(w);
            WalletItem.setMoney(w, 0);
        }
        return total;
    }

    public static String format(long amount) {
        return String.format("%,d", amount);
    }

    public static String format(double amount) {
        return String.format("%,d", Math.round(amount));   // v0.43.57 소수점 없음
    }

    private Coins() {}
}
