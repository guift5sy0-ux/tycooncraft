package com.tycooncraft.vehicle;

import com.tycooncraft.registry.ModItems;
import net.minecraft.world.phys.Vec3;

/**
 * v0.43.68 승용차 등급 (권총 = 1 기준 값): 미니 ≈5 · 세단 타이쿤 S ≈10 (기존, 중간) · 프레스티지 ≈22 · SUV ≈16 · 픽업 ≈15
 * 성능: 세단 S = 최고 0.95 · 가속 0.022 · 체력 40 · 연료 18000
 */
public final class CarSpecs {
    private static Vec3[] seats(double x, double y, double zFront, double zBack) {
        return new Vec3[]{new Vec3(-x, y, zFront), new Vec3(x, y, zFront), new Vec3(-x, y, zBack), new Vec3(x, y, zBack)};
    }

    private static float[][] wheels(float x, float zf, float zr) {
        return new float[][]{{x, zf}, {-x, zf}, {x, zr}, {-x, zr}};
    }

    /** 저가형 세단 "타이쿤 미니": 작고 가볍고 잘 돌지만 느리고 약함 */
    public static final PassengerCar.Spec MINI = new PassengerCar.Spec("car_mini", () -> ModItems.CAR_MINI.get(),
            0.80, 0.018, 7.4f, 30f, 14000, 0.8f, seats(0.41, 0.2, 0.0, 0.72), wheels(0.83f, -1.075f, 1.05f), 0.36f,
            24f, 16f, 0.34f, 0.5f, 0.013, 0.14, 0, "hud.tycooncraft.name.car_mini");
    /** 고가형 세단 "타이쿤 프레스티지": 가장 빠르고 부드러움, 트렁크 9칸 */
    public static final PassengerCar.Spec LUX = new PassengerCar.Spec("car_lux", () -> ModItems.CAR_LUX.get(),
            1.15, 0.027, 6.2f, 55f, 24000, 1.0f, seats(0.45, 0.275, -0.14, 0.64), wheels(1.106f, -1.7f, 1.75f), 0.44f,
            20f, 12f, 0.26f, 0.62f, 0.011, 0.10, 9, "hud.tycooncraft.name.car_lux");
    /** SUV "타이쿤 X": 언덕·턱에 강하고 단단함, 트렁크 18칸 */
    public static final PassengerCar.Spec SUV = new PassengerCar.Spec("suv", () -> ModItems.SUV.get(),
            0.95, 0.021, 6.0f, 90f, 26000, 1.15f, seats(0.45, 0.5, -0.19, 0.69), wheels(1.094f, -1.5f, 1.525f), 0.49f,
            26f, 16f, 0.30f, 0.55f, 0.009, 0.06, 18, "hud.tycooncraft.name.suv");
    /** 픽업 "타이쿤 P": 가장 튼튼하고 짐칸 27칸, 대신 둔함 */
    public static final PassengerCar.Spec PICKUP = new PassengerCar.Spec("pickup", () -> ModItems.PICKUP.get(),
            0.90, 0.019, 5.6f, 120f, 26000, 1.2f, seats(0.45, 0.5, -0.49, 0.21), wheels(1.094f, -1.7f, 1.9f), 0.49f,
            22f, 14f, 0.30f, 0.56f, 0.011, 0.08, 27, "hud.tycooncraft.name.pickup");

    private CarSpecs() {}
}
