package com.tycooncraft.economy;

import com.tycooncraft.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * v0.43.66 은행 카드.
 * 본인: 계좌 잔액까지 결제, 판매소 대금은 계좌로 바로 입금.
 * 남의 카드(주웠거나 훔친): 그 계좌에서 하루 {@link #OTHERS_DAILY} 까지 결제. 주인은 은행에서 재발급(분실 신고)하면 옛 카드가 멈춤.
 */
public final class Cards {
    public static final long OTHERS_DAILY = 10_000_000, REISSUE_FEE = 400_000;
    public static int CHARGES;

    public static ItemStack make(UUID owner, String name, int serial) {
        ItemStack s = new ItemStack(ModItems.BANK_CARD.get());
        CompoundTag t = new CompoundTag();
        t.putUUID("Owner", owner);
        t.putString("Name", name);
        t.putInt("Serial", serial);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return s;
    }

    static CompoundTag tag(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    public static UUID owner(ItemStack s) {
        CompoundTag t = tag(s);
        return t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }

    public static String name(ItemStack s) {
        return tag(s).getString("Name");
    }

    public static int serial(ItemStack s) {
        return tag(s).getInt("Serial");
    }

    public static boolean valid(MinecraftServer server, ItemStack s) {
        UUID o = owner(s);
        if (o == null || serial(s) <= 0) return false;
        return BankData.get(server).account(o).cardSerial == serial(s);
    }

    static long today(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /** 이 사람이 이 카드로 지금 쓸 수 있는 돈 */
    public static long available(MinecraftServer server, Player p, ItemStack card) {
        if (!valid(server, card)) return 0;
        BankData.Account acc = BankData.get(server).account(owner(card));
        if (p.getUUID().equals(owner(card))) return Math.max(0, acc.balance);
        long spent = acc.cardDay == today(server) ? acc.cardSpentByOthers : 0;
        return Math.max(0, Math.min(acc.balance, OTHERS_DAILY - spent));
    }

    /** 카드로 amount 결제 (available 안에서만) */
    public static boolean charge(MinecraftServer server, Player p, ItemStack card, long amount, String what) {
        if (amount <= 0) return true;
        if (available(server, p, card) < amount) return false;
        BankData d = BankData.get(server);
        BankData.Account acc = d.account(owner(card));
        acc.balance -= amount;
        if (!p.getUUID().equals(owner(card))) {
            long day = today(server);
            if (acc.cardDay != day) {
                acc.cardDay = day;
                acc.cardSpentByOthers = 0;
            }
            acc.cardSpentByOthers += amount;
            d.log(owner(card), "card_other", amount, p.getGameProfile().getName());
        } else d.log(owner(card), "card", amount, what);
        d.setDirty();
        CHARGES++;
        return true;
    }

    /** 가진 카드: 본인 카드 먼저, 그다음 남의 카드 (유효한 것만) */
    public static List<ItemStack> cards(MinecraftServer server, Player p) {
        List<ItemStack> own = new ArrayList<>(), other = new ArrayList<>();
        var inv = p.getInventory();
        List<ItemStack> all = new ArrayList<>(inv.items);
        all.addAll(inv.offhand);
        for (ItemStack s : all)
            if (s.getItem() instanceof BankCardItem && valid(server, s)) (p.getUUID().equals(owner(s)) ? own : other).add(s);
        own.addAll(other);
        return own;
    }

    public static ItemStack ownCard(MinecraftServer server, Player p) {
        for (ItemStack s : cards(server, p)) if (p.getUUID().equals(owner(s))) return s;
        return ItemStack.EMPTY;
    }

    /** 현금(동전·지갑) + 카드로 쓸 수 있는 총액 */
    public static long funds(ServerPlayer p) {
        long n = Coins.wallet(p);
        for (ItemStack c : cards(p.server, p)) n += available(p.server, p, c);
        return n;
    }

    /** 현금 먼저, 모자라면 카드로 amount 를 냄. 거스름돈은 지갑(없으면 동전). 실패하면 아무것도 안 바뀜 */
    public static boolean pay(ServerPlayer p, long amount, String what) {
        amount = Money.ceil(amount);
        if (amount <= 0) return true;
        if (funds(p) < amount) return false;
        long cash = Coins.wallet(p);
        if (cash >= amount) {
            long taken = Coins.takeAll(p);
            Coins.give(p, taken - amount);
            return true;
        }
        long rest = amount - cash;
        // 카드로 낼 몫을 먼저 확인·결제
        List<long[]> plan = new ArrayList<>();
        List<ItemStack> cs = cards(p.server, p);
        long left = rest;
        for (int i = 0; i < cs.size() && left > 0; i++) {
            long a = Math.min(left, available(p.server, p, cs.get(i)));
            if (a > 0) {
                plan.add(new long[]{i, a});
                left -= a;
            }
        }
        if (left > 0) return false;
        Coins.takeAll(p);
        for (long[] pl : plan) charge(p.server, p, cs.get((int) pl[0]), pl[1], what);
        return true;
    }

    /** 은행: 카드 발급(처음 무료) · 재발급(옛 카드 정지, 수수료) */
    public static Bank.Result issue(ServerPlayer p) {
        BankData d = BankData.get(p.server);
        BankData.Account acc = d.account(p.getUUID());
        if (acc.name.isEmpty()) acc.name = p.getGameProfile().getName();
        boolean reissue = acc.cardSerial > 0;
        if (reissue) {
            if (acc.balance < REISSUE_FEE) return Bank.Result.fail("card_fee", Coins.format(REISSUE_FEE));
            acc.balance -= REISSUE_FEE;
            d.log(p.getUUID(), "fee", REISSUE_FEE, "card");
        }
        acc.cardSerial++;
        d.setDirty();
        Coins.giveStack(p, make(p.getUUID(), p.getGameProfile().getName(), acc.cardSerial));
        return Bank.Result.ok(reissue ? "card_reissued" : "card_issued", acc.cardSerial);
    }

    private Cards() {}
}
