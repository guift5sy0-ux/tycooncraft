package com.tycooncraft.mixin;

import com.tycooncraft.ship.ShipProxy;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.43.32 배의 가상 칸에 예약된 블록 틱은 배가 직접 돌림 */
@Mixin(LevelTicks.class)
public abstract class LevelTicksProxyMixin<T> {
    @Inject(method = "schedule", at = @At("HEAD"), cancellable = true)
    private void tc$proxyTick(ScheduledTick<T> tick, CallbackInfo ci) {
        if (!ShipProxy.is(tick.pos())) return;
        ci.cancel();
        if (tick.type() instanceof net.minecraft.world.level.block.Block) ShipProxy.schedule(tick.pos(), tick.triggerTick());
    }
}
