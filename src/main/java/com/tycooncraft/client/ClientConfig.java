package com.tycooncraft.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * v0.43.85 클라이언트 설정 (config/tycooncraft-client.toml, 게임 안: 모드 → TycoonCraft → 설정).
 */
public final class ClientConfig {
    public static final ModConfigSpec SPEC;
    /** 차 안 1인칭 화면 흔들림 세기 (%): 차체 기울기 · 선회/가감속 머리 쏠림 · 노면 진동 · 시동 떨림 */
    public static final ModConfigSpec.IntValue CAR_CAMERA_MOTION;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CAR_CAMERA_MOTION = b
                .comment("In-car first-person camera motion strength in percent (body tilt, head sway in turns/acceleration, road vibration, engine start shake). 0 = off.",
                        "차 안 1인칭 화면 흔들림 세기 (%). 0 = 끔")
                .translation("tycooncraft.configuration.carCameraMotion")
                .defineInRange("carCameraMotion", 100, 0, 100);
        SPEC = b.build();
    }

    /** 0..1 (설정을 아직 못 읽었으면 기본 1) */
    public static float carCameraMotion() {
        try {
            return SPEC.isLoaded() ? CAR_CAMERA_MOTION.get() / 100f : 1f;
        } catch (Exception e) {
            return 1f;
        }
    }

    private ClientConfig() {}
}
