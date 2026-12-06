package com.tycooncraft.mixin;

import com.tycooncraft.ship.ShipProxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.43.32 배의 가상 칸에서 난 소리·효과를 실제 배 위치로 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelProxyMixin {
    @Inject(method = "playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V", at = @At("HEAD"), cancellable = true)
    private void tc$proxySound(Player player, double x, double y, double z, Holder<SoundEvent> sound, SoundSource src, float vol, float pitch, long seed, CallbackInfo ci) {
        if (!ShipProxy.is(x, y, z)) return;
        ci.cancel();
        Vec3 w = ShipProxy.toWorld((ServerLevel) (Object) this, x, y, z);
        if (w != null) ((ServerLevel) (Object) this).playSeededSound(player, w.x, w.y, w.z, sound, src, vol, pitch, seed);
    }

    @Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
    private void tc$proxyEvent(Player player, int type, BlockPos pos, int data, CallbackInfo ci) {
        if (!ShipProxy.is(pos)) return;
        ci.cancel();
        Vec3 w = ShipProxy.toWorld((ServerLevel) (Object) this, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (w != null) ((ServerLevel) (Object) this).levelEvent(player, type, BlockPos.containing(w), data);
    }
}
