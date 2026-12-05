package com.tycooncraft.client.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.mob.CartelBoss;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Map;

/** v0.43.16 카르텔 두목 "엘 파트론" 전용 렌더러 + 애니메이션 (scripts/gen_cartel.py 모델) */
public class CartelKingpinRenderer extends MobRenderer<CartelBoss, CartelKingpinRenderer.Model> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TycoonCraft.id("cartel_kingpin"), "main");
    private static final ResourceLocation TEX = TycoonCraft.id("textures/entity/cartel_kingpin.png");
    public static final float SCALE = 1.0f;

    public CartelKingpinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 1.0f);
        addLayer(new GlowLayer<>(this, TycoonCraft.id("textures/entity/cartel_kingpin_glow.png")));
    }

    @Override
    public ResourceLocation getTextureLocation(CartelBoss e) {
        return TEX;
    }

    @Override
    protected void scale(CartelBoss e, PoseStack ps, float pt) {
        ps.scale(SCALE, SCALE, SCALE);
    }

    public static class Model extends HierarchicalModel<CartelBoss> {
        private final ModelPart root;
        private final Map<String, ModelPart> b;

        public Model(ModelPart root) {
            this.root = root;
            this.b = CartelKingpinGeo.bones(root);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        private static float pt() {
            return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        }

        @Override
        public void setupAnim(CartelBoss e, float limb, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            ModelPart body = b.get("body"), head = b.get("head"), ra = b.get("right_arm"), la = b.get("left_arm"), ll = b.get("left_leg"), rl = b.get("right_leg");
            ModelPart tail = b.get("coat_tail"), pod = b.get("pod"), gren = b.get("grenade"), hat = b.get("hat");
            float p = pt();
            int a = e.attack();
            float t = e.animT + p;
            float w = Mth.cos(limb * 0.55f) * 0.8f * amount;
            // 걷기·숨쉬기
            ll.xRot = w;
            rl.xRot = -w;
            body.yRot = Mth.cos(limb * 0.55f) * 0.05f * amount;
            body.xRot = Mth.sin(age * 0.09f) * 0.012f;
            tail.xRot = 0.08f + Math.abs(Mth.sin(limb * 0.55f)) * 0.3f * amount + Mth.sin(age * 0.07f) * 0.03f;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = Mth.clamp(pitch, -40, 40) * Mth.DEG_TO_RAD;
            ModelPart gun = b.get("minigun");
            ra.xRot = -0.75f + w * 0.15f;   // 허리춤에 미니건
            ra.zRot = 0.08f;
            gun.xRot = -0.35f;
            la.xRot = -w * 0.6f;
            la.zRot = -0.08f - Mth.sin(age * 0.06f) * 0.03f;
            gren.visible = false;
            float pr = Mth.clamp(pitch, -40, 40) * Mth.DEG_TO_RAD;
            b.get("barrels").yRot = Mth.lerp(p, e.spinO, e.spin);
            switch (a) {
                case CartelBoss.MINIGUN -> {
                    float raise = Math.min(1f, t / 6f);
                    ra.xRot = Mth.lerp(raise, ra.xRot, -1.05f + pr * 0.6f);   // 팔은 비스듬히, 총은 수평으로 (엉덩이 높이 사격)
                    gun.xRot = Mth.lerp(raise, gun.xRot, -0.52f + pr * 0.4f);
                    ra.yRot = -0.08f * raise;
                    la.xRot = Mth.lerp(raise, la.xRot, -1.15f + pr);
                    la.yRot = 0.55f * raise;
                    tail.xRot += 0.1f;
                    if (t > e.spinUp()) {   // 연사 반동
                        ra.z += Mth.sin(t * 3.1f) * 0.45f;
                        body.xRot -= 0.04f + Mth.sin(t * 3.1f) * 0.01f;
                    }
                }
                case CartelBoss.GRENADE -> {
                    gren.visible = t < 15f;
                    if (t < 14f) {
                        float k = t / 14f;
                        la.xRot = -2.8f * k;
                        la.zRot = -0.3f * k;
                        body.yRot = -0.3f * k;
                    } else {
                        float k = Math.min(1f, (t - 14f) / 4f);
                        la.xRot = -2.8f + 2.2f * k;
                        la.zRot = -0.3f;
                        body.yRot = -0.3f + 0.5f * k;
                    }
                }
                case CartelBoss.ROCKET -> {
                    pod.xRot = -0.35f * Math.min(1f, t / 8f);
                    head.yRot *= 0.5f;
                    if ((t > 12 && t < 15) || (e.phase() >= 1 && t > 22 && t < 25)) body.xRot -= 0.08f;
                }
                case CartelBoss.CHARGE_WIND -> {
                    float k = Math.min(1f, t / 8f);
                    body.xRot = 0.35f * k;
                    body.y += 2f * k;
                    ll.xRot = -0.55f * k;
                    rl.xRot = 0.45f * k;
                    ra.xRot = Mth.lerp(k, ra.xRot, -0.25f);
                    la.xRot = 0.5f * k;
                    head.xRot -= 0.35f * k;
                    body.zRot = Mth.sin(age * 1.7f) * 0.02f * k;   // 씩씩거림
                }
                case CartelBoss.CHARGE -> {
                    float run = Mth.cos(age * 1.25f) * 1.15f;
                    body.xRot = 0.55f;
                    body.y += 2f;
                    ll.xRot = run;
                    rl.xRot = -run;
                    ra.xRot = -0.2f;
                    la.xRot = 0.7f;
                    head.xRot -= 0.5f;
                    tail.xRot = 0.9f + Mth.sin(age * 1.4f) * 0.15f;
                }
                case CartelBoss.STUN -> {
                    body.xRot = 0.25f + Mth.sin(age * 0.3f) * 0.05f;
                    head.zRot = Mth.sin(age * 0.25f) * 0.25f;
                    head.xRot = 0.3f;
                    ra.xRot = -0.15f;
                    la.xRot = 0.1f;
                    la.zRot = -0.25f;
                    hat.zRot = 0.18f;
                    hat.xRot = 0.15f;
                }
                case CartelBoss.AIRSTRIKE -> {
                    float k = Math.min(1f, t / 10f);
                    la.xRot = -3.0f * k;
                    la.zRot = -0.2f * k;
                    gren.visible = true;
                    head.xRot = Mth.lerp(k, head.xRot, -0.45f);
                }
                case CartelBoss.RELOAD -> {   // 미니건 탄띠 교체: 총을 내리고 왼손으로 급탄구 만짐
                    float k = Math.min(1f, t / 6f) * (t > 34 ? Math.max(0f, 1f - (t - 34) / 6f) : 1f);
                    ra.xRot = Mth.lerp(k, ra.xRot, -0.45f);
                    gun.xRot = Mth.lerp(k, gun.xRot, -0.15f);
                    la.xRot = Mth.lerp(k, la.xRot, -0.75f + Mth.sin(t * 0.9f) * 0.12f * k);
                    la.yRot = 0.7f * k;
                    la.zRot = Mth.lerp(k, la.zRot, 0.25f);
                    head.xRot = Mth.lerp(k, head.xRot, 0.45f);
                    head.yRot *= 1f - k;
                }
                case CartelBoss.ROAR -> {
                    float k = Math.min(1f, t / 8f) * (t > 30 ? Math.max(0f, 1f - (t - 30) / 6f) : 1f);
                    ra.zRot = 0.08f + 0.9f * k;
                    ra.xRot = Mth.lerp(k, ra.xRot, -0.4f);
                    la.zRot = -0.08f - 1.0f * k;
                    head.xRot = Mth.lerp(k, head.xRot, -0.55f);
                    body.xRot -= 0.15f * k;
                    body.zRot = Mth.sin(age * 2.2f) * 0.02f * k;
                }
                default -> {
                }
            }
        }
    }
}
