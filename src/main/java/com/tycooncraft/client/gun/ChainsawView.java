package com.tycooncraft.client.gun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tycooncraft.client.ChainsawClient;
import com.tycooncraft.gear.ChainsawItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.tycooncraft.client.InjuryPose.kf;

/**
 * v0.43.48 전기톱 1인칭: 톱을 직접 그리고, 오른손은 뒤 손잡이·왼손은 앞 감싸는 손잡이를 실제로 쥐도록 두 팔을 IK 로 뻗어 그림.
 * 동작: 꺼내면 왼손으로 시동줄을 두 번 당김(톱이 따라 들썩) → 공회전 떨림(13Hz) → 우클릭: 밀어 넣으며 날을 수평으로, 떨림이 세지고
 * 무언가에 닿으면 덜컥거림 → 좌클릭: 오른쪽 위로 들었다가 왼쪽 아래로 사선 베기 → 달리면 날을 아래로 내려 듦.
 */
@EventBusSubscriber(modid = com.tycooncraft.TycoonCraft.MODID, value = Dist.CLIENT)
public final class ChainsawView {
    public static int frames;
    public static float lastRev, lastStart = -1, lastSwing;
    /** 모델 좌표(16 = 1블록): 뒤 손잡이·앞 손잡이·시동줄 손잡이 */
    static final Vector3f REAR = new Vector3f(8f, 4.7f, 13.6f), TOP = new Vector3f(6.2f, 13.9f, 2.8f), CORD = new Vector3f(3.5f, 8.1f, 7.2f);

    /** 엔진 떨림: 13Hz 기본 + 29Hz 겹침 + 약간 불규칙 */
    static float buzz(float t, float seed) {
        return Mth.sin(t * Mth.TWO_PI * 13f + seed) * 0.6f + Mth.sin(t * Mth.TWO_PI * 29f + seed * 2.3f) * 0.3f + Mth.sin(t * Mth.TWO_PI * 5.3f + seed) * 0.1f;
    }

    /** 시동줄 당김 곡선 (0~1): 빠르게 당기고 천천히 되돌아옴. 시동음의 두 번 당김(0~0.28초, 0.45~0.75초)에 맞춤 */
    public static float pull(float st) {
        float a = pull1(st / 0.28f), b = pull1((st - 0.45f) / 0.3f);
        return Math.max(a, b);
    }

    static float pull1(float u) {
        if (u <= 0 || u >= 1) return 0;
        return u < 0.35f ? kf(u, 0f, 0f, 0.35f, 1f) : kf(u, 0.35f, 1f, 1f, 0f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHand(RenderHandEvent e) {
        if (e.isCanceled()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.getMainArm() != HumanoidArm.RIGHT) return;
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof ChainsawItem)) return;
        if (e.getHand() == InteractionHand.OFF_HAND) {
            if (p.getOffhandItem().isEmpty()) e.setCanceled(true);   // 왼팔은 여기서 같이 그림
            return;
        }
        e.setCanceled(true);
        draw(e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), p, stack, e.getPartialTick(), e.getEquipProgress(), e.getSwingProgress());
    }

    static void draw(PoseStack ps, MultiBufferSource buf, int light, LocalPlayer p, ItemStack stack, float pt, float equip, float swing) {
        Minecraft mc = Minecraft.getInstance();
        float now = (mc.level.getGameTime() + pt) / 20f;
        float st = ChainsawClient.sinceStart(p.getId(), pt);   // 꺼낸 뒤 초
        float rev = ChainsawClient.revOf(p, pt);
        boolean contact = rev > 0.3f && mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS
                && mc.hitResult.getLocation().distanceTo(p.getEyePosition()) < 2.4;
        float sprint = p.isSprinting() && rev < 0.1f ? 1 : 0;
        float startK = st < 1.25f ? kf(st, 0f, 1f, 0.95f, 1f, 1.25f, 0f) : 0;   // 시동 거는 자세 무게
        float pl = st < 1f ? pull(st) : 0;
        lastRev = rev;
        lastSwing = swing;
        lastStart = st;

        // ── 톱 자세 (시야 공간) ──
        float amp = 0.0025f + 0.009f * rev + (contact ? 0.012f : 0) + (startK > 0 && st > 0.8f ? 0.006f : 0);
        float bx = buzz(now, 0f) * amp, by = buzz(now, 1.7f) * amp, br = buzz(now, 3.1f) * amp * 6;
        float sw = swing;
        float lift = kf(sw, 0f, 0f, 0.22f, 1f, 0.32f, 0.6f, 1f, 0f);       // 휘두르기: 오른쪽 위로 들고
        float slash = kf(sw, 0.2f, 0f, 0.45f, 1f, 0.62f, 1f, 1f, 0f);      // 왼쪽 아래로 사선
        Matrix4f rootInv = new Matrix4f(ps.last().pose()).invert();   // 팔은 바깥 자세(ps) 기준 좌표로 받음
        ps.pushPose();
        float raise = kf(st, 0f, 0f, 0.15f, 1f);   // 꺼낼 때 (바닐라 꺼내기 대신) 0.15초에 들어 올림
        Vector3f pos = new Vector3f(0.44f, -0.42f, -0.95f);
        pos.y -= 0.45f * (1 - raise);
        pos.add(-0.08f * rev, 0.05f * rev, -0.15f * rev);                  // 밀어 넣음
        pos.add(0.04f * startK, -0.1f * startK + 0.025f * pl, 0.05f * startK);
        pos.add(0.06f * lift - 0.28f * slash, 0.12f * lift - 0.2f * slash, -0.18f * slash);
        pos.add(0.02f * sprint, -0.08f * sprint, 0.05f * sprint);
        pos.add(bx, by, 0);
        if (contact) pos.add(0, -0.015f, 0.01f);                           // 걸려서 살짝 밀려남
        ps.translate(pos.x, pos.y, pos.z);
        ps.mulPose(Axis.YP.rotation(0.5f - 0.08f * rev + 0.45f * slash));  // 날을 화면 가운데 쪽으로
        ps.mulPose(Axis.XP.rotation(0.3f + 0.05f * rev + 0.55f * lift - 1.0f * slash - 0.4f * sprint - 0.1f * startK + br * 0.3f));
        ps.mulPose(Axis.ZP.rotation(-0.45f + 0.85f * startK + 0.65f * slash + 0.2f * sprint + br + 0.05f * pl));   // 시동 걸 땐 왼쪽 옆면(시동 하우징)이 보이게 눕힘
        float sc = 0.78f;
        ps.scale(sc, sc, sc);
        ps.translate(-0.5f, -0.5f, -0.5f);
        Matrix4f m = new Matrix4f(rootInv).mul(ps.last().pose());
        var ir = mc.getItemRenderer();
        var model = ir.getModel(stack, mc.level, p, p.getId());
        ps.translate(0.5f, 0.5f, 0.5f);
        ir.render(stack, ItemDisplayContext.NONE, false, ps, buf, light, OverlayTexture.NO_OVERLAY, model);
        ps.popPose();

        // ── 두 팔 ──
        Vector3f rear = m.transformPosition(new Vector3f(REAR).div(16f));
        Vector3f top = m.transformPosition(new Vector3f(TOP).div(16f));
        Vector3f left = top;
        if (startK > 0) {   // 시동: 왼손이 시동줄 손잡이를 쥐고 당김 (바깥·위·뒤로)
            Vector3f cord = m.transformPosition(new Vector3f(CORD).div(16f));
            cord.add(-0.3f * pl, 0.16f * pl, 0.14f * pl);
            float toTop = kf(st, 0.85f, 0f, 1.15f, 1f);
            left = new Vector3f(cord).lerp(top, toTop);
        }
        GunViewModel.drawArm(ps, buf, light, p, true, rear, new Vector3f(0.5f, -0.95f, 0.2f));
        GunViewModel.drawArm(ps, buf, light, p, false, left, new Vector3f(-0.42f, -1.0f, 0.15f));
        frames++;
    }

    private ChainsawView() {}
}
