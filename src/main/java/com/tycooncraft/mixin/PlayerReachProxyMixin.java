package com.tycooncraft.mixin;

import com.tycooncraft.ship.ShipProxy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.43.32 배 위 블록 창(작업대·화로 등)이 열려 있는 동안 사거리 검사는 실제 배 위치로 */
@Mixin(Player.class)
public abstract class PlayerReachProxyMixin {
    @Inject(method = "canInteractWithBlock", at = @At("HEAD"), cancellable = true)
    private void tc$proxyReach(BlockPos pos, double extra, CallbackInfoReturnable<Boolean> cir) {
        if (!ShipProxy.is(pos)) return;
        Player self = (Player) (Object) this;
        Vec3 w = ShipProxy.toWorld(self.level(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        double r = self.blockInteractionRange() + extra + 1;
        cir.setReturnValue(w != null && self.getEyePosition().distanceToSqr(w) < r * r);
    }
}
