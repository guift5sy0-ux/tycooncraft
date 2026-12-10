package com.tycooncraft.devtest;

import com.tycooncraft.economy.*;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.Optional;
import java.util.UUID;

/** v0.43.66 재화 개편: 100원 단위 · 지갑 · 카드 */
public final class MoneyTest {
    static ItemEntity dropped;
    static long walletBefore;

    static void run(ServerPlayer sp) {
        var sl = sp.serverLevel();
        sp.getInventory().clearContent();
        BankData bd = BankData.get(sp.server);
        // 1) 100원 단위
        int not100 = 0, priced = 0;
        for (var e : PriceTable.all().entrySet()) {
            if (e.getValue() <= 0) continue;
            priced++;
            if (e.getValue() % 100 != 0) not100++;
            if (MarketData.get(sp.server).currentPrice(e.getKey()) % 100 != 0) not100++;
        }
        long stacks = 0;
        for (ItemStack s : Coins.toStacks(123_456)) stacks += Coins.valueOf(s);
        boolean noSmall = Coins.denominations().stream().allMatch(c -> c.getValue() >= 100);
        // 2) 지갑: 받는 돈은 지갑으로
        sp.getInventory().setItem(0, new ItemStack(ModItems.WALLET.get()));
        Coins.give(sp, 500_000);
        ItemStack w = sp.getInventory().getItem(0);
        long inWallet = WalletItem.money(w);
        int looseCoins = 0;
        for (ItemStack s : sp.getInventory().items) if (Coins.isCoin(s)) looseCoins++;
        // 줍는 동전 → 지갑 (다음 틱에 확인)
        walletBefore = inWallet;
        dropped = new ItemEntity(sl, sp.getX(), sp.getY(), sp.getZ(), new ItemStack(ModItems.COIN_DIAMOND.get(), 3));
        dropped.setNoPickUpDelay();
        sl.addFreshEntity(dropped);
        // 3) 카드: 본인 발급 → 현금이 모자라면 카드로
        BankData.Account acc = bd.account(sp.getUUID());
        acc.balance = 3_000_000;
        acc.cardSerial = 0;
        var r = Cards.issue(sp);
        ItemStack card = Cards.ownCard(sp.server, sp);
        long cash0 = Coins.wallet(sp);
        boolean paid = Cards.pay(sp, cash0 + 1_000_000, "test");
        long afterCash = Coins.wallet(sp), afterBal = acc.balance;
        // 남의 카드: 하루 1,000만 한도
        UUID other = UUID.nameUUIDFromBytes("victim".getBytes());
        BankData.Account va = bd.account(other);
        va.balance = 50_000_000;
        va.cardSerial = 3;
        va.cardSpent = 0;
        va.cardLimit = Cards.DEFAULT_LIMIT;
        sp.getInventory().add(Cards.make(other, "victim", 3));
        ItemStack stolen = ItemStack.EMPTY;
        for (ItemStack s : sp.getInventory().items) if (s.is(ModItems.BANK_CARD.get()) && other.equals(Cards.owner(s))) stolen = s;
        acc.balance = 0;
        long availOther = Cards.available(sp.server, sp, stolen);
        boolean over = Cards.pay(sp, 12_000_000, "test");
        boolean under = Cards.pay(sp, 9_000_000, "test");
        long victimBal = va.balance;
        String victimLog = va.log.isEmpty() ? "" : va.log.peekFirst().other();
        // v0.43.67 주인이 한도를 정함
        acc.cardSerial = Math.max(1, acc.cardSerial);
        var lr = Cards.setLimit(sp, 5_000_050);
        long ownLimit = acc.cardLimit;
        // v0.43.67 죽을 때 카드는 1%만 떨어짐: 카드 1,000장으로 확인
        java.util.List<net.minecraft.world.entity.item.ItemEntity> drops = new java.util.ArrayList<>();
        for (int i = 0; i < 1000; i++) drops.add(new net.minecraft.world.entity.item.ItemEntity(sl, sp.getX(), sp.getY(), sp.getZ(), Cards.make(other, "victim", 3)));
        drops.add(new net.minecraft.world.entity.item.ItemEntity(sl, sp.getX(), sp.getY(), sp.getZ(), new ItemStack(Items.DIRT)));
        var ev = new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(sp, sl.damageSources().generic(), drops, false);
        CardEvents.onDrops(ev);
        int stayed = 0;
        for (var ie : ev.getDrops()) if (ie.getItem().getItem() instanceof BankCardItem) stayed++;
        CardEvents.KEPT.remove(sp.getUUID());
        va.cardSerial = 4;   // 주인이 재발급(분실 신고)
        boolean dead = !Cards.valid(sp.server, stolen);
        // 4) 상점: 동전이 없어도 지갑·카드로 채움
        acc.balance = 5_000_000;
        WalletItem.setMoney(w, 20_000);
        Villager v = EntityType.VILLAGER.create(sl);
        v.moveTo(sp.getX() + 2, sp.getY(), sp.getZ(), 0, 0);
        v.setNoAi(true);
        sl.addFreshEntity(v);
        VillagerCoins.setOffers(v, java.util.List.of(new MerchantOffer(new ItemCost(ModItems.COIN_DIAMOND.get(), 30), Optional.empty(), new ItemStack(Items.DIAMOND), 10, 0, 0f)));
        v.setTradingPlayer(sp);
        MerchantMenu mm = new MerchantMenu(99, sp.getInventory(), v);
        mm.tryMoveItems(0);
        ItemStack slot0 = mm.getSlot(0).getItem();
        boolean shopFilled = slot0.is(ModItems.COIN_DIAMOND.get()) && slot0.getCount() == 30;
        long shopBal = acc.balance, shopWallet = WalletItem.money(w);
        mm.getSlot(0).set(ItemStack.EMPTY);
        v.setTradingPlayer(null);
        v.discard();
        // 5) 판매소: 본인 카드가 있으면 계좌로 바로
        BlockPos sp0 = sp.blockPosition().relative(sp.getDirection(), 2);
        sl.setBlockAndUpdate(sp0, ModBlocks.SELL_STATION.get().defaultBlockState());
        long bal0 = acc.balance;
        var c = new SimpleContainer(9);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        long stationBefore = -1, stationAfter = -1;
        if (sl.getBlockEntity(sp0) instanceof com.tycooncraft.blockentity.SellStationBlockEntity st) {
            stationBefore = st.balance();
            st.sellContainer(c, sp);
            stationAfter = st.balance();
        }
        long sellIn = acc.balance - bal0;
        sl.removeBlock(sp0, false);
        System.out.println("[AUTOTEST] v4366 priced=" + priced + " not100=" + not100 + " toStacks(123456)=" + stacks + " noSmallCoins=" + noSmall
                + " cobble=" + MarketData.get(sp.server).currentPrice(Items.COBBLESTONE) + " iron=" + PriceTable.basePrice(Items.IRON_INGOT) + " pistol=" + PriceTable.basePrice(ModItems.PISTOL.get())
                + " wallet=" + inWallet + " loose=" + looseCoins + " card=" + !card.isEmpty() + "/" + r.ok() + " cardPay=" + paid + " cash=" + afterCash + " bal=" + afterBal
                + " limit=" + ownLimit + "/" + lr.ok() + " victimLog=" + victimLog + " alerts=" + Cards.ALERTS + " deathDrop=" + stayed + "/1000 dirtKept=" + (ev.getDrops().size() - stayed)
                + " other avail=" + availOther + " over=" + over + " under=" + under + " victimBal=" + victimBal + " deadAfterReissue=" + dead
                + " shopFilled=" + shopFilled + " shopBal=" + shopBal + " shopWallet=" + shopWallet + " sellIn=" + sellIn + " station " + stationBefore + "->" + stationAfter);
    }

    static void pickupCheck(ServerPlayer sp) {
        ItemStack w = Coins.firstWallet(sp);
        System.out.println("[AUTOTEST] v4366 pickup wallet " + walletBefore + "->" + WalletItem.money(w) + " droppedGone=" + (dropped == null || dropped.isRemoved()) + " absorbed=" + WalletEvents.ABSORBED);
    }

    static void shopShow(ServerPlayer sp) {
        ItemStack keep = Coins.firstWallet(sp).copy();
        sp.getInventory().clearContent();
        ItemStack w = new ItemStack(ModItems.WALLET.get());
        WalletItem.setMoney(w, 2_345_600);
        sp.getInventory().setItem(0, w);
        if (!keep.isEmpty() && (dropped == null || !dropped.isRemoved())) {   // 아직 못 주웠으면 같은 지갑으로 계속 확인
            WalletItem.setMoney(w, WalletItem.money(keep));
            walletBefore = WalletItem.money(keep);
        } else walletBefore = WalletItem.money(w) - (dropped != null && dropped.isRemoved() ? 0 : 0);
        sp.getInventory().setItem(1, Cards.make(sp.getUUID(), sp.getGameProfile().getName(), BankData.get(sp.server).account(sp.getUUID()).cardSerial));
        sp.getInventory().selected = 0;
    }

    private MoneyTest() {}
}
