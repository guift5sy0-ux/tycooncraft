package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tycooncraft.vehicle.CarEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.43.68 승용차 공용 렌더러 (v0.43.71 세단 S 포함, 모양 스킨): 모양은 CarSkins 에서 (차체 + 바퀴 4개 굴러감·앞바퀴 조향 + 보호구), 돌 때 차체만 살짝 기울어짐 */
public class PassengerCarRenderer extends EntityRenderer<CarEntity> {
    private static final float K = 2f;

    public PassengerCarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 1.3f;
    }

    @Override
    public void render(CarEntity car, float entityYaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        CarSkins.Skin skin = CarSkins.of(car);
        this.shadowRadius = skin.shadow();
        ps.pushPose();
        float yaw = Mth.rotLerp(pt, car.yRotO, car.getYRot());
        ps.mulPose(Axis.YP.rotationDegrees(180f - yaw));
        VehicleModels.hurtWobble(ps, car.getHurtTime(), pt);
        var susp = car.susp();
        VehicleModels.suspension(ps, car, susp, pt);
        VertexConsumer vc = CarShaders.buffer(buffers);   // v0.43.76 시점에 따라 변하는 반사
        float steer = Mth.lerp(pt, car.steerO, car.steer);
        float wheel = Mth.lerp(pt, car.wheelAngleO, car.wheelAngle);
        ps.pushPose();
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean inside = mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() != null && car.hasPassenger(mc.getCameraEntity());
        float fs = Math.abs(Mth.lerp(pt, car.forwardSpeedO, car.forwardSpeed));
        float lean = inside ? 0f : Mth.clamp(steer * fs * 0.3f, -3f, 3f);
        ps.translate(0, 0.45f, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(lean));
        ps.translate(0, -0.45f, 0);
        VehicleModels.body(ps, vc, skin.body(), K, light);
        var cock = CarCockpit.layout(skin);
        if (cock != null && car.ignition() != 0) {           // v0.43.77 등은 시동을 켜야 들어옴 (거는 중엔 흐리게)
            float g = car.ignition() == 2 ? 1f : 0.45f;
            VehicleModels.bodyTint(ps, vc, cock.glowModel(), K, light, g);
        }
        TruckRenderer.kits(ps, vc, car, light, skin.spikes(), skin.plates(), skin.bullbar(), skin.kitShift());
        CarCockpit.render(car, skin, pt, ps, buffers, light);   // v0.43.76 운전대 · 손 · 계기판 (다른 버퍼를 쓰므로 아래에서 vc 다시 받음)
        ps.popPose();
        vc = CarShaders.buffer(buffers);
        float[][] W = skin.wheels();
        for (int i = 0; i < W.length; i++) {
            float[] w = W[i];
            ps.pushPose();
            if (susp != null) ps.translate(0, susp.wheel(i, pt), 0);
            VehicleModels.translateUnits(ps, w[0], w[1], w[2]);
            if (w[2] < 0) ps.mulPose(Axis.YP.rotationDegrees(-steer));
            ps.mulPose(Axis.XP.rotation(wheel));
            VehicleModels.part(ps, vc, skin.wheel(), K, light);
            ps.popPose();
        }
        ps.popPose();
        super.render(car, entityYaw, pt, ps, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CarEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
