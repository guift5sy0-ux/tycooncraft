package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.vehicle.CarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * v0.43.76 운전석: 조향에 따라 도는 운전대 (1인칭이면 내 두 손이 림을 잡고 같이 돎), 속도계 · 회전계 바늘 (가상 변속기),
 * 가운데 화면 (속도 · 기어 · 회전 막대). 위치는 tools/meshbody.py 의 COCKPIT 출력 (모델 단위, 1 = 1/8 블록).
 */
public final class CarCockpit {
    /** @param steer 운전대 중심 · @param cluster 계기판 면 중심 · @param screen 가운데 화면 중심 · @param vmax 속도계 기준 최고 속도 (km/h) */
    public record Layout(ModelResourceLocation steerModel, float[] steer, float radius, float tilt, float[] cluster, float cw, float ch,
                         float[] screen, float sw, float sh, float vmax) {}

    static final Map<String, Layout> BY_SKIN = new HashMap<>();
    static final ResourceLocation GAUGES = TycoonCraft.id("textures/vehicle/gauges.png");

    static void add(String skin, float[] steer, float[] cluster, float[] screen, float vmax) {
        BY_SKIN.put(skin, new Layout(CarSkins.id(skin + "_steer"), steer, 1.2f, 22f, cluster, 3.3f, 1.4f, screen, 2.3f, 1.25f, vmax));
    }

    static {
        add("lux_sport", new float[]{4.4f, 6.3f, 3.0f}, new float[]{4.4f, 6.9f, 1.91f}, new float[]{8f, 5.4f, 2.46f}, 96f);
        add("mini_cross", new float[]{4.6f, 9.1f, 2.2f}, new float[]{4.6f, 9.7f, 1.11f}, new float[]{8f, 8.2f, 1.66f}, 58f);
        add("car_wagon", new float[]{4.4f, 8.7f, 4.0f}, new float[]{4.4f, 9.3f, 2.91f}, new float[]{8f, 7.8f, 3.46f}, 69f);
        add("lux_wedge", new float[]{4.2f, 10.5f, 1.4f}, new float[]{4.2f, 11.1f, 0.31f}, new float[]{8f, 9.6f, 0.86f}, 83f);
    }

    public static Layout layout(CarSkins.Skin skin) {
        return skin == null ? null : BY_SKIN.get(skin.name());
    }

    // ── 가상 변속기 · 엔진 회전 (클라이언트, 차마다) ──
    public static final class Drive {
        public float rpm, rpmO, wheelDeg, wheelDegO;
        public int gear = 1;
        public float kmh, kmhO;
        public float latG, latGO, lonG, lonGO;     // 머리 쏠림 (스프링으로 따라감)
        float latV, lonV, lastSpeed;
        int shiftT;
        public boolean reverse;
    }

    static final Map<CarEntity, Drive> DRIVES = new WeakHashMap<>();
    static final float[] GEAR_TOP = {0.27f, 0.44f, 0.6f, 0.76f, 0.9f, 1.06f};   // 기어마다 7000rpm 때 속도 (최고 속도 비)

    public static Drive drive(CarEntity car) {
        return DRIVES.computeIfAbsent(car, c -> new Drive());
    }

    /** 매 틱 (VehicleClientHooks.tick) */
    public static void tick(CarEntity car, boolean localDriver, float throttleIn, float steerIn) {
        Drive d = drive(car);
        CarSkins.Skin skin = CarSkins.of(car);
        Layout L = layout(skin);
        float vmax = L != null ? L.vmax() : 70f;
        d.rpmO = d.rpm;
        d.kmhO = d.kmh;
        d.wheelDegO = d.wheelDeg;
        d.latGO = d.latG;
        d.lonGO = d.lonG;
        float v = car.forwardSpeed;
        d.kmh = Math.abs(v) * 72f;
        d.reverse = v < -0.01f;
        float acc = v - d.lastSpeed;
        d.lastSpeed = v;
        float throttle = localDriver ? throttleIn : (acc > 0.002f ? 1f : 0f);
        boolean running = car.engineRunning();
        // 기어: 회전이 높으면 올리고 낮으면 내림 (바꾸는 순간 회전이 뚝 떨어짐)
        float target;
        if (!running) {
            target = 0;
            d.gear = 1;
        } else if (d.reverse) {
            d.gear = 1;
            target = 900 + d.kmh / (vmax * 0.3f) * 6000f;
        } else {
            float top = vmax * GEAR_TOP[d.gear - 1];
            float r = d.kmh / top * 7000f;
            if (d.shiftT <= 0 && r > 6500f && throttle > 0 && d.gear < GEAR_TOP.length) {
                d.gear++;
                d.shiftT = 6;
            } else if (d.shiftT <= 0 && d.gear > 1 && r < (throttle > 0 ? 2600f : 1700f)) {
                d.gear--;
                d.shiftT = 6;
            }
            top = vmax * GEAR_TOP[d.gear - 1];
            r = d.kmh / top * 7000f;
            float idle = 850f + (throttle > 0 && d.kmh < 3 ? 2400f : 0f);   // 서 있을 때 밟으면 회전만 오름
            target = Math.max(idle, r) + (throttle > 0 ? 250f : -150f);
        }
        if (d.shiftT > 0) d.shiftT--;
        float k = d.shiftT > 3 ? 0.6f : 0.3f;
        d.rpm += (Mth.clamp(target, 0f, 7800f) - d.rpm) * k;
        if (running) d.rpm += (car.tickCount % 2 == 0 ? 1 : -1) * 12f;   // 공회전 떨림
        // 운전대: 앞바퀴 각도 × 조향비 (내가 운전하면 키 입력을 바로 따름 → 서 있어도 돎)
        float frontDeg = localDriver ? -steerIn * 28f : car.steer;
        float wheelTarget = frontDeg * 5.4f;          // 최대 ±151° (손이 림에서 안 떨어지는 범위)
        d.wheelDeg += (wheelTarget - d.wheelDeg) * (localDriver ? 0.28f : 0.35f);
        // 머리 쏠림: 옆 가속 (선회) · 앞뒤 가속을 스프링-감쇠로 따라감
        float lat = v * car.yawRate * Mth.DEG_TO_RAD * 20f;              // 블록/틱² 단위 비슷한 크기
        float lon = acc * 20f;
        d.latV += (Mth.clamp(lat, -1.5f, 1.5f) - d.latG) * 0.22f;
        d.latV *= 0.72f;
        d.latG += d.latV;
        d.lonV += (Mth.clamp(lon, -1.5f, 1.5f) - d.lonG) * 0.25f;
        d.lonV *= 0.7f;
        d.lonG += d.lonV;
    }

    // ── 그리기 (몸체 좌표: PassengerCarRenderer 의 차체와 같은 틀) ──
    public static void render(CarEntity car, CarSkins.Skin skin, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        Layout L = layout(skin);
        if (L == null) return;
        Drive d = drive(car);
        float wheelDeg = Mth.lerp(pt, d.wheelDegO, d.wheelDeg);
        var mc = Minecraft.getInstance();
        boolean me = mc.player != null && car.getControllingPassenger() == mc.player && mc.options.getCameraType().isFirstPerson();
        // 운전대
        ps.pushPose();
        units(ps, L.steer());
        ps.mulPose(Axis.XP.rotationDegrees(L.tilt()));
        ps.mulPose(Axis.ZP.rotationDegrees(-wheelDeg));
        VehicleModels.part(ps, CarShaders.buffer(buffers), L.steerModel(), 2f, light);
        ps.popPose();
        // 손 (1인칭 운전자)
        if (me) hands(car, L, wheelDeg, pt, ps, buffers, light);
        // 계기판 · 화면 (가까이 있을 때만)
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(car.position()) < 100) {
            gauges(L, d, pt, ps, buffers);
            screen(car, L, d, pt, ps, buffers);
        }
    }

    static void units(PoseStack ps, float[] p) {
        ps.translate((p[0] - 8f) / 8f, p[1] / 8f, (p[2] - 8f) / 8f);
    }

    public static int handFrames;

    /** 내 두 팔: 어깨 (눈 기준) → 림 위 9·3시 근처를 잡은 손. 운전대가 많이 돌면 손은 ±115° 에서 멈추고 림만 미끄러짐 */
    static void hands(CarEntity car, Layout L, float wheelDeg, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        AbstractClientPlayer pl = mc.player;
        if (!(mc.getEntityRenderDispatcher().getRenderer(pl) instanceof PlayerRenderer pr)) return;
        // 눈 위치를 몸체 좌표로 (차 회전만 되돌림, 서스펜션 기울기는 작아서 무시)
        float yaw = Mth.rotLerp(pt, car.yRotO, car.getYRot());
        var cam = mc.gameRenderer.getMainCamera().getPosition();
        double ex = cam.x - Mth.lerp(pt, car.xo, car.getX()), ey = cam.y - Mth.lerp(pt, car.yo, car.getY()), ez = cam.z - Mth.lerp(pt, car.zo, car.getZ());
        float a = (180f - yaw) * Mth.DEG_TO_RAD;
        float cs = Mth.cos(a), sn = Mth.sin(a);
        // 렌더 틀: 월드 = rotY(a) · 몸체  →  몸체 = rotY(-a) · 월드
        var susp = car.susp();
        if (susp != null) ey -= susp.bodyY(pt) - Mth.lerp(pt, car.yo, car.getY());     // 차체가 서스펜션으로 뜬 만큼
        Vector3f eye = new Vector3f((float) (ex * cs - ez * sn), (float) ey, (float) (ex * sn + ez * cs));
        Vector3f c = new Vector3f((L.steer()[0] - 8f) / 8f, L.steer()[1] / 8f, (L.steer()[2] - 8f) / 8f);
        float R = L.radius() / 8f;
        float handDeg = Mth.clamp(wheelDeg, -155f, 155f);
        boolean slim = "slim".equals(pl.getSkin().model().id());
        for (int side = -1; side <= 1; side += 2) {
            boolean right = side > 0;
            // 림 위 잡는 곳 (운전대 좌표: 9시/3시에서 살짝 위), 운전대 회전 · 기울기 적용
            float ang = (right ? 12f : 180f - 12f) - handDeg;
            Vector3f g = new Vector3f(Mth.cos(ang * Mth.DEG_TO_RAD) * R, Mth.sin(ang * Mth.DEG_TO_RAD) * R, 0.02f);
            g.rotateX(L.tilt() * Mth.DEG_TO_RAD);
            g.add(c);
            Vector3f sh = new Vector3f(eye).add(side * 0.36f, -0.5f, 0.06f);    // 어깨 (화면 아래 모서리 밖)
            Vector3f dir = new Vector3f(g).sub(sh);
            float len = dir.length();
            dir.normalize();
            // 팔 좌표: +Y = 어깨→손, +Z = 위쪽을 팔에 수직으로
            Vector3f up = new Vector3f(0, 1, 0);
            Vector3f zAx = new Vector3f(up).sub(new Vector3f(dir).mul(up.dot(dir))).normalize();
            Vector3f xAx = new Vector3f(dir).cross(zAx).normalize();
            Matrix3f rot = new Matrix3f(xAx, dir, zAx);
            ps.pushPose();
            ps.translate(sh.x, sh.y, sh.z);
            ps.last().pose().mul(new Matrix4f(rot));
            ps.last().normal().mul(rot);
            float s = len / 0.62f;
            ps.scale(0.5f, s, 0.5f);        // 1인칭에선 팔이 눈앞이라 굵게 보이므로 절반 굵기
            // renderHand 가 팔을 (∓5, 2(슬림 2.5), 0)/16 에 두므로 되돌림
            ps.translate((right ? 5f : -5f) / 16f, -(slim ? 2.5f : 2f) / 16f, 0);
            if (right) pr.renderRightHand(ps, buffers, light, pl);
            else pr.renderLeftHand(ps, buffers, light, pl);
            ps.popPose();
            handFrames++;
        }
    }

    /** 바닐라 1인칭 손 · 든 물건을 숨길지 (운전 중엔 두 손 모두 운전대를 잡음) */
    public static boolean hideVanillaHand(net.minecraft.world.InteractionHand hand) {
        var mc = Minecraft.getInstance();
        var pl = mc.player;
        if (pl == null || !(pl.getVehicle() instanceof CarEntity car) || car.getControllingPassenger() != pl) return false;
        if (layout(CarSkins.of(car)) == null) return false;
        return true;      // 운전 중엔 두 손 모두 운전대
    }

    static final int FULL = LightTexture.FULL_BRIGHT;

    static void quad(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int r, int g, int b, int a) {
        vc.addVertex(p, x0, y0, z).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x1, y0, z).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x1, y1, z).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x0, y1, z).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
    }

    /** 바늘: 가운데에서 끝까지 가는 사다리꼴 (흰 칸 + 색) */
    static void needle(VertexConsumer vc, PoseStack.Pose p, float cx, float cy, float r, float t, float z, int col) {
        float a = (225f - 270f * Mth.clamp(t, -0.02f, 1.02f)) * Mth.DEG_TO_RAD;
        float dx = Mth.cos(a), dy = Mth.sin(a);
        float nx = -dy, ny = dx;
        float w0 = r * 0.045f, w1 = r * 0.012f;
        float bx = cx - dx * r * 0.18f, by = cy - dy * r * 0.18f, tx = cx + dx * r * 0.86f, ty = cy + dy * r * 0.86f;
        float u = 0.5f, v = 265f / 272f;
        int R = (col >> 16) & 255, G = (col >> 8) & 255, B = col & 255;
        vc.addVertex(p, bx - nx * w0, by - ny * w0, z).setColor(R, G, B, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, bx + nx * w0, by + ny * w0, z).setColor(R, G, B, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, tx + nx * w1, ty + ny * w1, z).setColor(R, G, B, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        vc.addVertex(p, tx - nx * w1, ty - ny * w1, z).setColor(R, G, B, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
    }

    static void gauges(Layout L, Drive d, float pt, PoseStack ps, MultiBufferSource buffers) {
        ps.pushPose();
        units(ps, L.cluster());
        ps.scale(1 / 8f, 1 / 8f, 1 / 8f);        // 이제 1 = 모델 단위
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GAUGES));
        var p = ps.last();
        float r = Math.min(L.ch() * 0.47f, L.cw() * 0.235f);
        float lx = -L.cw() * 0.25f, rx = L.cw() * 0.25f;
        float vTop = 0f, vBot = 256f / 272f;
        quad(vc, p, lx - r, -r, lx + r, r, 0.012f, 0f, vTop, 0.5f, vBot, 255, 255, 255, 255);
        quad(vc, p, rx - r, -r, rx + r, r, 0.012f, 0.5f, vTop, 1f, vBot, 255, 255, 255, 255);
        float kmh = Mth.lerp(pt, d.kmhO, d.kmh), rpm = Mth.lerp(pt, d.rpmO, d.rpm);
        needle(vc, p, lx, 0, r, kmh / 120f, 0.03f, 0xFF4A1E);
        needle(vc, p, rx, 0, r, rpm / 8000f, 0.03f, 0xFF4A1E);
        // 바늘 축 덮개
        float hc = r * 0.09f;
        quad(vc, p, lx - hc, -hc, lx + hc, hc, 0.04f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 30, 30, 34, 255);
        quad(vc, p, rx - hc, -hc, rx + hc, hc, 0.04f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 30, 30, 34, 255);
        // 변속 표시등 (회전계 위): 6500 넘으면 켜짐
        boolean shift = rpm > 6300f;
        float sw = r * 0.5f;
        quad(vc, p, rx - sw, r * 1.0f, rx + sw, r * 1.12f, 0.03f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, shift ? 255 : 50, shift ? 60 : 20, shift ? 40 : 20, 255);
        ps.popPose();
    }

    static void screen(CarEntity car, Layout L, Drive d, float pt, PoseStack ps, MultiBufferSource buffers) {
        ps.pushPose();
        units(ps, L.screen());
        ps.scale(1 / 8f, 1 / 8f, 1 / 8f);
        var p = ps.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GAUGES));
        float w = L.sw() / 2, h = L.sh() / 2;
        quad(vc, p, -w, -h, w, h, 0.01f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 8, 12, 18, 255);
        // 회전 막대 (아래쪽 띠, 초록 → 노랑 → 빨강)
        float rpm = Mth.lerp(pt, d.rpmO, d.rpm);
        int segs = 16;
        for (int i = 0; i < segs; i++) {
            float t = (i + 0.5f) / segs;
            boolean on = rpm / 8000f > t;
            int col = t < 0.6f ? 0x3CDC5A : t < 0.8f ? 0xF0D232 : 0xF0372D;
            float x0 = -w * 0.88f + (w * 1.76f) * i / segs, x1 = x0 + w * 1.76f / segs * 0.8f;
            quad(vc, p, x0, -h * 0.82f, x1, -h * 0.62f, 0.02f, 0.5f, 262f / 272f, 0.51f, 270f / 272f,
                    on ? (col >> 16) & 255 : 30, on ? (col >> 8) & 255 : 34, on ? col & 255 : 40, 255);
        }
        // 글자: 속도 (크게) · 기어
        Font font = Minecraft.getInstance().font;
        String sp = String.valueOf(Math.round(Mth.lerp(pt, d.kmhO, d.kmh)));
        String gear = !car.engineRunning() ? "P" : d.reverse ? "R" : d.kmh < 0.5f ? "N" : String.valueOf(d.gear);
        ps.pushPose();
        ps.translate(-w * 0.15f, h * 0.05f, 0.03f);
        ps.scale(0.042f, -0.042f, 0.042f);
        font.drawInBatch(sp, -font.width(sp), -8, 0xFFFFFFFF, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
        ps.scale(0.5f, 0.5f, 0.5f);
        font.drawInBatch("km/h", 3 * 2, 0, 0xFF9AA6B4, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
        ps.popPose();
        ps.pushPose();
        ps.translate(w * 0.62f, h * 0.05f, 0.03f);
        ps.scale(0.05f, -0.05f, 0.05f);
        font.drawInBatch(gear, -font.width(gear) / 2f, -8, gear.equals("R") ? 0xFFFF5040 : 0xFFFFC040, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
        ps.popPose();
        ps.popPose();
    }

    private CarCockpit() {}
}
