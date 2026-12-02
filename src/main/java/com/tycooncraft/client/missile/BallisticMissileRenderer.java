package com.tycooncraft.client.missile;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tycooncraft.client.vehicle.VehicleModels;
import com.tycooncraft.missile.BallisticMissile;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 날아가는 미사일: 진행 방향으로 머리를 향함 (모델은 +Y가 머리) */
public class BallisticMissileRenderer extends EntityRenderer<BallisticMissile> {
    public BallisticMissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0f;
    }

    @Override
    public void render(BallisticMissile m, float entityYaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        float yaw = Mth.rotLerp(pt, m.yRotO, m.getYRot());
        float pitch = Mth.lerp(pt, m.xRotO, m.getXRot());
        ps.pushPose();
        ps.translate(0, 0.4, 0);
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        ps.mulPose(Axis.XP.rotationDegrees(90f - pitch));
        VehicleModels.part(ps, VehicleModels.cutout(buffers), VehicleModels.MISSILE, MissileLauncherRenderer.K, LightTexture.FULL_BRIGHT);
        ps.popPose();
        super.render(m, entityYaw, pt, ps, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BallisticMissile m) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
