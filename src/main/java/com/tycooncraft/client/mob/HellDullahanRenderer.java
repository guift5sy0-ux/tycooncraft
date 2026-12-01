package com.tycooncraft.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.mob.HellDullahan;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * 헬 듀라한: 머리 없는 갑옷 기사. 자기 투구 머리를 왼손에 등불처럼 들고 다님.
 * 갑옷 틈·투구 눈 틈·잘린 목은 어둠 속에서도 영혼불 색으로 빛남.
 */
public class HellDullahanRenderer extends HumanoidMobRenderer<HellDullahan, HellDullahanRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TycoonCraft.id("hell_dullahan"), "main");
    private static final ResourceLocation TEX = TycoonCraft.id("textures/entity/hell_dullahan.png");
    private static final ResourceLocation GLOW = TycoonCraft.id("textures/entity/hell_dullahan_glow.png");

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0f), 64, 64);
    }

    public HellDullahanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.5f);
        addLayer(new Glow(this));
        addLayer(new HeldHead(this));
    }

    @Override
    public ResourceLocation getTextureLocation(HellDullahan e) {
        return TEX;
    }

    @Override
    protected void scale(HellDullahan e, PoseStack ps, float pt) {
        ps.scale(1.06f, 1.06f, 1.06f);
    }

    /** 휴머노이드 모델: 머리는 숨기고, 걸을 때는 왼팔로 머리를 앞에 들고 있음 */
    public static class Model extends HumanoidModel<HellDullahan> {
        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(HellDullahan e, float limbSwing, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(e, limbSwing, limbAmount, age, headYaw, headPitch);   // (탑승 중이면 끝에서 HellBikePose 가 자세를 덮어씀)
            if (!e.isPassenger()) {
                leftArm.xRot = -0.45f + Mth.cos(age * 0.08f) * 0.04f;
                leftArm.yRot = 0f;
                leftArm.zRot = -0.55f;
            }
            head.visible = false;
            hat.visible = false;
        }
    }

    /** 영혼불 발광 (갑옷 균열·목 단면) */
    private static class Glow extends RenderLayer<HellDullahan, Model> {
        Glow(RenderLayerParent<HellDullahan, Model> p) {
            super(p);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, HellDullahan e, float limbSwing, float limbAmount, float pt, float age, float headYaw, float headPitch) {
            float pulse = 0.75f + 0.25f * Mth.sin(age * 0.2f);
            int c = (int) (255 * pulse);
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    (0xFF << 24) | (c << 16) | (c << 8) | c);
        }
    }

    /** 왼손에 든 투구 머리 (손에 매달려 살짝 흔들림) */
    private static class HeldHead extends RenderLayer<HellDullahan, Model> {
        HeldHead(RenderLayerParent<HellDullahan, Model> p) {
            super(p);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, HellDullahan e, float limbSwing, float limbAmount, float pt, float age, float headYaw, float headPitch) {
            Model m = getParentModel();
            ModelPart arm = m.leftArm, head = m.head;
            ps.pushPose();
            arm.translateAndRotate(ps);
            ps.translate(1f / 16f, 10.5f / 16f, 0f);                                   // 손
            ps.mulPose(new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot).invert());   // 팔 회전을 풀어 머리를 똑바로
            ps.mulPose(com.mojang.math.Axis.ZP.rotation(Mth.sin(age * 0.11f) * 0.12f));       // 대롱대롱
            ps.mulPose(com.mojang.math.Axis.XP.rotation(Mth.cos(age * 0.09f) * 0.08f ));
            ps.scale(0.8f, 0.8f, 0.8f);
            ps.translate(0f, 8.6f / 16f, 0f);                                        // 손 아래로 매달림 (머리 상자 바닥이 피벗)
            float px = head.x, py = head.y, pz = head.z, rx = head.xRot, ry = head.yRot, rz = head.zRot;
            boolean vis = head.visible;
            head.setPos(0, 0, 0);
            head.setRotation(0, 0, 0);
            head.visible = true;
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0f);
            head.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay);
            head.render(ps, buf.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            head.setPos(px, py, pz);
            head.setRotation(rx, ry, rz);
            head.visible = vis;
            ps.popPose();
        }
    }
}
