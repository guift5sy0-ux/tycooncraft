package com.tycooncraft.vehicle;

import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Map;

/**
 * v0.43.71 세단 모양 스킨 목록 (서버·클라이언트 공용, 순서 = 스킨 번호, 0번 = 기본 모양).
 * 스킨은 겉모양만 바꾸고 성능은 차종 그대로. 예외: GT 스포츠 (속도 ↑ · 체력 ↓).
 * 모델은 tools/carskins.py, 그리는 표는 client/vehicle/CarSkins.
 */
public final class CarSkinDefs {
    /** @param speed 최고속도 배율 · @param health 체력 배율 · @param seatDy 좌석 높이 보정(블록) */
    public record Def(String id, float speed, float health, float seatDy) {
        public String nameKey() {
            return "skin.tycooncraft.car." + id;
        }
    }

    static final Map<String, List<Def>> BY_TYPE = Map.of(
            "car_mini", List.of(new Def("mini", 1f, 1f, 0f), new Def("mini_cross", 1f, 1f, 0.23f)),
            "car", List.of(new Def("car", 1f, 1f, 0f), new Def("car_wagon", 1f, 1f, -0.095f)),
            "car_lux", List.of(new Def("lux", 1f, 1f, 0f), new Def("lux_sport", 1.15f, 0.7f, -0.14f), new Def("lux_wedge", 1f, 1f, 0.33f)));

    public static final Def NONE = new Def("", 1f, 1f, 0f);

    public static List<Def> of(EntityType<?> type) {
        return BY_TYPE.getOrDefault(EntityType.getKey(type).getPath(), List.of());
    }

    public static int index(EntityType<?> type, String id) {
        List<Def> l = of(type);
        for (int i = 0; i < l.size(); i++) if (l.get(i).id().equals(id)) return i;
        return -1;
    }

    private CarSkinDefs() {}
}
