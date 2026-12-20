package com.tycooncraft.client.vehicle;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.vehicle.CarEntity;
import com.tycooncraft.vehicle.CarSkinDefs;
import net.minecraft.client.resources.model.ModelResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 승용차 모양 표: 스킨 id → 모양 (차체 · 바퀴 · 바퀴 위치 · 보호구). 어떤 스킨이 어느 차종에 몇 번인지는 CarSkinDefs.
 * 모델: tools/carmodels.py (기본 신차) · tools/carskins.py (v0.43.71 고급 스킨)
 */
public final class CarSkins {
    /** @param wheels 바퀴 중심 (1/32 블록, 앞 = -Z), 순서: +x 앞, -x 앞, +x 뒤, -x 뒤 · @param kitShift 보호구 모델이 뒤로 밀린 양(모델 단위) */
    public record Skin(String name, ModelResourceLocation body, ModelResourceLocation wheel, float[][] wheels,
                       ModelResourceLocation spikes, ModelResourceLocation plates, ModelResourceLocation bullbar, float shadow, float kitShift) {}

    /** 생성기 보호구는 MC 모델 범위(-16) 때문에 뒤로 4단위 밀려 만들어짐 (tools KIT_SHIFT) */
    static final float KIT_SHIFT = 4f;
    public static final List<ModelResourceLocation> MODELS = new ArrayList<>();
    static final Map<String, Skin> BY_ID = new HashMap<>();

    static ModelResourceLocation id(String n) {
        ModelResourceLocation m = ModelResourceLocation.standalone(TycoonCraft.id("vehicle/" + n));
        MODELS.add(m);
        return m;
    }

    /** 모델 단위 바퀴 (+x 쪽 x, y, 앞 z, 뒤 z) → 1/32 블록 */
    static void skin(String name, float wx, float wy, float wzf, float wzr, float shadow) {
        float x = (wx - 8) * 4, y = wy * 4, zf = (wzf - 8) * 4, zr = (wzr - 8) * 4;
        BY_ID.put(name, new Skin(name, id(name + "_body"), id(name + "_wheel"), new float[][]{{x, y, zf}, {-x, y, zf}, {x, y, zr}, {-x, y, zr}},
                id(name + "_kit_spikes"), id(name + "_kit_plates"), id(name + "_kit_bullbar"), shadow, KIT_SHIFT));
    }

    static {
        // 세단 S 기본 (모델은 VehicleModels 에서 이미 등록)
        BY_ID.put("car", new Skin("car", VehicleModels.CAR_BODY, VehicleModels.CAR_WHEEL, new float[][]{{31, 14, -47}, {-31, 14, -47}, {31, 14, 47}, {-31, 14, 47}},
                VehicleModels.CAR_KIT_SPIKES, VehicleModels.CAR_KIT_PLATES, VehicleModels.CAR_KIT_BULLBAR, 1.3f, KIT_SHIFT));
        // 신차 기본 (v0.43.86 세단 S 포함 곡면 메쉬 tools/objcars3.py, 바퀴 위치는 예전 carmodels.py 와 같음)
        skin("mini", 14.65f, 2.9f, -0.6f, 16.4f, 1.1f);
        skin("lux", 16.85f, 3.5f, -5.6f, 22.0f, 1.4f);
        skin("suv", 16.75f, 3.9f, -4.0f, 20.2f, 1.4f);
        skin("pickup", 16.75f, 3.9f, -5.6f, 23.2f, 1.4f);
        // v0.43.71 세단 모양 스킨 (tools/carskins.py 의 바퀴 위치)
        skin("mini_cross", 14.75f, 3.3f, -2.2f, 18.0f, 1.2f);
        skin("car_wagon", 15.2f, 3.35f, -3.75f, 19.75f, 1.35f);
        skin("lux_sport", 16.75f, 3.5f, -5.6f, 22.0f, 1.5f);
        skin("lux_wedge", 16.0f, 3.8f, -5.6f, 22.0f, 1.5f);
    }

    /** 이 차가 지금 입은 모양 (CarSkinDefs 의 번호 → 모양). 차종 표가 없으면 차종 id 이름의 기본 모양 */
    public static Skin of(CarEntity car) {
        var defs = CarSkinDefs.of(car.getType());
        int i = car.skin();
        Skin s = i >= 0 && i < defs.size() ? BY_ID.get(defs.get(i).id()) : null;
        if (s == null && !defs.isEmpty()) s = BY_ID.get(defs.get(0).id());
        if (s == null) s = BY_ID.get(net.minecraft.world.entity.EntityType.getKey(car.getType()).getPath());
        return s;
    }

    private CarSkins() {}
}
