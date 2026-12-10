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
 * 본인 카드면 판매소 대금은 계좌로 바로 입금.
 * 결제는 누가 쓰든 하루 한도(주인이 은행에서 정함, 기본 1,000만) 안에서, 계좌 잔액까지.
 * 남이 쓰면 주인에게 쓴 사람·위치가 뜨고 거래 내역에 남는다 (v0.43.67). 주인은 재발급(분실 신고)으로 옛 카드를 멈춤.
 * 죽을 때 카드는 1% 확률로만 떨어진다 (v0.43.67, {@link CardEvents}).
 */
public final class Cards {
    public static final long DEFAULT_LIMIT = 10_000_000, MAX_LIMIT = 10_000_000_000L, REISSUE_FEE = 400_000;
    public static int CHARGES, ALERTS;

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

    /** 이 카드로 오늘 더 쓸 수 있는 돈 (한도 - 오늘 쓴 돈, 계좌 잔액까지) */
    public static long available(MinecraftServer server, Player p, ItemStack card) {
        if (!valid(server, card)) return 0;
        BankData.Account acc = BankData.get(server).account(owner(card));
        long spent = acc.cardDay == today(server) ? acc.cardSpent : 0;
        return Math.max(0, Math.min(acc.balance, acc.cardLimit - spent));
    }

    /** 주인이 하루 한도를 정함 (0 = 카드 결제 막기) */
    public static Bank.Result setLimit(ServerPlayer p, long limit) {
        BankData d = BankData.get(p.server);
        BankData.Account acc = d.account(p.getUUID());
        if (acc.cardSerial <= 0) return Bank.Result.fail("card_none");
        acc.cardLimit = Math.max(0, Math.min(MAX_LIMIT, Money.floor(limit)));
        d.setDirty();
        return Bank.Result.ok("card_limit_set", Coins.format(acc.cardLimit));
    }

    /** 카드로 amount 결제 (available 안에서만) */
    public static boolean charge(MinecraftServer server, Player p, ItemStack card, long amount, String what) {
        if (amount <= 0) return true;
        if (available(server, p, card) < amount) return false;
        BankData d = BankData.get(server);
        BankData.Account acc = d.account(owner(card));
        acc.balance -= amount;
        long day = today(server);
        if (acc.cardDay != day) {
            acc.cardDay = day;
            acc.cardSpent = 0;
        }
        acc.cardSpent += amount;
        if (!p.getUUID().equals(owner(card))) {
            // v0.43.67 남이 쓰면: 쓴 사람·위치를 주인에게 + 거래 내역에
            String where = where(p);
            d.log(owner(card), "card_other", amount, p.getGameProfile().getName() + " @ " + where);
            ServerPlayer o = server.getPlayerList().getPlayer(owner(card));
            if (o != null) {
                o.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.card.alert",
                        p.getGameProfile().getName(), Coins.format(amount), whereText(where), Coins.format(available(server, o, card)))
                        .withStyle(net.minecraft.ChatFormatting.RED));
                o.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.6f);
            }
            ALERTS++;
        } else d.log(owner(card), "card", amount, what);
        d.setDirty();
        CHARGES++;
        return true;
    }

    /** 쓴 곳: "차원키 X, Y, Z" (차원키는 화면에서 번역: dim.tycooncraft.<키>) */
    public static String where(Player p) {
        return p.level().dimension().location().getPath() + " " + p.getBlockX() + ", " + p.getBlockY() + ", " + p.getBlockZ();
    }

    /** where() 문자열을 보기 좋게: 앞의 차원키를 번역 */
    public static net.minecraft.network.chat.Component whereText(String w) {
        int i = w.indexOf(' ');
        if (i < 0) return net.minecraft.network.chat.Component.literal(w);
        return net.minecraft.network.chat.Component.translatableWithFallback("dim.tycooncraft." + w.substring(0, i), w.substring(0, i)).append(w.substring(i));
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
