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
    public record Layout(ModelResourceLocation steerModel, ModelResourceLocation glowModel, ModelResourceLocation paddleL, ModelResourceLocation paddleR, float[] steer, float radius, float tilt, float[] cluster, float cw, float ch,
                         float[] screen, float sw, float sh, float[] button, float vmax) {}

    static final Map<String, Layout> BY_SKIN = new HashMap<>();
    static final ResourceLocation GAUGES = TycoonCraft.id("textures/vehicle/gauges.png");

    static void add(String skin, float[] steer, float[] cluster, float ch, float[] screen, float[] button, float vmax) {
        BY_SKIN.put(skin, new Layout(CarSkins.id(skin + "_steer"), CarSkins.id(skin + "_glow"), CarSkins.id(skin + "_paddle_l"), CarSkins.id(skin + "_paddle_r"), steer, 1.55f, 24f, cluster, 3.3f, ch, screen, 2.3f, 1.25f, button, vmax));
    }

    static {   // tools/meshbody.py 의 COCKPIT · BUTTON 출력 (v0.43.86 실내 재작업 · 기본 차 5종 추가: tools/objcars3.py)
        add("lux_sport", new float[]{4.4f, 6.4f, 3.6f}, new float[]{4.4f, 7.389f, 2.66f}, 0.678f, new float[]{8f, 5.4f, 2.46f}, new float[]{2.0f, 5.8f, 2.54f}, 96f);
        add("mini_cross", new float[]{4.6f, 8.9f, 4.7f}, new float[]{4.6f, 10.08f, 3.76f}, 1.06f, new float[]{8f, 7.9f, 3.56f}, new float[]{2.2f, 8.3f, 3.64f}, 58f);
        add("car_wagon", new float[]{4.4f, 8.2f, 5.95f}, new float[]{4.4f, 9.235f, 5.01f}, 0.77f, new float[]{8f, 7.2f, 4.81f}, new float[]{2.0f, 7.6f, 4.89f}, 69f);
        add("lux_wedge", new float[]{4.2f, 10.3f, 3.6f}, new float[]{4.2f, 11.48f, 2.66f}, 1.06f, new float[]{8f, 9.3f, 2.46f}, new float[]{1.8f, 9.7f, 2.54f}, 83f);
        add("mini", new float[]{4.72f, 7.06f, 4.7f}, new float[]{4.72f, 8.24f, 3.76f}, 1.06f, new float[]{8f, 6.06f, 3.56f}, new float[]{2.32f, 6.46f, 3.64f}, 58f);
        add("car", new float[]{4.5f, 8.96f, 5.95f}, new float[]{4.5f, 10.14f, 5.01f}, 1.06f, new float[]{8f, 7.96f, 4.81f}, new float[]{2.1f, 8.36f, 4.89f}, 69f);
        add("lux", new float[]{4.4f, 7.66f, 3.58f}, new float[]{4.4f, 8.84f, 2.64f}, 1.06f, new float[]{8f, 6.66f, 2.44f}, new float[]{2.0f, 7.06f, 2.52f}, 83f);
        add("suv", new float[]{4.4f, 9.46f, 3.18f}, new float[]{4.4f, 10.64f, 2.24f}, 1.06f, new float[]{8f, 8.46f, 2.04f}, new float[]{2.0f, 8.86f, 2.12f}, 69f);
        add("pickup", new float[]{4.4f, 9.46f, 0.78f}, new float[]{4.4f, 10.64f, -0.16f}, 1.06f, new float[]{8f, 8.46f, -0.36f}, new float[]{2.0f, 8.86f, -0.28f}, 65f);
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
        public int paddleUp, paddleDown;       // 변속 패들이 당겨진 시간 (틱)
        public float camP, camPO, camR, camRO; // 카메라가 따라가는 차체 기울기 (걸러서 천천히)
        float lastY;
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
                d.paddleUp = 5;
            } else if (d.shiftT <= 0 && d.gear > 1 && r < (throttle > 0 ? 2600f : 1700f)) {
                d.gear--;
                d.shiftT = 6;
                d.paddleDown = 5;
            }
            top = vmax * GEAR_TOP[d.gear - 1];
            r = d.kmh / top * 7000f;
            float flare = d.bootT < 40 ? 1150f * (float) Math.exp(-d.bootT / 9f) : 0f;   // 시동 걸리는 순간 회전이 확 올랐다 공회전으로
            float idle = 850f + flare + (throttle > 0 && d.kmh < 3 ? 2400f : 0f);   // 서 있을 때 밟으면 회전만 오름
            target = Math.max(idle, r) + (throttle > 0 ? 250f : -150f);
        }
        if (d.shiftT > 0) d.shiftT--;
        if (d.paddleUp > 0) d.paddleUp--;
        if (d.paddleDown > 0) d.paddleDown--;
        float k = d.shiftT > 3 ? 0.6f : 0.3f;
        d.rpm += (Mth.clamp(target, 0f, 7800f) - d.rpm) * k;
        if (running) d.rpm += (car.tickCount % 2 == 0 ? 1 : -1) * 12f;   // 공회전 떨림
        // 운전대: 앞바퀴 각도 × 조향비 (내가 운전하면 키 입력을 바로 따름 → 서 있어도 돎)
        float frontDeg = localDriver ? -steerIn * 28f : car.steer;
        float wheelTarget = frontDeg * 2.2f;          // v0.43.82 조향비 2.2 (레이싱 운전대): 끝까지 꺾어도 ±62° → 작은 움직임으로 크게 돎, 손이 항상 림을 쥔 채 따라감
        d.wheelDeg += (wheelTarget - d.wheelDeg) * (localDriver ? 0.28f : 0.35f);
        // 머리 쏠림: 옆 가속 (선회) · 앞뒤 가속을 스프링-감쇠로 따라감
        float lat = v * car.yawRate * Mth.DEG_TO_RAD * 20f;              // 블록/틱² 단위 비슷한 크기
        float dy = (float) car.getY() - d.lastY;
        d.lastY = (float) car.getY();
        boolean bump = Math.abs(dy) > 0.05f;                              // 턱을 오르내리는 틱: 그 순간 속도 변화는 머리 쏠림에 안 씀
        float lon = bump ? d.lonG * 0.8f : acc * 20f;
        d.latV += (Mth.clamp(lat, -1.5f, 1.5f) - d.latG) * 0.22f;
        d.latV *= 0.72f;
        d.latG += d.latV;
        d.lonV += (Mth.clamp(lon, -1.0f, 1.0f) - d.lonG) * 0.14f;
        d.lonV *= 0.62f;
        d.lonG += d.lonV;
        // v0.43.84 카메라용 차체 기울기: 절반만, 0.4초쯤 걸러서 (언덕 턱마다 출렁이는 스프링을 화면에 안 옮김)
        d.camPO = d.camP;
        d.camRO = d.camR;
        var su = car.susp();
        float tp = su != null ? -su.pitch(1f) * 0.5f : 0f, tr = su != null ? -su.roll(1f) * 0.5f : 0f;
        d.camP += (Mth.clamp(tp, -8f, 8f) - d.camP) * 0.12f;
        d.camR += (Mth.clamp(tr, -4f, 4f) - d.camR) * 0.12f;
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
        VertexConsumer sv = CarShaders.buffer(buffers);
        VehicleModels.part(ps, sv, L.steerModel(), 2f, light);
        // 변속 패들 (경첩: 림 뒤 좌우) — 기어 바뀌는 순간 운전자 쪽으로 딸깍 당겨짐
        for (int sd = -1; sd <= 1; sd += 2) {
            int tt = sd > 0 ? d.paddleUp : d.paddleDown;
            float pull = tt > 0 ? Mth.sin(Mth.PI * (5 - tt + pt) / 5f) : 0f;
            ps.pushPose();
            ps.translate(sd * 0.95f / 8f, 0.35f / 8f, -0.5f / 8f);
            ps.mulPose(Axis.YP.rotationDegrees(sd * 14f * pull));
            VehicleModels.part(ps, sv, sd > 0 ? L.paddleR() : L.paddleL(), 2f, light);
            ps.popPose();
        }
        leds(d, pt, ps, buffers);
        ps.popPose();
        // 손 (1인칭 운전자): 여기선 틀만 기억해 두고, 세상을 다 그린 뒤 깊이를 지우고 바닐라 1인칭 손처럼 위에 그림 (drawPendingHands)
        if (me) {
            pendingPose = new Matrix4f(ps.last().pose());
            pendingNormal = new Matrix3f(ps.last().normal());
            pendingCar = car;
            pendingLayout = L;
            pendingWheel = wheelDeg;
            pendingLight = light;
            pendingPt = pt;
        }
        // 계기판 · 화면 (가까이 있을 때만)
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(car.position()) < 100) {
            gauges(L, d, pt, ps, buffers);
            screen(car, L, d, pt, ps, buffers);
            button(L, d, pt, ps, buffers);
        }
    }

    /** 운전대 위 회전 표시등 10개 (초록 4 · 빨강 3 · 파랑 3), 한계 회전이면 전부 깜빡. 시동 걸 때 한 번 훑고 지나감 */
    static void leds(Drive d, float pt, PoseStack ps, MultiBufferSource buffers) {
        if (d.ign == 0) return;
        ps.pushPose();
        ps.scale(1 / 8f, 1 / 8f, 1 / 8f);              // 운전대 좌표 (가운데 0, 모델 단위)
        var p = ps.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GAUGES));
        float rpm = Mth.lerp(pt, d.rpmO, d.rpm);
        int lit = Mth.clamp((int) ((rpm - 4200f) / 2600f * 10f), 0, 10);
        boolean flash = rpm > 6600f && (d.rpm > 0) && ((int) (Minecraft.getInstance().level.getGameTime() / 2) % 2 == 0);
        if (d.ign == 1) lit = Mth.clamp((int) ((d.crankT + pt) / 2f), 0, 10);
        int[] cols = {0x30E050, 0x30E050, 0x30E050, 0x30E050, 0xF03028, 0xF03028, 0xF03028, 0x3070FF, 0x3070FF, 0x3070FF};
        for (int i = 0; i < 10; i++) {
            float x = -0.45f + i * 0.1f;
            boolean on = flash ? true : i < lit;
            int col = flash ? 0x3070FF : cols[i];
            int r = on ? (col >> 16) & 255 : 22, g = on ? (col >> 8) & 255 : 22, b = on ? col & 255 : 26;
            quad(vc, p, x - 0.036f, 0.555f, x + 0.036f, 0.645f, 0.27f, 0.5f, 262f / 272f, 0.51f, 270f / 272f, r, g, b, 255);
        }
        ps.popPose();
    }

    static void units(PoseStack ps, float[] p) {
        ps.translate((p[0] - 8f) / 8f, p[1] / 8f, (p[2] - 8f) / 8f);
    }

    public static int handFrames;
    static Matrix4f pendingPose;
    static Matrix3f pendingNormal;
    static CarEntity pendingCar;
    static Layout pendingLayout;
    static float pendingWheel, pendingPt;
    static int pendingLight;

    /**
     * 세상을 다 그린 뒤 (RenderLevelStageEvent AFTER_LEVEL): 깊이를 지우고 두 팔을 그림.
     * 바닐라 1인칭 손과 같은 방식이라 팔이 차 안 내장재에 파묻히지 않고, 어깨를 화면 아래 모서리 밖에 둘 수 있음.
     */
    public static void drawPendingHands(Matrix4f modelView) {
        if (pendingPose == null) return;
        var mc = Minecraft.getInstance();
        try {
            if (pendingCar.isRemoved() || mc.player == null || mc.player.getVehicle() != pendingCar || !mc.options.getCameraType().isFirstPerson()) return;
            var mv = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
            mv.pushMatrix();
            mv.set(modelView);
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            com.mojang.blaze3d.platform.Lighting.setupLevel();
            PoseStack ps = new PoseStack();
            ps.last().pose().set(pendingPose);
            ps.last().normal().set(pendingNormal);
            var buffers = mc.renderBuffers().bufferSource();
            hands(pendingCar, pendingLayout, pendingWheel, pendingPt, ps, buffers, pendingLight);
            buffers.endBatch();
            mv.popMatrix();
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        } finally {
            pendingPose = null;
        }
    }

    // ── 팔 (v0.43.79): 어깨 → 팔꿈치 → 손목 (두 마디 IK) + 림을 감싼 주먹 · 엄지, 시동 누를 땐 검지를 펴서 누름 ──
    // 마크 팔 그대로: 폭 4px (슬림 3px) · 깊이 4px · 길이 12px = 윗팔 6px + 아랫팔 6px (끝 4px 가 손). 굵기만 0.85배
    static final float PX = 1f / 16f, THICK = 0.85f;
    static final float L_UPPER = 6f * PX, L_FORE = 6f * PX;
    static final float HAND_IN = 1.3f * PX;            // 림이 손 (팔 끝) 안쪽 2px 쯤을 지나게 → 쥔 모양
    public static final int PRESS_T = 20, PRESS_REACH = 8, PRESS_CONTACT = 9;

    /** 내 두 팔 (어깨 → 팔꿈치 → 손). 운전대와 같이 돌고 (±150°), 시동 때는 왼손이 버튼을 손끝으로 꾹 누름 */
    static void hands(CarEntity car, Layout L, float wheelDeg, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        AbstractClientPlayer pl = mc.player;
        float yaw = Mth.rotLerp(pt, car.yRotO, car.getYRot());
        var cam = mc.gameRenderer.getMainCamera().getPosition();
        double ex = cam.x - Mth.lerp(pt, car.xo, car.getX()), ey = cam.y - Mth.lerp(pt, car.yo, car.getY()), ez = cam.z - Mth.lerp(pt, car.zo, car.getZ());
        var susp = car.susp();
        if (susp != null) ey -= susp.bodyY(pt) - Mth.lerp(pt, car.yo, car.getY());
        float a = (180f - yaw) * Mth.DEG_TO_RAD;
        float cs = Mth.cos(a), sn = Mth.sin(a);
        Vector3f eye = new Vector3f((float) (ex * cs - ez * sn), (float) ey, (float) (ex * sn + ez * cs));
        Vector3f c = new Vector3f((L.steer()[0] - 8f) / 8f, L.steer()[1] / 8f, (L.steer()[2] - 8f) / 8f);
        float tilt = L.tilt() * Mth.DEG_TO_RAD;
        float handDeg = Mth.clamp(wheelDeg, -65f, 65f);          // 이보다 더 돌리면 손은 그대로 두고 림만 미끄러짐 (팔이 화면 가운데를 가로지르거나 엇갈리지 않게)
        boolean slim = "slim".equals(pl.getSkin().model().id());
        Vector3f axis = new Vector3f(0, 0, 1).rotateX(tilt);                       // 운전대 축 (운전자 쪽)
        Drive d = drive(car);
        float tp = Mth.lerp(pt, d.pressTO, d.pressT);
        Vector3f btn = L.button() == null ? null : new Vector3f((L.button()[0] - 8f) / 8f, L.button()[1] / 8f, (L.button()[2] - 8f) / 8f);
        ResourceLocation skinTex = pl.getSkin().texture();
        float w = (slim ? 3f : 4f) * PX * THICK * 0.5f, dpt = 4f * PX * THICK * 0.5f;     // 반 폭 · 반 깊이
        for (int side = -1; side <= 1; side += 2) {
            boolean right = side > 0;
            // 손이 따라가는 각도: 위로 올라가는 손은 ~45° 까지, 아래로 내려가는 손은 ~25° 까지 (부드러운 한계, 그 뒤론 림만 미끄러짐)
            float down = right ? wheelDeg : -wheelDeg;                               // + 면 이 손이 아래로 감
            float lim = down > 0 ? 25f : 45f;
            float follow = lim * (float) Math.tanh(down / lim);
            float phi = ((right ? -4f : 184f) - (right ? follow : -follow)) * Mth.DEG_TO_RAD;
            Vector3f grip = new Vector3f(rimR(L) * Mth.cos(phi), rimY(L, phi), 0).rotateX(tilt).add(c);
            Vector3f target = new Vector3f(grip);
            float jab = 0f;
            if (!right && btn != null && tp > 0) {                                   // 왼손: 들어 올림 → 버튼 → 꾹 → 돌아옴
                float u = PRESS_T - tp;
                float travel, push;
                if (u < PRESS_REACH) { travel = easeInOut(u / PRESS_REACH); push = 0; }
                else if (u < PRESS_REACH + 3f) { travel = 1; push = Mth.sin(Mth.PI * Math.min(1f, (u - PRESS_REACH) / 3f)); }
                else { travel = easeInOut(1f - (u - PRESS_REACH - 3f) / (PRESS_T - PRESS_REACH - 3f)); push = 0; }
                Vector3f contact = new Vector3f(btn).add(0, 0.005f, 0.035f - push * 0.03f);  // 주먹 앞 (손가락 마디) 이 닿는 곳
                Vector3f p1 = new Vector3f(grip).add(new Vector3f(axis).mul(0.14f)).add(0, 0.06f, 0);
                Vector3f p2 = new Vector3f(contact).add(0.02f, 0.06f, 0.16f);
                target = bezier(grip, p1, p2, contact, travel);
                jab = travel;
            }
            // 팔꿈치: 화면 아래 모서리 밖 (손이 움직이면 조금 따라감). 화면엔 아랫팔과 손만 보임 (레이싱 게임 1인칭처럼)
            Vector3f restGrip = new Vector3f(rimR(L) * Mth.cos(((right ? -4f : 184f)) * Mth.DEG_TO_RAD), rimY(L, (right ? -4f : 184f) * Mth.DEG_TO_RAD), 0).rotateX(tilt).add(c);
            Vector3f elbow = new Vector3f(eye).add(side * 0.34f, -0.52f, -0.06f).add(new Vector3f(target).sub(restGrip).mul(0.45f));
            Vector3f fd = new Vector3f(target).sub(elbow).normalize();              // 아랫팔 방향
            Vector3f back = new Vector3f(0, 1, 0).add(new Vector3f(axis).mul(0.6f));             // 손등 · 팔등이 위·운전자 쪽
            var pose = ps.last();
            VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(skinTex));
            ArmUV uv = ArmUV.of(right, slim);
            float fw = (slim ? 3f : 4f) * PX * 0.5f * 0.55f, fdp = 4f * PX * 0.5f * 0.55f;        // 아랫팔 반 굵기 (마크 팔의 0.55배)
            // 손: 아랫팔에서 그대로 이어지고 (조금 넓고 두툼), 림이 손 끝 안쪽을 지나감 → 쥔 모양
            Vector3f handEnd = new Vector3f(target).add(new Vector3f(fd).mul(HAND_IN * (1f - jab)));
            Vector3f wrist = new Vector3f(handEnd).sub(new Vector3f(fd).mul(0.075f));
            limb(solid, pose, light, elbow, wrist, fw, fdp, uv, right, 3f, 9.5f, back, 0f, 0f);
            limb(solid, pose, light, new Vector3f(wrist).sub(new Vector3f(fd).mul(0.01f)), handEnd, fw * 1.2f, fdp * 1.25f, uv, right, 9.5f, 12f, back, 0f, 0f);
            Vector3f zA = new Vector3f(back).sub(new Vector3f(fd).mul(back.dot(fd))).normalize();   // 손등 쪽
            Vector3f xA = new Vector3f(fd).cross(zA).normalize();
            float out = right ? -1f : 1f;                                            // 엄지 쪽 (몸 안쪽)
            if (jab >= 0.35f) {
                // 누를 땐 주먹 앞 손가락 마디로 꾹
                Vector3f knuckle = new Vector3f(handEnd).add(new Vector3f(fd).mul(0.01f)).sub(new Vector3f(zA).mul(fdp * 0.3f));
                box(solid, pose, light, knuckle, xA, fd, zA, fw * 1.15f, 0.012f, fdp * 0.85f, uv, right, 10.5f, 12f, true);
            }
            if (pl.isModelPartShown(right ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE)) {
                VertexConsumer tr = buffers.getBuffer(RenderType.entityTranslucent(skinTex));
                float inf = 0.12f * PX;
                limb(tr, ps.last(), light, elbow, wrist, fw + inf, fdp + inf, ArmUV.sleeve(right, slim), right, 3f, 9.5f, back, 0f, 0f);
            }
            segA[right ? 1 : 0] = new Vector3f(elbow);
            segB[right ? 1 : 0] = new Vector3f(handEnd);
            handFrames++;
        }
        // 자동 검사: 두 아랫팔 (선분) 사이 최소 거리 - 굵기 합 → 음수면 겹침
        if (segA[0] != null && segA[1] != null) {
            float gap = segDist(segA[0], segB[0], segA[1], segB[1]) - 2 * (4f * PX * 0.5f * 0.55f * 1.15f);
            minArmGap = Math.min(minArmGap, gap);
        }
    }

    public static float minArmGap = 99f;
    static final Vector3f[] segA = new Vector3f[2], segB = new Vector3f[2];

    /** 두 선분 사이 최소 거리 (표본으로 근사, 검사용) */
    static float segDist(Vector3f a0, Vector3f a1, Vector3f b0, Vector3f b1) {
        float best = Float.MAX_VALUE;
        for (int i = 0; i <= 20; i++) {
            Vector3f p = new Vector3f(a0).lerp(a1, i / 20f);
            for (int j = 0; j <= 20; j++) best = Math.min(best, p.distance(new Vector3f(b0).lerp(b1, j / 20f)));
        }
        return best;
    }

    static float easeInOut(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    /**
     * 팔 마디: a (위쪽 관절) → b. 상자 길이 = |ab| + 이음새 겹침, 텍스처는 팔 칸의 r0..r1 줄 (마크 팔 그대로).
     * back = 팔 등 (텍스처 남쪽 면) 이 대략 향할 방향
     */
    static void limb(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f a, Vector3f b, float hw, float hd, ArmUV uv, boolean right,
                     float r0, float r1, Vector3f back, float overlap, float inflate) {
        Vector3f dir = new Vector3f(b).sub(a);
        float len = dir.length();
        if (len < 1e-4f) return;
        dir.normalize();
        Vector3f zA = new Vector3f(back).sub(new Vector3f(dir).mul(back.dot(dir)));
        if (zA.lengthSquared() < 1e-6f) zA.set(0, 1, 0);
        zA.normalize();
        Vector3f xA = new Vector3f(dir).cross(zA).normalize();
        // a 쪽은 관절이라 반 깊이만큼 위로 겹치고, b 쪽 끝은 정확히 b (손끝)
        Vector3f c = new Vector3f(a).add(b).mul(0.5f).sub(new Vector3f(dir).mul(overlap * 0.5f));
        box(vc, pose, light, c, xA, dir, zA, hw, len * 0.5f + overlap * 0.5f + inflate * 0.5f, hd, uv, right, r0, r1, true);
    }

    /** 림 모양 (tools/meshbody.py rim_xy 와 같음): 반지름 · D 형 아래 납작 */
    static float rimR(Layout L) {
        return L.radius() / 8f;
    }

    static float rimY(Layout L, float th) {
        float R = L.radius();
        float y = R * Mth.sin(th), flat = -0.8f * R;
        if (y < flat + 0.25f) {
            float t = smoothstep(flat + 0.25f, flat - 0.35f, y);
            y = y * (1 - t) + flat * t;
        }
        return y / 8f;
    }

    static float smoothstep(float e0, float e1, float x) {
        float t = Mth.clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    static Vector3f bezier(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, float t) {
        float u = 1 - t;
        return new Vector3f(p0).mul(u * u * u).add(new Vector3f(p1).mul(3 * u * u * t)).add(new Vector3f(p2).mul(3 * u * t * t)).add(new Vector3f(p3).mul(t * t * t));
    }

    /** 두 마디 IK: 어깨 s, 손목 w, 길이 l1 · l2, 팔꿈치가 향할 쪽 pole */
    static Vector3f ik(Vector3f s, Vector3f w, float l1, float l2, Vector3f pole) {
        Vector3f sw = new Vector3f(w).sub(s);
        float dd = Math.min(sw.length(), l1 + l2 - 0.002f);
        sw.normalize();
        float a = (l1 * l1 - l2 * l2 + dd * dd) / (2 * dd);
        float h = (float) Math.sqrt(Math.max(0, l1 * l1 - a * a));
        Vector3f p = new Vector3f(pole).sub(new Vector3f(sw).mul(pole.dot(sw)));
        if (p.lengthSquared() < 1e-6f) p.set(0, -1, 0);
        p.normalize();
        return new Vector3f(s).add(new Vector3f(sw).mul(a)).add(p.mul(h));
    }

    /** 피부 텍스처의 팔 자리 (64x64): 상자 펼침 (u, v) · 너비 w · 깊이 4 · 높이 12 */
    record ArmUV(float u, float v, float w) {
        static ArmUV of(boolean right, boolean slim) {
            return right ? new ArmUV(40, 16, slim ? 3 : 4) : new ArmUV(32, 48, slim ? 3 : 4);
        }

        static ArmUV sleeve(boolean right, boolean slim) {
            return right ? new ArmUV(40, 32, slim ? 3 : 4) : new ArmUV(48, 48, slim ? 3 : 4);
        }
    }

    /** 팔 마디: a → b 원기둥 대신 상자, 위쪽 면이 하늘을 보게 */
    static void segment(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f a, Vector3f b, float ha, float hb, boolean right, ArmUV uv, float r0, float r1, boolean x, boolean y) {
        Vector3f dir = new Vector3f(b).sub(a);
        float len = dir.length();
        if (len < 1e-4f) return;
        dir.normalize();
        Vector3f up = new Vector3f(0, 1, 0);
        Vector3f zA = new Vector3f(up).sub(new Vector3f(dir).mul(up.dot(dir)));
        if (zA.lengthSquared() < 1e-6f) zA.set(0, 0, 1);
        zA.normalize();
        Vector3f xA = new Vector3f(dir).cross(zA).normalize();
        Vector3f c = new Vector3f(a).add(b).mul(0.5f);
        float h = (ha + hb) * 0.5f;
        box(vc, pose, light, c, xA, dir, zA, h, len * 0.5f + h * 0.35f, h, uv, right, r0, r1, false);
    }

    /**
     * 상자 (가운데 c, 축 ax · ay · az, 반 크기). ay = 팔 길이 방향 (어깨 → 손), az = 위, ax = 옆.
     * 피부 자리: 옆면은 팔 텍스처의 r0..r1 줄, 끝면은 어깨 위 / 손바닥 자리. 바깥 옆면 = 오른팔이면 서쪽 칸.
     */
    static void box(VertexConsumer vc, PoseStack.Pose pose, int light, Vector3f c, Vector3f ax, Vector3f ay, Vector3f az, float hx, float hy, float hz,
                    ArmUV uv, boolean right, float r0, float r1, boolean handEnd) {
        float u = uv.u(), v = uv.v(), w = uv.w(), dd = 4f;
        float[] west = {u, v + dd + r0, u + dd, v + dd + r1};
        float[] north = {u + dd, v + dd + r0, u + dd + w, v + dd + r1};
        float[] east = {u + dd + w, v + dd + r0, u + 2 * dd + w, v + dd + r1};
        float[] south = {u + 2 * dd + w, v + dd + r0, u + 2 * dd + 2 * w, v + dd + r1};
        float[] top = {u + dd, v, u + dd + w, v + dd};                  // 어깨 쪽 끝
        float[] bottom = {u + dd + w, v, u + dd + 2 * w, v + dd};       // 손 쪽 끝 (손바닥)
        // +ax 면: 오른팔은 안쪽(동쪽) 왼팔은 바깥(동쪽) → 둘 다 동쪽 칸을 +x 쪽에 (몸체 기준 대칭은 거울 효과로 충분)
        float[][] faces = {
                right ? east : west, right ? west : east,     // +ax, -ax
                handEnd ? bottom : bottom, top,                // +ay (손 쪽), -ay (어깨 쪽)
                south, north};                                 // +az (위 = 팔 뒤쪽), -az (아래 = 팔 앞쪽)
        Vector3f[] axes = {ax, ay, az};
        float[] h = {hx, hy, hz};
        for (int f = 0; f < 6; f++) {
            int k = f / 2;
            float sg = (f % 2 == 0) ? 1f : -1f;
            Vector3f n = new Vector3f(axes[k]).mul(sg);
            // 면의 두 방향: 옆면이면 (가로, 팔 길이), 끝면이면 (x, z)
            Vector3f e1, e2;
            float h1, h2;
            if (k == 1) { e1 = ax; h1 = hx; e2 = az; h2 = hz; }
            else if (k == 0) { e1 = az; h1 = hz; e2 = ay; h2 = hy; }
            else { e1 = ax; h1 = hx; e2 = ay; h2 = hy; }
            Vector3f cen = new Vector3f(c).add(new Vector3f(n).mul(h[k]));
            Vector3f[] q = {
                    new Vector3f(cen).sub(new Vector3f(e1).mul(h1)).sub(new Vector3f(e2).mul(h2)),
                    new Vector3f(cen).add(new Vector3f(e1).mul(h1)).sub(new Vector3f(e2).mul(h2)),
                    new Vector3f(cen).add(new Vector3f(e1).mul(h1)).add(new Vector3f(e2).mul(h2)),
                    new Vector3f(cen).sub(new Vector3f(e1).mul(h1)).add(new Vector3f(e2).mul(h2))};
            float[] r = faces[f];
            float U0 = r[0] / 64f, V0 = r[1] / 64f, U1 = r[2] / 64f, V1 = r[3] / 64f;
            // 옆면: e2 (팔 길이) 가 +일수록 손 쪽 = 텍스처 아래 (V1)
            float[][] uvq = {{U0, V0}, {U1, V0}, {U1, V1}, {U0, V1}};
            if (k != 1) uvq = new float[][]{{U0, V0}, {U1, V0}, {U1, V1}, {U0, V1}};
            Vector3f cr = new Vector3f(q[1]).sub(q[0]).cross(new Vector3f(q[2]).sub(q[0]));
            int[] order = cr.dot(n) >= 0 ? new int[]{0, 1, 2, 3} : new int[]{0, 3, 2, 1};
            for (int i : order)
                vc.addVertex(pose, q[i].x, q[i].y, q[i].z).setColor(255, 255, 255, 255).setUv(uvq[i][0], uvq[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
        }
    }

    static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3 - 2 * x);
    }

    /** 누르기 곡선 (손이 림에서 떨어진 정도 0..1) — 카메라 · 바닥 판정용 */
    static float pressCurve(float t) {
        float u = PRESS_T - t;
        if (t <= 0) return 0;
        if (u < PRESS_REACH) return smooth(u / PRESS_REACH);
        if (u < PRESS_REACH + 2.5f) return 1f;
        return smooth(1f - (u - PRESS_REACH - 2.5f) / (PRESS_T - PRESS_REACH - 2.5f));
    }

    /** 버튼이 눌려 들어간 정도 (검지가 닿아 있는 동안) */
    static float buttonDepth(float t) {
        float u = PRESS_T - t;
        if (t <= 0 || u < PRESS_REACH) return 0f;
        if (u < PRESS_REACH + 2.5f) return smooth((u - PRESS_REACH) / 1.2f);
        return Math.max(0f, 1f - (u - PRESS_REACH - 2.5f) / 1.5f);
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
