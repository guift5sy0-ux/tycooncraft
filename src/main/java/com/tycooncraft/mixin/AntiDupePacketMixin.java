package com.tycooncraft.mixin;

import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.WrittenBookContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v0.43.65 바닐라 1.21.1 복사 버그 막기 (서버).
 * 1) 책 복사: 제목이 저장 한도(32자)보다 긴 서명은 거부 → 플레이어 데이터 저장 실패·되돌리기가 안 생김
 * 2) 삼지창 복사: 삼지창을 당기는 동안 보관함 클릭은 무시 (클라이언트 화면은 서버 상태로 다시 맞춤)
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class AntiDupePacketMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleEditBook", at = @At("HEAD"), cancellable = true)
    private void tc$longTitle(ServerboundEditBookPacket p, CallbackInfo ci) {
        if (p.title().isPresent() && p.title().get().length() > WrittenBookContent.TITLE_MAX_LENGTH) {
            com.tycooncraft.economy.AntiDupe.BOOKS_BLOCKED++;
            ci.cancel();
        }
    }

    @Inject(method = "handleContainerClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"), cancellable = true)
    private void tc$tridentCharge(ServerboundContainerClickPacket p, CallbackInfo ci) {
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof TridentItem) {
            com.tycooncraft.economy.AntiDupe.TRIDENT_CLICKS_BLOCKED++;
            player.containerMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
