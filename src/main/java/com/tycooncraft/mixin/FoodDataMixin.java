package com.tycooncraft.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** v0.43.48 관통상: 배고픔으로 차는 자연 회복을 막음 (포션·의료품 회복은 그대로) */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;heal(F)V"))
    private void tycooncraft$woundNoRegen(Player p, float amount) {
        if (p.hasEffect(com.tycooncraft.registry.ModEffects.GUNSHOT_WOUND)) {
            com.tycooncraft.gear.Injuries.regenBlocked++;
            return;
        }
        p.heal(amount);
    }
}
