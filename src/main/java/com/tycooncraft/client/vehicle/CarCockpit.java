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
    public record Layout(ModelResourceLocation steerModel, ModelResourceLocation glowModel, float[] steer, float radius, float tilt, float[] cluster, float cw, float ch,
                         float[] screen, float sw, float sh, float[] button, float vmax) {}

    static final Map<String, Layout> BY_SKIN = new HashMap<>();
    static final ResourceLocation GAUGES = TycoonCraft.id("textures/vehicle/gauges.png");

    static void add(String skin, float[] steer, float[] cluster, float ch, float[] screen, float[] button, float vmax) {
        BY_SKIN.put(skin, new Layout(CarSkins.id(skin + "_steer"), CarSkins.id(skin + "_glow"), steer, 1.55f, 24f, cluster, 3.3f, ch, screen, 2.3f, 1.25f, button, vmax));
    }

    static {   // tools/meshbody.py 의 COCKPIT · BUTTON 출력
        add("lux_sport", new float[]{4.4f, 6.4f, 3.6f}, new float[]{4.4f, 7.423f, 2.66f}, 0.745f, new float[]{8f, 5.4f, 2.46f}, new float[]{2.0f, 5.8f, 2.54f}, 96f);
        add("mini_cross", new float[]{4.6f, 8.9f, 4.7f}, new float[]{4.6f, 10.08f, 3.76f}, 1.06f, new float[]{8f, 7.9f, 3.56f}, new float[]{2.2f, 8.3f, 3.64f}, 58f);
        add("car_wagon", new float[]{4.4f, 8.2f, 5.95f}, new float[]{4.4f, 9.275f, 5.01f}, 0.851f, new float[]{8f, 7.2f, 4.81f}, new float[]{2.0f, 7.6f, 4.89f}, 69f);
        add("lux_wedge", new float[]{4.2f, 10.3f, 3.6f}, new float[]{4.2f, 11.48f, 2.66f}, 1.06f, new float[]{8f, 9.3f, 2.46f}, new float[]{1.8f, 9.7f, 2.54f}, 83f);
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
        public float pressT, pressTO;          // 시동 버튼 누르는 손 (12 → 0)
        public int ign, crankT, bootT;         // 시동 상태 (차에서 받음) · 스타터 돈 시간 · 켜진 뒤 화면 켜지는 시간
        boolean pendingSend;                   // 손이 버튼에 닿으면 서버로 보냄
    }

    /** X 를 눌렀을 때 (클라이언트): 1인칭 운전석이면 왼손이 버튼까지 가서 닿는 순간 시동 신호, 아니면 바로 */
    public static boolean pressButton(CarEntity car) {
        var mc = Minecraft.getInstance();
        boolean visible = layout(CarSkins.of(car)) != null && mc.options.getCameraType().isFirstPerson() && car.getControllingPassenger() == mc.player;
        if (!visible) return false;
        Drive d = drive(car);
        if (d.pressT > 0) return true;                 // 누르는 중엔 다시 안 받음
        d.pressT = PRESS_T;
        d.pressTO = PRESS_T;
        d.pendingSend = true;
        return true;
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
        d.pressTO = d.pressT;
        if (d.pressT > 0) d.pressT--;
        if (d.pendingSend && PRESS_T - d.pressT >= PRESS_CONTACT) {   // 손가락이 버튼에 닿은 순간
            d.pendingSend = false;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(com.tycooncraft.network.IgnitionPayload.INSTANCE);
        }
        int ign = car.ignition();
        if (ign == 1 && d.ign != 1) {               // 스타터 소리
            car.level().playLocalSound(car.getX(), car.getY(), car.getZ(), com.tycooncraft.registry.ModSounds.ENGINE_START.get(), net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f, false);
            d.crankT = 0;
        }
        if (ign == 1) d.crankT++;
        if (ign == 2 && d.ign != 2) d.bootT = 0;
        if (ign == 2) d.bootT++;
        if (ign == 0) d.bootT = 0;
        d.ign = ign;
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
            target = d.ign == 1 ? 250f + 120f * Mth.sin(d.crankT * 2.1f) : 0;   // 스타터가 돌리는 낮은 회전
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
            float flare = d.bootT < 40 ? 1150f * (float) Math.exp(-d.bootT / 9f) : 0f;   // 시동 걸리는 순간 회전이 확 올랐다 공회전으로
            float idle = 850f + flare + (throttle > 0 && d.kmh < 3 ? 2400f : 0f);   // 서 있을 때 밟으면 회전만 오름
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
            button(L, d, pt, ps, buffers);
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
        float tilt = L.tilt() * Mth.DEG_TO_RAD;
        float handDeg = Mth.clamp(wheelDeg, -150f, 150f);
        boolean slim = "slim".equals(pl.getSkin().model().id());
        Vector3f axis = new Vector3f(0, 0, 1).rotateX(tilt);                       // 운전대 축 (운전자 쪽)
        Drive d = drive(car);
        float press = pressCurve(Mth.lerp(pt, d.pressTO, d.pressT));
        Vector3f btn = L.button() == null ? null : new Vector3f((L.button()[0] - 8f) / 8f, L.button()[1] / 8f, (L.button()[2] - 8f) / 8f);
        ResourceLocation skinTex = pl.getSkin().texture();
        for (int side = -1; side <= 1; side += 2) {
            boolean right = side > 0;
            // 잡는 곳: 림 중심선 위 9시·3시에서 살짝 위 (운전대와 같이 돎)
            float phi = ((right ? 14f : 180f - 14f) - handDeg) * Mth.DEG_TO_RAD;
            Vector3f radial = new Vector3f(Mth.cos(phi), Mth.sin(phi), 0).rotateX(tilt);
            Vector3f tang = new Vector3f(-Mth.sin(phi), Mth.cos(phi), 0).rotateX(tilt);
            Vector3f grip = new Vector3f(radial).mul(R).add(c);
            if (!right && btn != null && press > 0) {                               // 왼손이 시동 버튼을 누르러 감
                Vector3f to = new Vector3f(btn).add(0, 0, 0.035f - press * 0.012f);
                grip.lerp(to, Math.min(1f, press * 1.6f));
                radial.lerp(new Vector3f(0, -1, 0), press).normalize();
                tang.lerp(new Vector3f(-1, 0, 0), press).normalize();
            }
            // 주먹: 림을 감싸 쥔 상자 (림 둘레 방향으로 길쭉, 피부 손 부분 텍스처)
            Vector3f zAx = new Vector3f(tang).cross(radial).normalize();          // 대략 운전대 축
            Vector3f fistC = new Vector3f(grip).add(new Vector3f(zAx).mul(0.008f));
            fist(ps, buffers.getBuffer(RenderType.entitySolid(skinTex)), light, fistC, radial, tang, zAx, right, slim);
            // 아랫팔: 어깨 → 주먹 한가운데 (팔 끝이 주먹 속에 묻혀 끊김 없이 이어짐)
            Vector3f wrist = new Vector3f(fistC).add(new Vector3f(zAx).mul(0.012f));
            Vector3f sh = new Vector3f(eye).add(side * 0.34f, -0.56f, 0.12f);   // 어깨 (화면 아래 모서리 밖)
            Vector3f dir = new Vector3f(wrist).sub(sh);
            float len = dir.length();
            dir.normalize();
            Vector3f up = new Vector3f(0, 1, 0);
            Vector3f zA = new Vector3f(up).sub(new Vector3f(dir).mul(up.dot(dir))).normalize();
            Vector3f xA = new Vector3f(dir).cross(zA).normalize();
            Matrix3f rot = new Matrix3f(xA, dir, zA);
            ps.pushPose();
            ps.translate(sh.x, sh.y, sh.z);
            ps.last().pose().mul(new Matrix4f(rot));
            ps.last().normal().mul(rot);
            ps.scale(0.34f, len / (10f / 16f), 0.34f);       // 상자 끝 (y = 10px) 이 주먹 속 · 1인칭이라 가늘게
            float cx = (slim ? 0.5f : 1f) * (right ? 1f : -1f);   // 팔 상자가 회전축에서 비켜 있는 것 보정
            ps.translate(cx / 16f, 0, 0);
            armPart(pr, pl, skinTex, right, ps, buffers, light);
            ps.popPose();
            handFrames++;
        }
    }

    /** 플레이어 모델의 팔 (+소매) 만 원점 기준으로 그림: 어깨 관절 = 원점, 팔이 +y 로 뻗음 */
    static void armPart(PlayerRenderer pr, AbstractClientPlayer pl, ResourceLocation skin, boolean right, PoseStack ps, MultiBufferSource buffers, int light) {
        var model = pr.getModel();
        net.minecraft.client.model.geom.ModelPart arm = right ? model.rightArm : model.leftArm;
        net.minecraft.client.model.geom.ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        var a0 = arm.storePose();
        var s0 = sleeve.storePose();
        boolean av = arm.visible, sv = sleeve.visible;
        arm.setPos(0, 0, 0);
        arm.setRotation(0, 0, 0);
        sleeve.setPos(0, 0, 0);
        sleeve.setRotation(0, 0, 0);
        arm.visible = true;
        sleeve.visible = pl.isModelPartShown(right ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        arm.render(ps, buffers.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
        if (sleeve.visible) sleeve.render(ps, buffers.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        arm.loadPose(a0);
        sleeve.loadPose(s0);
        arm.visible = av;
        sleeve.visible = sv;
    }

    public static final int PRESS_T = 16, PRESS_CONTACT = 6;

    /** 누르기 곡선 0..1..0 (16틱: 뻗기 6 · 눌러 있기 3 · 돌아오기 7) */
    static float pressCurve(float t) {
        float u = PRESS_T - t;                 // 지난 시간
        if (t <= 0) return 0;
        if (u < PRESS_CONTACT) return smooth(u / PRESS_CONTACT);
        if (u < PRESS_CONTACT + 3) return 1f;
        return smooth(1f - (u - PRESS_CONTACT - 3f) / 7f);
    }

    /** 버튼이 눌려 들어간 정도 (손이 닿아 있는 동안) */
    static float buttonDepth(float t) {
        float u = PRESS_T - t;
        return (t > 0 && u >= PRESS_CONTACT - 0.5f && u < PRESS_CONTACT + 3.5f) ? 1f : 0f;
    }

    static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3 - 2 * x);
    }

    /** 주먹 상자: 가운데 p, 축 (x = 바깥, y = 림 둘레, z = 운전대 축), 크기는 블록 */
    static void fist(PoseStack ps, VertexConsumer vc, int light, Vector3f p, Vector3f ax, Vector3f ay, Vector3f az, boolean right, boolean slim) {
        float hx = 0.04f, hy = 0.05f, hz = 0.042f;     // 팔 (0.085) 보다 조금 굵게 → 손이 림을 감싼 모양
        float u0, v0 = 28f / 64f, v1 = 32f / 64f;
        if (right) u0 = (slim ? 43f : 44f) / 64f;
        else u0 = (slim ? 36f : 36f) / 64f;
        float u1 = u0 + (slim ? 3f : 4f) / 64f;
        if (!right) { v0 = 60f / 64f; v1 = 64f / 64f; }
        var pose = ps.last();
        Vector3f[] axes = {ax, ay, az};
        float[] h = {hx, hy, hz};
        for (int f = 0; f < 6; f++) {
            int k = f / 2;
            float sg = (f % 2 == 0) ? 1f : -1f;
            Vector3f n = new Vector3f(axes[k]).mul(sg);
            Vector3f a1 = axes[(k + 1) % 3], a2 = axes[(k + 2) % 3];
            float h1 = h[(k + 1) % 3], h2 = h[(k + 2) % 3];
            Vector3f cen = new Vector3f(p).add(new Vector3f(n).mul(h[k]));
            Vector3f[] q = {
                    new Vector3f(cen).sub(new Vector3f(a1).mul(h1)).sub(new Vector3f(a2).mul(h2)),
                    new Vector3f(cen).add(new Vector3f(a1).mul(h1)).sub(new Vector3f(a2).mul(h2)),
                    new Vector3f(cen).add(new Vector3f(a1).mul(h1)).add(new Vector3f(a2).mul(h2)),
                    new Vector3f(cen).sub(new Vector3f(a1).mul(h1)).add(new Vector3f(a2).mul(h2))};
            // 바깥에서 볼 때 반시계가 되게
            Vector3f cr = new Vector3f(q[1]).sub(q[0]).cross(new Vector3f(q[2]).sub(q[0]));
            if (cr.dot(n) < 0) { Vector3f t = q[1]; q[1] = q[3]; q[3] = t; }
            float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
            for (int i = 0; i < 4; i++)
                vc.addVertex(pose, q[i].x, q[i].y, q[i].z).setColor(255, 255, 255, 255).setUv(uv[i][0], uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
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
        // 시동 꺼짐: 계기판 불 꺼짐 (어둡게) · 시동 거는 중: 바늘이 끝까지 쓸고 돌아옴 · 경고등 켜짐
        boolean lit = d.ign != 0;
        int bl = lit ? 255 : 46;
        quad(vc, p, lx - r, -r, lx + r, r, 0.012f, 0f, vTop, 0.5f, vBot, bl, bl, bl, 255);
        quad(vc, p, rx - r, -r, rx + r, r, 0.012f, 0.5f, vTop, 1f, vBot, bl, bl, bl, 255);
        float kmh = Mth.lerp(pt, d.kmhO, d.kmh), rpm = Mth.lerp(pt, d.rpmO, d.rpm);
        float ts = kmh / 120f, tr = rpm / 8000f;
        if (d.ign == 1) {
            float sweep = Mth.sin(Mth.PI * Mth.clamp((d.crankT + pt) / (float) com.tycooncraft.vehicle.VehicleEntity.CRANK_TICKS, 0f, 1f));
            ts = Math.max(ts, sweep);
            tr = Math.max(tr, sweep);
        }
        int nc = lit ? 0xFF4A1E : 0x5A2A1E;
        needle(vc, p, lx, 0, r, ts, 0.03f, nc);
        needle(vc, p, rx, 0, r, tr, 0.03f, nc);
        // 바늘 축 덮개
        float hc = r * 0.09f;
        quad(vc, p, lx - hc, -hc, lx + hc, hc, 0.04f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 30, 30, 34, 255);
        quad(vc, p, rx - hc, -hc, rx + hc, hc, 0.04f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 30, 30, 34, 255);
        // 변속 표시등 (회전계 위): 6300 넘으면 켜짐
        boolean shift = lit && rpm > 6300f;
        float sw = r * 0.5f;
        quad(vc, p, rx - sw, r * 1.0f, rx + sw, r * 1.12f, 0.03f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, shift ? 255 : 50, shift ? 60 : 20, shift ? 40 : 20, 255);
        // 경고등 줄 (두 계기 사이 아래): 시동 거는 동안 · 켜진 직후 잠깐
        boolean warn = d.ign == 1 || (d.ign == 2 && d.bootT < 14);
        int[] wc = {0xE83A30, 0xF0A020, 0xE83A30, 0xF0A020};
        float wsz = r * 0.13f;
        for (int i = 0; i < 4; i++) {
            float x = -wsz * 3.3f + i * wsz * 2.2f;
            int col = warn ? wc[i] : 0x2A2A2E;
            quad(vc, p, x - wsz * 0.8f, -r * 0.92f, x + wsz * 0.8f, -r * 0.92f + wsz * 1.6f, 0.03f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, (col >> 16) & 255, (col >> 8) & 255, col & 255, 255);
        }
        ps.popPose();
    }

    static void screen(CarEntity car, Layout L, Drive d, float pt, PoseStack ps, MultiBufferSource buffers) {
        ps.pushPose();
        units(ps, L.screen());
        ps.scale(1 / 8f, 1 / 8f, 1 / 8f);
        var p = ps.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GAUGES));
        float w = L.sw() / 2, h = L.sh() / 2;
        Font font = Minecraft.getInstance().font;
        quad(vc, p, -w, -h, w, h, 0.01f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, d.ign == 0 ? 4 : 8, d.ign == 0 ? 5 : 12, d.ign == 0 ? 7 : 18, 255);
        if (d.ign == 0) {                                  // 꺼짐: 시동 안내만 희미하게
            String k = "[" + VehicleKeyBinds.IGNITION.getTranslatedKeyMessage().getString() + "] START";
            ps.pushPose();
            ps.translate(0, 0, 0.03f);
            ps.scale(0.028f, -0.028f, 0.028f);
            font.drawInBatch(k, -font.width(k) / 2f, -4, 0xFF3A4450, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
            ps.popPose();
            ps.popPose();
            return;
        }
        if (d.ign == 1 || d.bootT < 20) {                  // 켜지는 화면: 로고 + 진행 막대
            float prog = d.ign == 1 ? Mth.clamp((d.crankT + pt) / (float) com.tycooncraft.vehicle.VehicleEntity.CRANK_TICKS, 0f, 1f) * 0.8f : 0.8f + 0.2f * Math.min(1f, (d.bootT + pt) / 20f);
            quad(vc, p, -w * 0.7f, -h * 0.45f, -w * 0.7f + w * 1.4f * prog, -h * 0.35f, 0.02f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, 212, 166, 58, 255);
            ps.pushPose();                                 // 글자는 다른 버퍼라 사각형을 다 그린 뒤에
            ps.translate(0, h * 0.2f, 0.03f);
            ps.scale(0.05f, -0.05f, 0.05f);
            String logo = "TYCOON";
            font.drawInBatch(logo, -font.width(logo) / 2f, -4, 0xFFD4A63A, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
            ps.popPose();
            ps.popPose();
            return;
        }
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
        String sp = String.valueOf(Math.round(Mth.lerp(pt, d.kmhO, d.kmh)));
        String gear = d.reverse ? "R" : d.kmh < 0.5f ? "N" : String.valueOf(d.gear);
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

    /** 시동 버튼 불빛: 꺼짐 = 호박색 (깜빡임 없이) · 거는 중 = 깜빡임 · 켜짐 = 초록. 누르면 살짝 들어감 */
    static void button(Layout L, Drive d, float pt, PoseStack ps, MultiBufferSource buffers) {
        if (L.button() == null) return;
        ps.pushPose();
        units(ps, L.button());
        ps.scale(1 / 8f, 1 / 8f, 1 / 8f);
        ps.translate(0, 0, -0.06f * buttonDepth(Mth.lerp(pt, d.pressTO, d.pressT)));
        var p = ps.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GAUGES));
        int col = d.ign == 2 ? 0x46E070 : d.ign == 1 ? (((d.crankT / 3) % 2 == 0) ? 0xFFC040 : 0x503010) : 0xE89A30;
        int n = 20;
        float r0 = 0.2f, r1 = 0.25f;
        for (int i = 0; i < n; i++) {                       // 고리 불빛
            float a0 = Mth.TWO_PI * i / n, a1 = Mth.TWO_PI * (i + 1) / n;
            float[] xs = {Mth.cos(a0) * r0, Mth.cos(a0) * r1, Mth.cos(a1) * r1, Mth.cos(a1) * r0};
            float[] ys = {Mth.sin(a0) * r0, Mth.sin(a0) * r1, Mth.sin(a1) * r1, Mth.sin(a1) * r0};
            for (int k = 0; k < 4; k++)
                vc.addVertex(p, xs[k], ys[k], 0.0f).setColor((col >> 16) & 255, (col >> 8) & 255, col & 255, 255).setUv(0.5f, 265f / 272f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(p, 0, 0, 1);
        }
        Font font = Minecraft.getInstance().font;
        ps.pushPose();
        ps.translate(0, 0, 0.01f);
        ps.scale(0.0105f, -0.0105f, 0.0105f);
        int tc = 0xFF000000 | col;
        font.drawInBatch("ENGINE", -font.width("ENGINE") / 2f, -9, tc, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
        font.drawInBatch("START", -font.width("START") / 2f, 1, tc, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
        ps.popPose();
        ps.popPose();
    }

    private CarCockpit() {}
}
