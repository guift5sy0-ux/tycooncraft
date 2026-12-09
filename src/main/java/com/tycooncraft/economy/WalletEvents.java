package com.tycooncraft.economy;

import com.tycooncraft.TycoonCraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** v0.43.66 지갑이 있으면 줍는 동전은 지갑으로 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class WalletEvents {
    public static int ABSORBED;

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre e) {
        var p = e.getPlayer();
        if (p.level().isClientSide) return;
        var ent = e.getItemEntity();
        ItemStack s = ent.getItem();
        if (!Coins.isCoin(s) || ent.hasPickUpDelay()) return;
        ItemStack w = Coins.firstWallet(p);
        if (w.isEmpty()) return;
        long v = Coins.valueOf(s);
        WalletItem.setMoney(w, WalletItem.money(w) + v);
        p.take(ent, s.getCount());
        ent.discard();
        e.setCanPickup(TriState.FALSE);
        ABSORBED++;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2f, 1.6f);
    }

    private WalletEvents() {}
}
