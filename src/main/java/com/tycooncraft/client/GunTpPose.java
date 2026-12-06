package com.tycooncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tycooncraft.client.gun.GunKind;
import com.tycooncraft.client.gun.GunRig;
import com.tycooncraft.gun.GunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * v0.43.2 2·3인칭 총 들기 (다시 만듦).
 * 예전엔 총이 오른손 끝에 붙어 팔 방향으로 뻗어 있어서 소총도 팔을 쭉 편 채 들었고 왼손은 허공을 짚었다.
 * 이제는 총의 자리·방향을 먼저 정하고 (조준: 시선 방향으로 뺨·어깨에 견착 / 평소: 몸 앞에 비스듬히 내림),
 * 두 팔을 어깨에서 각각 손잡이와 앞 손잡이로 뻗는다(길이도 맞춤). 총은 그 자리에 직접 그린다.
 * 위·아래·옆 어디를 봐도 총과 손이 붙어 있다.
 *
 * 좌표: 사람 모델 공간(픽셀). -z 앞, -y 위, -x 오른쪽 (오른팔 어깨가 x=-5).
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.tycooncraft.TycoonCraft.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class GunTpPose {
    /** v0.43.3: 그린 뒤엔 늘린 팔 길이를 되돌림 (같은 모델로 1인칭 팔·다른 엔티티를 그리므로) */
    @net.neoforged.bus.api.SubscribeEvent
    public static void afterRender(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> e) {
        if (e.getRenderer().getModel() instanceof HumanoidModel<?> m) resetScale(m);
    }

    /** 총 종류별 설정. 위치는 목(머리 회전축) 기준 픽셀, 각도는 라디안 */
    record Cfg(float ts, Vector3f aim, Vector3f low, float lowPitch, float lowYaw, float aimFollow, String grip, String support) {}

    static Cfg cfg(GunKind k) {
        return switch (k) {
            case PISTOL -> new Cfg(0.6f, new Vector3f(-0.6f, -2.0f, -10f), new Vector3f(-2.5f, 6.5f, -6.5f), 0.75f, 0.3f, 1f, "grip", null);
            case JUDGE -> new Cfg(0.6f, new Vector3f(-0.6f, -2.0f, -10f), new Vector3f(-2.5f, 6.5f, -6.5f), 0.75f, 0.3f, 1f, "grip_frame", null);
            case SMG -> new Cfg(0.55f, new Vector3f(-2.8f, 0.2f, -6.5f), new Vector3f(-3.4f, 5.5f, -5f), 0.5f, 0.4f, 1f, "grip", "handguard");
            case RIFLE -> new Cfg(0.55f, new Vector3f(-3.0f, 0.6f, -6f), new Vector3f(-3.4f, 5.2f, -5f), 0.5f, 0.4f, 1f, "grip", "vertical_grip");
            case SHOTGUN -> new Cfg(0.52f, new Vector3f(-3.0f, -0.6f, -6.5f), new Vector3f(-3.4f, 4.4f, -5.5f), 0.5f, 0.4f, 1f, "wrist", "forend");
            case SNIPER -> new Cfg(0.5f, new Vector3f(-3.0f, 0.4f, -6f), new Vector3f(-3.4f, 5.4f, -5f), 0.5f, 0.4f, 1f, "grip", "forend");
            case VSS -> new Cfg(0.52f, new Vector3f(-3.0f, 0.2f, -6f), new Vector3f(-3.4f, 5.0f, -5f), 0.5f, 0.4f, 1f, "grip_post", "forend");
            case DMR -> new Cfg(0.5f, new Vector3f(-3.0f, 0.6f, -6f), new Vector3f(-3.4f, 5.4f, -5f), 0.5f, 0.4f, 1f, "grip", "handguard");
            case RT20 -> new Cfg(0.48f, new Vector3f(-3.0f, 0.8f, -5.5f), new Vector3f(-3.6f, 6.5f, -4.5f), 0.4f, 0.35f, 1f, "grip", null);
            case LMG -> new Cfg(0.52f, new Vector3f(-3.0f, 1.2f, -5.5f), new Vector3f(-3.8f, 6.8f, -4.5f), 0.35f, 0.35f, 1f, "grip", "handguard");
            case MINIGUN -> new Cfg(0.55f, new Vector3f(-4.0f, 8.5f, -4.5f), new Vector3f(-4.0f, 9.5f, -4f), 0.25f, 0.25f, 0.75f, "grip", "front_grip");
            case FLAMETHROWER -> new Cfg(0.52f, new Vector3f(-3.0f, 1.0f, -6f), new Vector3f(-3.4f, 5.4f, -5f), 0.45f, 0.4f, 1f, "grip", "front_grip");
            case RPG -> new Cfg(0.5f, new Vector3f(-4.6f, -2.4f, -4.5f), new Vector3f(-4.6f, -0.4f, -4f), 0.2f, 0.15f, 1f, "grip", "front_grip");
            case DUAL -> null;
        };
    }

    /** v0.43.39 3인칭 총 길이 (블록=m, 사람 키 1.8 기준 실제 비율. 권총은 보이게 조금 크게) */
    static float targetLength(GunKind k) {
        return switch (k) {
            case PISTOL, DUAL -> 0.27f;
            case JUDGE -> 0.33f;
            case SMG -> 0.66f;
            case RIFLE -> 0.9f;
            case SHOTGUN -> 1.0f;
            case SNIPER -> 1.18f;
            case VSS -> 0.9f;
            case DMR -> 1.05f;
            case RT20 -> 1.38f;
            case LMG -> 1.06f;
            case MINIGUN -> 0.85f;
            case FLAMETHROWER -> 0.95f;
            case RPG -> 1.0f;
        };
    }

    /** 반동 세기 (총구 들림 rad, 뒤로 밀림 px) */
    static float[] recoil(GunKind k) {
        return switch (k) {
            case PISTOL, DUAL -> new float[]{0.42f, 1.2f};
            case JUDGE -> new float[]{0.55f, 1.6f};
            case SMG -> new float[]{0.1f, 0.9f};
            case RIFLE, VSS -> new float[]{0.14f, 1.4f};
            case DMR -> new float[]{0.22f, 2.0f};
            case SHOTGUN -> new float[]{0.32f, 2.6f};
            case SNIPER -> new float[]{0.28f, 2.4f};
            case RT20 -> new float[]{0.34f, 3.4f};
            case LMG -> new float[]{0.09f, 1.0f};
            case MINIGUN -> new float[]{0.03f, 0.5f};
            case FLAMETHROWER -> new float[]{0.0f, 0.2f};
            case RPG -> new float[]{0.2f, 2.5f};
        };
    }

    /** 지난 프레임에 그린 3인칭 총의 총구·배출구 (월드 좌표) — BulletFx 가 섬광·연기·탄피를 여기서 냄 */
    public record Muzzle(net.minecraft.world.phys.Vec3 muzzle, @Nullable net.minecraft.world.phys.Vec3 port, net.minecraft.world.phys.Vec3 fwd, net.minecraft.world.phys.Vec3 right, long frame) {}
    private static final Map<Integer, Muzzle> MUZZLES = new java.util.HashMap<>();
    public static int muzzlesRecorded;

    @Nullable
    public static Muzzle muzzle(int entity) {
        Muzzle m = MUZZLES.get(entity);
        long now = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
        return m != null && now - m.frame() <= 3 ? m : null;
    }

    /** 계산 결과 (모델마다 마지막 한 번: setupAnim 직후 같은 엔티티를 그림) */
    static final class Pose {
        int entity;
        final Vector3f grip = new Vector3f();
        final Quaternionf rot = new Quaternionf();
        float ts;
        Vector3f gripItem, supItem;
        GunKind kind;
        @Nullable Vector3f muzzleItem, portItem;
    }

    private static final Map<HumanoidModel<?>, Pose> LAST = new IdentityHashMap<>();
    public static int posed, drawn;

    /** 이 엔티티가 새 방식으로 들고 있는 총 (쌍권총·탈것 조종 중은 예전 방식) */
    @Nullable
    static GunKind kindFor(LivingEntity e, ItemStack s) {
        if (!(s.getItem() instanceof GunItem) || s != e.getMainHandItem()) return null;
        GunKind k = GunKind.of(s);
        if (k == null || cfg(k) == null) return null;
        if (e.isVisuallySwimming() || e.isFallFlying()) return null;
        if (e.getVehicle() != null && e.getVehicle().getControllingPassenger() == e) return null;   // 직접 조종 중 (탈것 자세가 따로)
        return k;
    }

    // ── HumanoidModel.setupAnim 끝: 팔을 손잡이로 ──
    public static void apply(HumanoidModel<?> m, LivingEntity e) {
        resetScale(m);
        ItemStack stack = e.getMainHandItem();
        GunKind k = kindFor(e, stack);
        if (k == null) {
            LAST.remove(m);
            return;
        }
        Cfg c = cfg(k);
        GunRig.Def def = GunRig.def(k.rig);
        int tier = GunItem.silencerTier(stack);
        String variant = tier == 2 ? "_silenced2" : tier == 1 ? "_silenced" : "";
        var els = def.variantElements.getOrDefault(variant, def.variantElements.get(""));
        if (els == null || !els.containsKey(c.grip())) {
            LAST.remove(m);
            return;
        }
        boolean right = e.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1f : -1f;
        float pitch = m.head.xRot, yaw = m.head.yRot;
        float a = GunAnim.aim(e);
        boolean sprint = e.isSprinting() && a < 0.5f;
        float kick = GunAnim.kick(e);
        float u = GunAnim.reloadProgress(e);
        float[] rc0 = recoil(k);

        // 총 방향: 조준 = 시선 / 평소 = 시선보다 아래·안쪽 (위아래는 절반만 따라감)
        float lp = c.lowPitch() + (sprint ? 0.45f : 0f), ly = c.lowYaw() + (sprint ? 0.35f : 0f);
        Quaternionf qAim = new Quaternionf().rotationYXZ(yaw, pitch * c.aimFollow() + (1 - c.aimFollow()) * 0.15f, 0);
        Quaternionf qLow = new Quaternionf().rotationYXZ(yaw - ly * side, pitch * 0.5f + lp, 0.18f * side);
        Quaternionf q = new Quaternionf(qLow).slerp(qAim, a);
        // 자리: 조준 = 시선과 함께 목을 축으로 돎 / 평소 = 좌우만 따라가고 위아래는 조금
        Vector3f neck = new Vector3f(m.head.x, m.head.y, m.head.z);
        Vector3f pAim = new Quaternionf().rotationYXZ(yaw, pitch * c.aimFollow(), 0).transform(new Vector3f(c.aim()).mul(side, 1, 1)).add(neck);
        Vector3f pLow = new Quaternionf().rotationYXZ(yaw, pitch * 0.3f, 0).transform(new Vector3f(c.low()).mul(side, 1, 1)).add(neck);
        Vector3f grip = new Vector3f(pLow).lerp(pAim, a);
        // 재장전: 가슴 앞으로 끌어와 기울임
        float rc = 0f;
        if (u >= 0) {
            rc = smooth(seg(u, 0f, 0.1f)) * (1 - smooth(seg(u, 0.86f, 1f)));
            Quaternionf qr = new Quaternionf().rotationYXZ(yaw - 0.5f * side, pitch * 0.3f + 0.35f, 0.45f * side);
            q.slerp(qr, rc);
            Vector3f pr = new Quaternionf().rotationYXZ(yaw, pitch * 0.3f, 0).transform(new Vector3f(-1.8f * side, 4.5f, -6.5f)).add(neck);
            grip.lerp(pr, rc);
        }
        // 반동: 순간 뒤로 밀리며 총구가 튀었다가 천천히 돌아옴 (총마다 세기 다름)
        if (kick > 0) {
            float kk = kick * kick * (3 - 2 * kick);
            q.mul(new Quaternionf().rotationX(-rc0[0] * kk));
            grip.add(q.transform(new Vector3f(0, -0.2f * rc0[1] * kk, rc0[1] * kk)));
        }

        Pose p = LAST.computeIfAbsent(m, x -> new Pose());
        p.entity = e.getId();
        p.grip.set(grip);
        p.rot.set(q);
        Vector3f mzl = def.muzzle.getOrDefault(variant, def.muzzle.get(""));
        Float rear = def.rearZ.getOrDefault(variant, def.rearZ.get(""));
        float modelLen = mzl != null && rear != null ? rear - mzl.z : 0f;
        p.ts = modelLen > 0.1f ? Mth.clamp(targetLength(k) / (modelLen * 0.9375f), 0.2f, 1.2f) : c.ts();
        p.kind = k;
        p.muzzleItem = mzl;
        GunRig.Box port = k.port != null ? def.elements.get(k.port) : null;
        p.portItem = port != null ? port.at(k.portX, k.portY, k.portZ) : null;
        GunRig.Box gb = els.get(c.grip());
        p.gripItem = new Vector3f((gb.min().x + gb.max().x) / 2, gb.min().y + (gb.max().y - gb.min().y) * 0.7f, (gb.min().z + gb.max().z) / 2);
        GunRig.Box sb = c.support() != null ? els.get(c.support()) : null;
        if (sb != null) p.supItem = new Vector3f((sb.min().x + sb.max().x) / 2, sb.min().y, (sb.min().z + sb.max().z) / 2);
        else if (k.pistolGrip()) p.supItem = new Vector3f(p.gripItem).add(0, -0.03f, 0.02f);
        else p.supItem = new Vector3f(p.gripItem).add(0, 0.12f, -0.35f);   // 앞 손잡이가 없으면 총열 아래쯤

        // 손 위치 (픽셀): 총 좌표 → 사람 모델 좌표
        Vector3f rh = toModel(p, p.gripItem);
        Vector3f lh = toModel(p, p.supItem);
        if (k.pistolGrip()) lh.add(1.2f * side, 0.4f, 0.3f);   // 왼손은 오른손을 감싸 쥠
        if (u >= 0) {
            // 받치는 손: 파우치(허리)로 내려갔다가 새 탄창을 들고 올라옴
            float down = smooth(seg(u, 0.08f, 0.3f)) * (1 - smooth(seg(u, 0.36f, 0.56f)));
            Vector3f pouch = new Vector3f(1.5f * side, 11f, -2.5f).add(0, m.body.y, 0);
            lh.lerp(pouch, down);
        }
        ModelPart main = right ? m.rightArm : m.leftArm, sup = right ? m.leftArm : m.rightArm;
        reach(main, rh, right ? -1f : 1f);
        reach(sup, lh, right ? 1f : -1f);
        if (m instanceof PlayerModel<?> pm) {
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftSleeve.copyFrom(pm.leftArm);
        }
        posed++;
    }

    /** 총 모델 좌표(블록, 0~1) → 사람 모델 좌표(픽셀) */
    static Vector3f toModel(Pose p, Vector3f item) {
        // 그릴 때: T(grip) · rot · Rz(180°) · S(ts) · T(-gripItem)  (블록 단위) → 픽셀은 ×16
        Vector3f v = new Vector3f(item).sub(p.gripItem).mul(p.ts);
        v.set(-v.x, -v.y, v.z);
        p.rot.transform(v);
        return v.mul(16f).add(p.grip);
    }

    /** 어깨(회전축)에서 손끝이 target 에 오도록 팔을 돌리고 길이를 맞춤 */
    static void reach(ModelPart arm, Vector3f target, float handX) {
        Vector3f d = new Vector3f(target).sub(arm.x, arm.y, arm.z);
        Vector3f h = new Vector3f(handX, 10f, 0f);
        float len = d.length();
        if (len < 1e-3f) return;
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(h).normalize(), new Vector3f(d).div(len));
        Vector3f eul = q.getEulerAnglesZYX(new Vector3f());
        arm.xRot = eul.x;
        arm.yRot = eul.y;
        arm.zRot = eul.z;
        float s = Mth.clamp(len / h.length(), 0.7f, 1.5f);
        arm.yScale = s;
    }

    static void resetScale(HumanoidModel<?> m) {
        m.rightArm.yScale = 1f;
        m.leftArm.yScale = 1f;
        if (m instanceof PlayerModel<?> pm) {
            pm.rightSleeve.yScale = 1f;
            pm.leftSleeve.yScale = 1f;
        }
    }

    // ── ItemInHandLayer: 총을 계산한 자리에 그림 (true = 그렸으니 원래 그리기는 건너뜀) ──
    public static boolean render(Object parentModel, LivingEntity e, ItemStack stack, PoseStack ps, MultiBufferSource buf, int light) {
        if (!(parentModel instanceof HumanoidModel<?> m)) return false;
        Pose p = LAST.get(m);
        if (p == null || p.entity != e.getId() || kindFor(e, stack) == null) return false;
        Minecraft mc = Minecraft.getInstance();
        var ir = mc.getItemRenderer();
        var model = ir.getModel(stack, e.level(), e, e.getId());
        ps.pushPose();
        ps.translate(p.grip.x / 16f, p.grip.y / 16f, p.grip.z / 16f);
        ps.mulPose(p.rot);
        ps.mulPose(new Quaternionf().rotationZ(Mth.PI));
        ps.scale(p.ts, p.ts, p.ts);
        // ItemRenderer.render 가 (-0.5,-0.5,-0.5) 를 옮기므로 그만큼 더함
        ps.translate(-p.gripItem.x + 0.5f, -p.gripItem.y + 0.5f, -p.gripItem.z + 0.5f);
        // 이 자리의 총구·배출구를 월드 좌표로 기억 (엔티티 그리기 행렬 = 카메라 기준 위치)
        if (p.muzzleItem != null && mc.level != null) {
            var mat = ps.last().pose();
            var cam = mc.gameRenderer.getMainCamera().getPosition();
            Vector3f mz = mat.transformPosition(new Vector3f(p.muzzleItem).sub(0.5f, 0.5f, 0.5f));
            Vector3f back = mat.transformPosition(new Vector3f(p.muzzleItem).add(0, 0, 0.5f).sub(0.5f, 0.5f, 0.5f));
            Vector3f rx = mat.transformPosition(new Vector3f(p.muzzleItem).add(0.3f, 0, 0).sub(0.5f, 0.5f, 0.5f));
            net.minecraft.world.phys.Vec3 m0 = new net.minecraft.world.phys.Vec3(mz.x + cam.x, mz.y + cam.y, mz.z + cam.z);
            net.minecraft.world.phys.Vec3 fwd = new net.minecraft.world.phys.Vec3(mz.x - back.x, mz.y - back.y, mz.z - back.z).normalize();
            net.minecraft.world.phys.Vec3 rt = new net.minecraft.world.phys.Vec3(rx.x - mz.x, rx.y - mz.y, rx.z - mz.z).normalize();
            net.minecraft.world.phys.Vec3 port = null;
            if (p.portItem != null) {
                Vector3f pp = mat.transformPosition(new Vector3f(p.portItem).sub(0.5f, 0.5f, 0.5f));
                port = new net.minecraft.world.phys.Vec3(pp.x + cam.x, pp.y + cam.y, pp.z + cam.z);
            }
            MUZZLES.put(e.getId(), new Muzzle(m0, port, fwd, rt, mc.level.getGameTime()));
            if (MUZZLES.size() > 256) MUZZLES.clear();
            muzzlesRecorded++;
        }
        ir.render(stack, ItemDisplayContext.NONE, false, ps, buf, light, OverlayTexture.NO_OVERLAY, model);
        ps.popPose();
        drawn++;
        return true;
    }

    private static float seg(float u, float a, float b) {
        return Mth.clamp((u - a) / (b - a), 0f, 1f);
    }

    private static float smooth(float f) {
        return f * f * (3 - 2 * f);
    }

    private GunTpPose() {}
}
