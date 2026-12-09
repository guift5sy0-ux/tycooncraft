package com.tycooncraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.43.66 거래를 고르면 지갑·카드로도 낼 수 있게 (서버만) */
@Mixin(MerchantMenu.class)
public abstract class MerchantPayMixin {
    @Shadow @Final private Merchant trader;
    @Shadow @Final private MerchantContainer tradeContainer;

    @Inject(method = "tryMoveItems", at = @At("TAIL"))
    private void tc$walletCard(int idx, CallbackInfo ci) {
        if (trader.isClientSide() || !(trader.getTradingPlayer() instanceof ServerPlayer sp)) return;
        var offers = ((MerchantMenu) (Object) this).getOffers();
        if (idx < 0 || idx >= offers.size()) return;
        com.tycooncraft.economy.MerchantPay.fill(sp, tradeContainer, offers.get(idx));
    }
}
