package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** 조작 키 (설정 → 조작에서 바꿀 수 있음) */
public final class VehicleKeyBinds {
    public static final String CATEGORY = "key.categories.tycooncraft";
    /** 헬기·드론 하강 (Ctrl 도 됨) */
    public static final KeyMapping DESCEND = new KeyMapping("key.tycooncraft.descend", IN_VEHICLE(), InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    /** v0.43.51 1인칭 탑승 시점 기울기 켜기/끄기 (기본 키 없음, 설정 → 조작에서 지정) */
    public static final KeyMapping CAM_TILT = new KeyMapping("key.tycooncraft.vehicle_tilt", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), CATEGORY);

    /** v0.43.71 승용차 스킨 바꾸기 (타고 있을 때 H) */
    /** v0.43.77 시동 (X) */
    public static final KeyMapping IGNITION = new KeyMapping("key.tycooncraft.ignition", IN_VEHICLE(), InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);
    public static final KeyMapping CAR_SKIN = new KeyMapping("key.tycooncraft.car_skin", IN_VEHICLE(), InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    /** 탈것에 타고 있을 때만 (총 파츠 Z 와 같은 키여도 충돌 아님) */
    private static net.neoforged.neoforge.client.settings.IKeyConflictContext IN_VEHICLE() {
        return new net.neoforged.neoforge.client.settings.IKeyConflictContext() {
            @Override
            public boolean isActive() {
                var p = net.minecraft.client.Minecraft.getInstance().player;
                return net.minecraft.client.Minecraft.getInstance().screen == null && p != null && p.getVehicle() != null;
            }

            @Override
            public boolean conflicts(net.neoforged.neoforge.client.settings.IKeyConflictContext other) {
                return other == this;
            }
        };
    }

    private VehicleKeyBinds() {}
}
