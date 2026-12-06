package com.tycooncraft.mixin;

import com.tycooncraft.ship.ShipEntity;
import com.tycooncraft.ship.ShipProxy;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.43.32 배의 가상 칸 좌표 → 배의 셀 (ShipProxy) */
@Mixin(Level.class)
public abstract class LevelProxyMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void tc$proxyState(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (!ShipProxy.is(pos)) return;
        ShipEntity s = ShipProxy.ship((Level) (Object) this, pos);
        if (s != null) cir.setReturnValue(s.proxyState(pos));
    }

    @Inject(method = "getBlockEntity", at = @At("HEAD"), cancellable = true)
    private void tc$proxyBe(BlockPos pos, CallbackInfoReturnable<BlockEntity> cir) {
        if (!ShipProxy.is(pos)) return;
        ShipEntity s = ShipProxy.ship((Level) (Object) this, pos);
        if (s != null) cir.setReturnValue(s.proxyBlockEntity(pos));
    }

    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void tc$proxySet(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
        if (!ShipProxy.is(pos)) return;
        ShipEntity s = ShipProxy.ship((Level) (Object) this, pos);
        if (s != null) cir.setReturnValue(s.proxySetBlock(pos, state, flags, depth));
    }
}
