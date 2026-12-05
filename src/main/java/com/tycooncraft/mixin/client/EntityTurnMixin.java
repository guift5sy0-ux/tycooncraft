package com.tycooncraft.mixin.client;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** v0.43.23: 프로토 디스트로이어에 탄 동안 마우스로 시선을 돌리는 속도에 한계 (ProtoClient.limitTurn) */
@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double tycooncraft$limitYaw(double yRot) {
        return com.tycooncraft.client.mech.ProtoClient.limitTurn((Entity) (Object) this, yRot, true);
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double tycooncraft$limitPitch(double xRot) {
        return com.tycooncraft.client.mech.ProtoClient.limitTurn((Entity) (Object) this, xRot, false);
    }
}
