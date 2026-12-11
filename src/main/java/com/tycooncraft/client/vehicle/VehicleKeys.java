package com.tycooncraft.client.vehicle;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.network.HornPayload;
import com.tycooncraft.vehicle.CarEntity;
import com.tycooncraft.vehicle.LocomotiveEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import com.tycooncraft.vehicle.HelicopterEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** 운전 중 스페이스: 자동차 경적 / 기관차 기적, 3인칭 카메라 거리 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class VehicleKeys {
    /** 시동 버튼: 서버에 알리고, 1인칭이면 오른손이 버튼을 누르는 동작 */
    public static void ignitionPressed(com.tycooncraft.vehicle.VehicleEntity ve) {
        if (ve instanceof CarEntity car && CarCockpit.pressButton(car)) return;   // 손이 버튼에 닿을 때 보냄
        PacketDistributor.sendToServer(com.tycooncraft.network.IgnitionPayload.INSTANCE);
    }

    private static boolean wasDown;
    private static int cooldown;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (cooldown > 0) cooldown--;
        while (VehicleKeyBinds.CAM_TILT.consumeClick()) {
            setTilt(!tilt());
            if (mc.player != null) mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable(tilt() ? "message.tycooncraft.vehicle_tilt.on" : "message.tycooncraft.vehicle_tilt.off"), true);
        }
        if (mc.player == null || mc.screen != null) {
            wasDown = false;
            return;
        }
        while (VehicleKeyBinds.IGNITION.consumeClick())   // v0.43.77 X: 시동
            if (mc.player.getVehicle() instanceof com.tycooncraft.vehicle.VehicleEntity ve && ve.usesIgnition()) ignitionPressed(ve);
        while (VehicleKeyBinds.CAR_SKIN.consumeClick())   // v0.43.71 H: 다음 스킨
            if (mc.player.getVehicle() instanceof CarEntity) PacketDistributor.sendToServer(com.tycooncraft.network.CarSkinPayload.INSTANCE);
        Entity v = mc.player.getVehicle();
        boolean horn = v instanceof CarEntity || v instanceof LocomotiveEntity;
        boolean down = horn && mc.options.keyJump.isDown();
        if (down && !wasDown && cooldown == 0) {
            PacketDistributor.sendToServer(HornPayload.INSTANCE);
            cooldown = v instanceof LocomotiveEntity ? 40 : 14;
        }
        wasDown = down;
        // 전투기 기관포: 좌클릭을 누르고 있는 동안 계속
        if (v instanceof com.tycooncraft.vehicle.JetEntity jet && jet.getControllingPassenger() == mc.player && mc.options.keyAttack.isDown()
                && mc.player.tickCount % 3 == 0) {
            com.tycooncraft.vehicle.VehicleHooks.client.sendAction(jet, com.tycooncraft.vehicle.VehicleEntity.ACTION_FIRE);
        }
    }

    /** 전차·전투기에 타면 클릭 = 무기 (좌클릭 주포/기관포, 우클릭 미사일) */
    @SubscribeEvent
    public static void onClick(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Entity v = mc.player.getVehicle();
        boolean tank = v instanceof com.tycooncraft.vehicle.TankEntity, jet = v instanceof com.tycooncraft.vehicle.JetEntity;
        if (!tank && !jet || mc.player != ((com.tycooncraft.vehicle.VehicleEntity) v).getControllingPassenger()) return;
        if (event.isPickBlock()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack()) com.tycooncraft.vehicle.VehicleHooks.client.sendAction(v, com.tycooncraft.vehicle.VehicleEntity.ACTION_FIRE);
        else if (event.isUseItem() && jet) com.tycooncraft.vehicle.VehicleHooks.client.sendAction(v, com.tycooncraft.vehicle.VehicleEntity.ACTION_FIRE2);
    }

    /** 3인칭 카메라를 탈것 크기에 맞게 멀리 (기본 4칸이면 헬기 동체 안에 박힘) */
    @SubscribeEvent
    public static void cameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Entity v = mc.player.getVehicle();
        if (v instanceof HelicopterEntity) event.setDistance(Math.max(event.getDistance(), 12f));
        else if (v instanceof LocomotiveEntity) event.setDistance(Math.max(event.getDistance(), 8f));
        else if (v instanceof com.tycooncraft.vehicle.TruckEntity) event.setDistance(Math.max(event.getDistance(), 10f));   // v0.43.50 화물차는 길어서 더 뒤로
        else if (v instanceof com.tycooncraft.vehicle.PassengerCar pc && pc.getBbHeight() > 2f) event.setDistance(Math.max(event.getDistance(), 8f));
        else if (v instanceof CarEntity) event.setDistance(Math.max(event.getDistance(), 7f));
        else if (v instanceof com.tycooncraft.vehicle.TankEntity) event.setDistance(Math.max(event.getDistance(), 10f));
        else if (v instanceof com.tycooncraft.vehicle.JetEntity) event.setDistance(Math.max(event.getDistance(), 15f * com.tycooncraft.vehicle.JetEntity.S));
    }

    /** v0.38.3 전투기 배럴 롤: 시점도 기체와 같이 한 바퀴 돎 */
    public static float lastCamRoll;

    @SubscribeEvent
    public static void jetCameraRoll(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof com.tycooncraft.vehicle.JetEntity j) || !j.rolling()) return;
        float r = j.barrelRoll((float) event.getPartialTick());
        lastCamRoll = r;
        event.setRoll(event.getRoll() + r);
    }

    // ── v0.43.51 1인칭 탑승 시점: 차체 기울기의 절반 + 턱 충격 흔들림 ──
    private static Boolean tilt;
    private static final java.nio.file.Path TILT_FILE = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("tycooncraft-client.properties");
    public static float lastTiltPitch, lastTiltRoll;

    public static boolean tilt() {
        if (tilt == null) {
            tilt = true;
            try {
                if (java.nio.file.Files.exists(TILT_FILE))
                    tilt = !java.nio.file.Files.readString(TILT_FILE).contains("vehicleCameraTilt=false");
            } catch (Exception ignored) {
            }
        }
        return tilt;
    }

    public static void setTilt(boolean on) {
        tilt = on;
        try {
            java.nio.file.Files.writeString(TILT_FILE, "vehicleCameraTilt=" + on + "\n");
        } catch (Exception ignored) {
        }
    }

    @SubscribeEvent
    public static void groundTilt(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) return;
        if (!(mc.player.getVehicle() instanceof com.tycooncraft.vehicle.VehicleEntity v) || v.susp() == null || !tilt()) return;
        var s = v.susp();
        float pt = (float) event.getPartialTick();
        float vp = s.pitch(pt), vr = s.roll(pt);
        // 내가 보는 방향과 차 방향의 차이만큼 피치·롤을 나눠 받음 (옆을 보면 차의 앞뒤 기울기가 화면에선 좌우 기울기)
        double d = Math.toRadians(net.minecraft.util.Mth.wrapDegrees(mc.player.getViewYRot(pt) - v.getViewYRot(pt)));
        // 머리는 차체와 한 몸: 기울기를 그대로 받아야 계기판이 제자리에 있고 바깥 지평선이 기욺 (절반만 받으면 오르막에서 대시보드가 시야를 가림)
        float camPitch = (float) (vp * Math.cos(d) + vr * Math.sin(d));
        float camRoll = (float) (vr * Math.cos(d) - vp * Math.sin(d));
        float j = s.jolt(pt);
        float t = (mc.player.tickCount + pt);
        camPitch += j * 1.2f * net.minecraft.util.Mth.sin(t * 2.1f);
        camRoll += j * 0.9f * net.minecraft.util.Mth.sin(t * 1.7f + 1f);
        lastTiltPitch = camPitch;
        lastTiltRoll = camRoll;
        event.setPitch(event.getPitch() - camPitch);   // 앞이 들리면 하늘 쪽 (마크 피치는 위가 -)
        event.setRoll(event.getRoll() - camRoll);   // 오른쪽이 들리면 시점은 왼쪽으로 기욺
    }

    private VehicleKeys() {}
}
