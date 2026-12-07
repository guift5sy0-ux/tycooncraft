package com.tycooncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.gear.MedicalItem;
import com.tycooncraft.registry.ModEffects;
import com.tycooncraft.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import static com.tycooncraft.client.InjuryPose.kf;

/**
 * v0.43.48 의료품 손동작 (준비 → 동작 → 마무리 키프레임).
 * 붕대: 반대팔을 가슴 앞에 가로로 들고, 붕대를 쥔 손이 팔뚝을 세 바퀴 감은 뒤 끝을 바깥으로 당겨 끊음 (1인칭에서 반대팔도 보임)
 * 구급상자: 들어 올려 → 뚜껑 열고(이쪽으로 기울임) → 고개를 숙여 거즈를 꺼내 상처를 세 번 눌러 처치 → 닫고 내림
 * 진통제: 얼굴 앞으로 → 뚜껑을 비틀어 열고 → 고개를 젖혀 털어 넣고 → 삼키고(꿀꺽) 내림
 * 부목: 쪼그려 앉아 다친 다리를 내려다보며 → 부목을 정강이에 대고 → 띠 두 개를 감아 조임 → 일어섬
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MedicalClient {
    public static final EnumProxy<HumanoidModel.ArmPose> BANDAGE_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) (m, e, arm) -> bandage(m, e, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> MEDKIT_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) (m, e, arm) -> medkit(m, e, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> PILLS_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, false,
            (IArmPoseTransformer) (m, e, arm) -> pills(m, e, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> SPLINT_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) (m, e, arm) -> splint(m, e, arm));
    public static int fpFrames, tpFrames, offArmFrames;

    static float useT(LivingEntity e) {
        return e.getTicksUsingItem() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    /** 감기 단계 각도: 0.15~0.85 동안 세 바퀴 */
    static float wrapPhase(float p) {
        return Mth.clamp((p - 0.15f) / 0.7f, 0, 1) * Mth.TWO_PI * 3;
    }

    // ── 3인칭 ──
    static void bandage(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        float p = useT(e) / MedicalItem.Kind.BANDAGE.ticks;
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        ModelPart g = right ? m.rightArm : m.leftArm, s = right ? m.leftArm : m.rightArm;
        float up = kf(p, 0f, 0f, 0.14f, 1f, 0.88f, 1f, 1f, 0f);
        // 다친 팔: 팔꿈치를 굽혀 팔뚝을 가슴 앞에 가로로
        s.xRot = Mth.lerp(up, s.xRot, -0.95f);
        s.yRot = Mth.lerp(up, s.yRot, 0.8f * side);
        s.zRot = Mth.lerp(up, s.zRot, 0.15f * side);
        float ph = wrapPhase(p);
        float wrap = kf(p, 0.1f, 0f, 0.18f, 1f, 0.84f, 1f, 0.88f, 0f);
        float tear = kf(p, 0.84f, 0f, 0.9f, 1f, 1f, 0f);
        // 붕대 쥔 손: 팔뚝 둘레를 위→앞→아래→뒤로 돎, 끝에 바깥으로 홱 당김
        g.xRot = Mth.lerp(up, g.xRot, -0.95f + 0.28f * Mth.sin(ph) * wrap - 0.2f * tear);
        g.yRot = Mth.lerp(up, g.yRot, -0.2f * side + 0.32f * Mth.cos(ph) * wrap - 0.75f * side * tear);
        g.zRot = 0;
        m.head.xRot = Mth.lerp(up, m.head.xRot, 0.45f);   // 감는 곳을 내려다봄
        tpFrames++;
    }

    static void medkit(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        float t = useT(e), p = t / MedicalItem.Kind.MEDKIT.ticks;
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        ModelPart g = right ? m.rightArm : m.leftArm, s = right ? m.leftArm : m.rightArm;
        float lift = kf(p, 0f, 0f, 0.12f, 1f, 0.9f, 1f, 1f, 0f);
        float open = kf(p, 0.12f, 0f, 0.2f, 1f, 0.82f, 1f, 0.88f, 0f);
        // 반대손이 상자를 받쳐 듦
        s.xRot = Mth.lerp(lift, s.xRot, -0.8f + 0.12f * open);
        s.yRot = Mth.lerp(lift, s.yRot, 0.38f * side);
        s.zRot = 0;
        float press = 0;
        if (p > 0.24f && p < 0.8f) press = Math.abs(Mth.sin((p - 0.24f) / 0.56f * Mth.PI * 3));   // 세 번 꺼내 누름
        float treat = kf(p, 0.2f, 0f, 0.26f, 1f, 0.78f, 1f, 0.84f, 0f);
        // 쥔 손: 상자에서 거즈를 집어 → 가슴(상처)으로 → 꾹
        g.xRot = Mth.lerp(lift, g.xRot, Mth.lerp(treat, -0.8f, -0.6f - 0.4f * press));
        g.yRot = Mth.lerp(lift, g.yRot, Mth.lerp(treat, -0.38f * side, 0.05f * side - 0.2f * side * (1 - press)));
        g.zRot = 0;
        m.head.xRot = Mth.lerp(lift, m.head.xRot, 0.35f + 0.25f * treat);
        tpFrames++;
    }

    static void pills(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        float t = useT(e), p = t / MedicalItem.Kind.PAINKILLER.ticks;
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        ModelPart g = right ? m.rightArm : m.leftArm;
        float up = kf(p, 0f, 0f, 0.22f, 1f, 0.78f, 1f, 1f, 0f);
        float tip = kf(p, 0.3f, 0f, 0.42f, 1f, 0.62f, 1f, 0.72f, 0f);    // 고개 젖혀 털어 넣기
        float twist = p > 0.18f && p < 0.32f ? 0.15f * Mth.sin(t * 2.6f) : 0;
        g.xRot = Mth.lerp(up, g.xRot, -1.8f - 0.55f * tip);
        g.yRot = Mth.lerp(up, g.yRot, -0.48f * side);
        g.zRot = twist * side;
        m.head.xRot = Mth.lerp(up, m.head.xRot, -0.15f - 0.5f * tip);
        tpFrames++;
    }

    static void splint(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        float t = useT(e), p = t / MedicalItem.Kind.SPLINT.ticks;
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        ModelPart g = right ? m.rightArm : m.leftArm, s = right ? m.leftArm : m.rightArm;
        float down = kf(p, 0f, 0f, 0.15f, 1f, 0.9f, 1f, 1f, 0f);
        // 두 손이 앞으로 뻗은 다친 다리(정강이)로: 부목을 대고 띠를 두 번 감아 조임
        float strap = 0;
        if (p > 0.3f && p < 0.85f) strap = Mth.sin((p - 0.3f) / 0.55f * Mth.PI * 4);
        g.xRot = Mth.lerp(down, g.xRot, -0.15f + 0.15f * strap);
        g.yRot = Mth.lerp(down, g.yRot, 0.12f * side + 0.15f * strap * side);
        g.zRot = 0;
        s.xRot = Mth.lerp(down, s.xRot, -0.1f - 0.1f * strap);
        s.yRot = Mth.lerp(down, s.yRot, 0.35f * side);
        s.zRot = 0;
        tpFrames++;
    }

    // ── 1인칭 ──
    static boolean fp(PoseStack ps, LocalPlayer pl, HumanoidArm arm, ItemStack stack, float pt, float equip, MedicalItem.Kind kind) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        ps.translate(side * 0.56f, -0.52f + equip * -0.6f, -0.72f);   // 바닐라 손 위치
        float t = pl.getTicksUsingItem() + pt;
        float p = t / kind.ticks;
        fpFrames++;
        switch (kind) {
            case BANDAGE -> {
                float up = kf(p, 0f, 0f, 0.14f, 1f, 0.88f, 1f, 1f, 0f);
                float wrap = kf(p, 0.1f, 0f, 0.18f, 1f, 0.84f, 1f, 0.88f, 0f);
                float tear = kf(p, 0.84f, 0f, 0.9f, 1f, 1f, 0f);
                float ph = wrapPhase(p);
                // 팔뚝(화면 아래 가운데를 가로지름) 둘레를 돎: 위로 넘어갈 땐 멀리, 아래로 돌 땐 가까이
                ps.translate(-side * 0.42f * up + side * 0.35f * tear, 0.12f * up - 0.08f * tear, -0.1f * up);
                ps.translate(side * 0.05f * Mth.cos(ph) * wrap, 0.09f * Mth.sin(ph) * wrap, -0.08f * Mth.cos(ph) * wrap);
                ps.mulPose(Axis.YP.rotation(side * 0.9f * up));
                ps.mulPose(Axis.XP.rotation(-ph * 0.5f));   // 감으며 굴러감
                ps.mulPose(Axis.ZP.rotation(side * 0.5f * tear));
            }
            case MEDKIT -> {
                float lift = kf(p, 0f, 0f, 0.12f, 1f, 0.9f, 1f, 1f, 0f);
                float open = kf(p, 0.12f, 0f, 0.2f, 1f, 0.82f, 1f, 0.88f, 0f);
                float press = p > 0.24f && p < 0.8f ? Math.abs(Mth.sin((p - 0.24f) / 0.56f * Mth.PI * 3)) : 0;
                ps.translate(-side * 0.5f * lift, 0.1f * lift - 0.12f * press, -0.1f * lift + 0.06f * press);
                ps.mulPose(Axis.XP.rotation(-0.7f * open));   // 열린 안쪽이 보이게 이쪽으로 기울임
                ps.mulPose(Axis.ZP.rotation(side * 0.06f * press));
            }
            case PAINKILLER -> {
                float up = kf(p, 0f, 0f, 0.22f, 1f, 0.78f, 1f, 1f, 0f);
                float tip = kf(p, 0.3f, 0f, 0.42f, 1f, 0.62f, 1f, 0.72f, 0f);
                ps.translate(-side * 0.52f * up, 0.3f * up + 0.06f * tip, -0.18f * up);
                ps.mulPose(Axis.XP.rotation(0.4f * up + 0.8f * tip));   // 입구를 입으로
                ps.scale(1 - 0.35f * up, 1 - 0.35f * up, 1 - 0.35f * up);
                if (p > 0.18f && p < 0.32f) ps.mulPose(Axis.YP.rotation(0.6f * Mth.sin(t * 2.6f)));   // 뚜껑 비틀기
            }
            case SPLINT -> {
                float down = kf(p, 0f, 0f, 0.15f, 1f, 0.9f, 1f, 1f, 0f);
                float strap = p > 0.3f && p < 0.85f ? Mth.sin((p - 0.3f) / 0.55f * Mth.PI * 4) : 0;
                // 시선이 다리로 내려가니 부목은 화면 아래 가운데에 세로로 (정강이를 따라)
                ps.translate(-side * 0.48f * down, -0.05f * down + 0.04f * strap, -0.15f * down);
                ps.mulPose(Axis.XP.rotation(-0.9f * down));
                ps.mulPose(Axis.ZP.rotation(side * 0.12f * strap));
            }
        }
        return true;
    }

    /** 1인칭 시선: 처치할 곳을 내려다보거나(구급상자·부목·붕대) 고개를 젖힘(진통제) */
    public static float camPitch(LocalPlayer pl, float pt) {
        if (!pl.isUsingItem() || !(pl.getUseItem().getItem() instanceof MedicalItem mi)) return 0;
        float p = (pl.getTicksUsingItem() + pt) / mi.kind.ticks;
        return switch (mi.kind) {
            case BANDAGE -> 14f * kf(p, 0f, 0f, 0.14f, 1f, 0.88f, 1f, 1f, 0f);
            case MEDKIT -> 12f * kf(p, 0f, 0f, 0.12f, 0.5f, 0.26f, 1f, 0.8f, 1f, 0.9f, 0f) + 3f * (p > 0.24f && p < 0.8f ? Math.abs(Mth.sin((p - 0.24f) / 0.56f * Mth.PI * 3)) : 0);
            case PAINKILLER -> -22f * kf(p, 0.3f, 0f, 0.42f, 1f, 0.62f, 1f, 0.72f, 0f) + 2.5f * kf(p, 0.7f, 0f, 0.75f, 1f, 0.82f, 0f);   // 젖혔다가 꿀꺽
            case SPLINT -> 42f * kf(p, 0f, 0f, 0.15f, 1f, 0.9f, 1f, 1f, 0f);
        };
    }

    /** 붕대 감을 때 1인칭에 다친 팔(반대팔)을 그림 */
    public static boolean renderOffArm(PoseStack ps, net.minecraft.client.renderer.MultiBufferSource buf, int light, float pt) {
        var mc = Minecraft.getInstance();
        LocalPlayer pl = mc.player;
        if (pl == null || !pl.isUsingItem() || !(pl.getUseItem().getItem() instanceof MedicalItem mi) || pl.getUsedItemHand() != InteractionHand.MAIN_HAND) return false;
        if (mi.kind != MedicalItem.Kind.BANDAGE && mi.kind != MedicalItem.Kind.MEDKIT) return false;
        if (!pl.getOffhandItem().isEmpty()) return false;
        float p = (pl.getTicksUsingItem() + pt) / mi.kind.ticks;
        float up = mi.kind == MedicalItem.Kind.BANDAGE ? kf(p, 0f, 0f, 0.14f, 1f, 0.88f, 1f, 1f, 0f) : kf(p, 0f, 0f, 0.12f, 1f, 0.9f, 1f, 1f, 0f);
        if (up <= 0.01f) return false;
        HumanoidArm off = pl.getMainArm().getOpposite();
        float f = off == HumanoidArm.RIGHT ? 1 : -1;
        ps.pushPose();
        // 바닐라 빈손 자세에서 출발해, 팔뚝이 화면 아래를 가로지르도록 안쪽으로 눕힘
        ps.translate(f * 0.64f, -0.6f - 0.55f * (1 - up) + 0.16f * up, -0.72f);
        ps.mulPose(Axis.YP.rotationDegrees(f * 45f));
        if (mi.kind == MedicalItem.Kind.BANDAGE) {
            ps.translate(-f * 0.26f * up, 0.08f * up, 0);
            ps.mulPose(Axis.ZP.rotationDegrees(-f * 55f * up));   // 가로로
            ps.mulPose(Axis.YP.rotationDegrees(f * 18f * up));
        } else {   // 구급상자 밑을 받침
            ps.translate(-f * 0.2f * up, 0.02f * up, -0.05f);
            ps.mulPose(Axis.ZP.rotationDegrees(-f * 30f * up));
        }
        ps.translate(f * -1.0f, 3.6f, 3.5f);
        ps.mulPose(Axis.ZP.rotationDegrees(f * 120f));
        ps.mulPose(Axis.XP.rotationDegrees(200f));
        ps.mulPose(Axis.YP.rotationDegrees(f * -135f));
        ps.translate(f * 5.6f, 0, 0);
        var r = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer((AbstractClientPlayer) pl);
        if (off == HumanoidArm.RIGHT) r.renderRightHand(ps, buf, light, pl);
        else r.renderLeftHand(ps, buf, light, pl);
        ps.popPose();
        offArmFrames++;
        return true;
    }

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        for (var h : new net.neoforged.neoforge.registries.DeferredItem<?>[]{ModItems.BANDAGE, ModItems.MEDKIT, ModItems.PAINKILLER, ModItems.SPLINT}) {
            MedicalItem item = (MedicalItem) h.get();
            event.registerItem(new IClientItemExtensions() {
                @Override
                public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
                    if (!e.isUsingItem() || e.getUsedItemHand() != hand) return HumanoidModel.ArmPose.ITEM;
                    return switch (item.kind) {
                        case BANDAGE -> BANDAGE_PROXY.getValue();
                        case MEDKIT -> MEDKIT_PROXY.getValue();
                        case PAINKILLER -> PILLS_PROXY.getValue();
                        case SPLINT -> SPLINT_PROXY.getValue();
                    };
                }

                @Override
                public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer pl, HumanoidArm arm, ItemStack stack, float pt, float equip, float swing) {
                    if (pl.isUsingItem() && pl.getUseItem() == stack) return fp(ps, pl, arm, stack, pt, equip, item.kind);
                    return false;
                }
            }, item);
        }
    }

    /** 출혈 중엔 화면 가장자리가 붉게 맥박침 */
    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.HOTBAR, TycoonCraft.id("bleeding_vignette"), (g, delta) -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            var b = mc.player.getEffect(ModEffects.BLEEDING);
            if (b == null) return;
            float pulse = 0.5f + 0.5f * Mth.sin((mc.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * (0.15f + 0.08f * b.getAmplifier()));
            int a = (int) ((0.18f + 0.1f * b.getAmplifier()) * (0.6f + 0.4f * pulse) * 255);
            int col = (a << 24) | 0x8A0000, clear = 0x008A0000;
            int w = g.guiWidth(), h = g.guiHeight(), d = Math.max(30, h / 6);
            g.fillGradient(0, 0, w, d, col, clear);
            g.fillGradient(0, h - d, w, h, clear, col);
            for (int i = 0; i < d; i += 2) {
                int ai = (int) (a * (1 - i / (float) d));
                int c = (ai << 24) | 0x8A0000;
                g.fill(i, 0, i + 2, h, c);
                g.fill(w - i - 2, 0, w - i, h, c);
            }
        });
    }

    private MedicalClient() {}
}
