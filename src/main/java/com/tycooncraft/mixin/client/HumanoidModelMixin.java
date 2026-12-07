package com.tycooncraft.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.36: 헬파이어 바이크 탑승 자세 (손잡이·발판을 짚음) */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void tycooncraft$bikePose(LivingEntity e, float limbSwing, float limbAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        com.tycooncraft.client.GunTpPose.apply((HumanoidModel<?>) (Object) this, e);   // v0.43.2 총 들기 (바이크 자세가 이어서 덮어씀)
        com.tycooncraft.client.vehicle.HellBikePose.apply((HumanoidModel<?>) (Object) this, e);
        com.tycooncraft.client.InjuryPose.apply((HumanoidModel<?>) (Object) this, e, limbSwing, limbAmount);   // v0.43.48 절뚝거림·부목
    }
}
