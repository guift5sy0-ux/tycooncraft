package com.tycooncraft.client.vehicle;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.vehicle.CarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * v0.43.76 차 안 1인칭 움직임: 차체가 서스펜션으로 기우는 만큼 시야도 같이 기울고, 선회 · 가속 · 제동 때 머리가 관성으로 쏠리며,
 * 속도에 따라 노면 진동이 잔잔히 올라온다. 운전대를 잡은 손은 바닐라 손 대신 CarCockpit 이 그림.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class CarCameraFx {
    public static float lastRoll, lastPitch;     // 자동 검사용

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        var mc = Minecraft.getInstance();
        var pl = mc.player;
        if (pl == null || !mc.options.getCameraType().isFirstPerson() || e.getCamera().getEntity() != pl) return;
        if (!(pl.getVehicle() instanceof CarEntity car)) return;
        float pt = (float) e.getPartialTick();
        var d = CarCockpit.drive(car);
        float roll = 0, pitch = 0;
        var s = car.susp();
        if (s != null) {                              // 차체 자세 (카메라는 차에 붙어 있음)
            roll -= s.roll(pt);
            pitch -= s.pitch(pt);
        }
        float lat = Mth.lerp(pt, d.latGO, d.latG), lon = Mth.lerp(pt, d.lonGO, d.lonG);
        roll += Mth.clamp(-lat * 3.2f, -5f, 5f);      // 오른쪽으로 돌면 머리가 왼쪽으로
        pitch += Mth.clamp(-lon * 2.4f, -3f, 3f);     // 가속하면 머리가 뒤로 (위를 봄), 제동하면 앞으로
        float kmh = Mth.lerp(pt, d.kmhO, d.kmh);
        if (car.engineRunning() && car.onGround()) {  // 노면 · 엔진 진동
            float t = (car.tickCount + pt) / 20f;
            float a = 0.03f + Math.min(kmh, 120f) / 120f * 0.16f;
            pitch += a * (Mth.sin(t * 61.3f) * 0.6f + Mth.sin(t * 23.7f + 1.1f) * 0.4f);
            roll += a * 0.7f * Mth.sin(t * 47.9f + 0.4f);
        }
        if (d.ign == 1) {                             // 스타터가 도는 동안 잔떨림
            float t = (car.tickCount + pt);
            pitch += 0.12f * Mth.sin(t * 2.7f);
            roll += 0.08f * Mth.sin(t * 3.3f + 0.5f);
        } else if (d.ign == 2 && d.bootT < 10) {      // 걸리는 순간 차체가 한 번 흔들림
            float k = 1f - (d.bootT + pt) / 10f;
            pitch += 0.6f * k * Mth.sin((d.bootT + pt) * 1.9f);
            roll += 0.35f * k * Mth.sin((d.bootT + pt) * 2.3f + 1f);
        }
        lastRoll = roll;
        lastPitch = pitch;
        e.setRoll(e.getRoll() + roll);
        e.setPitch(Mth.clamp(e.getPitch() + pitch, -90f, 90f));
    }

    @SubscribeEvent
    public static void onLevelStage(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if (e.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL) CarCockpit.drawPendingHands(e.getModelViewMatrix());
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (CarCockpit.hideVanillaHand(e.getHand())) e.setCanceled(true);
    }

    private CarCameraFx() {}
}
