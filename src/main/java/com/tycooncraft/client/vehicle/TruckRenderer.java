package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tycooncraft.vehicle.TruckEntity;
import com.tycooncraft.vehicle.VehicleEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.43.49 화물차: 차체 + 바퀴 6개(앞 2·뒤 2축) + 보호구 */
public class TruckRenderer extends EntityRenderer<TruckEntity> {
    private static final float K = 2f;
    /** 바퀴 중심 (1/32 블록): 앞 = -Z. 모델 z −9 / 20 / 25.4 단위 → (u−8)×4 */
    private static final float[][] WHEELS = {{33, 16, -68}, {-33, 16, -68}, {35, 16, 48}, {-35, 16, 48}, {35, 16, 69.6f}, {-35, 16, 69.6f}};

    public TruckRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.6f;
    }

    @Override
    public void render(TruckEntity t, float entityYaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        float yaw = Mth.rotLerp(pt, t.yRotO, t.getYRot());
        ps.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        VehicleModels.hurtWobble(ps, t.getHurtTime(), pt);
        var susp = t.susp();
        VehicleModels.suspension(ps, t, susp, pt);   // v0.43.51
        VertexConsumer vc = VehicleModels.buffer(buffers);
        float steer = Mth.lerp(pt, t.steerO, t.steer);
        float wheel = Mth.lerp(pt, t.wheelAngleO, t.wheelAngle);
        ps.pushPose();
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean inside = mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() != null && t.hasPassenger(mc.getCameraEntity());
        float fs = Math.abs(Mth.lerp(pt, t.forwardSpeedO, t.forwardSpeed));
        float lean = inside ? 0f : Mth.clamp(steer * fs * 0.25f, -2.5f, 2.5f);   // 무거워서 덜 기울어짐
        ps.translate(0, 0.6f, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(lean));
        ps.translate(0, -0.6f, 0);
        VehicleModels.body(ps, vc, VehicleModels.TRUCK_BODY, K, light);
        if (inside) VehicleModels.body(ps, vc, VehicleModels.TRUCK_CAB_INSIDE, K, light);   // v0.43.50 운전석 실내 (1인칭)
        kits(ps, vc, t, light, VehicleModels.TRUCK_KIT_SPIKES, VehicleModels.TRUCK_KIT_PLATES, VehicleModels.TRUCK_KIT_BULLBAR, 6f);
        ps.popPose();
        for (int i = 0; i < WHEELS.length; i++) {
            float[] w = WHEELS[i];
            ps.pushPose();
            if (susp != null) ps.translate(0, susp.wheel(i, pt), 0);
            VehicleModels.translateUnits(ps, w[0], w[1], w[2]);
            if (w[2] < 0) ps.mulPose(Axis.YP.rotationDegrees(-steer));
            ps.mulPose(Axis.XP.rotation(wheel));
            if (w[0] < 0) ps.mulPose(Axis.YP.rotationDegrees(180));
            VehicleModels.part(ps, vc, VehicleModels.GANG_TRUCK_WHEEL, K, light);
            ps.popPose();
        }
        ps.popPose();
        super.render(t, entityYaw, pt, ps, buffers, light);
    }

    /** 보호구: 모델 z 를 zs 단위 밀어 만들었으므로 되돌려 그림 */
    static void kits(PoseStack ps, VertexConsumer vc, VehicleEntity v, int light, net.minecraft.client.resources.model.ModelResourceLocation spikes,
                     net.minecraft.client.resources.model.ModelResourceLocation plates, net.minecraft.client.resources.model.ModelResourceLocation bar, float zs) {
        if (v.kits() == 0) return;
        ps.pushPose();
        ps.translate(0, 0, -zs / 8f);
        if (v.hasKit(VehicleEntity.KIT_SPIKES)) VehicleModels.body(ps, vc, spikes, K, light);
        if (v.hasKit(VehicleEntity.KIT_PLATES)) VehicleModels.body(ps, vc, plates, K, light);
        if (v.hasKit(VehicleEntity.KIT_BULLBAR)) VehicleModels.body(ps, vc, bar, K, light);
        ps.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(TruckEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
