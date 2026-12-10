package com.tycooncraft.client.vehicle;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.43.68 승용차 모양(스킨) 표: 차종마다 모양 목록, 0번이 기본.
 * 스킨 업데이트 때는 여기에 모양(차체·바퀴·바퀴 위치·보호구)만 더하면 됨 — 성능은 차종 사양(CarSpecs) 그대로.
 * 모델은 tools/carmodels.py 가 만든다 (models/vehicle/<이름>_body · _wheel · _kit_*).
 */
public final class CarSkins {
    /** @param wheels 바퀴 중심 (1/32 블록, 앞 = -Z), 순서는 사양의 바퀴 순서와 같게 (+x 앞, -x 앞, +x 뒤, -x 뒤) */
    public record Skin(String name, ModelResourceLocation body, ModelResourceLocation wheel, float[][] wheels,
                       ModelResourceLocation spikes, ModelResourceLocation plates, ModelResourceLocation bullbar, float shadow) {}

    /** 보호구 모델은 MC 모델 범위(-16) 때문에 뒤로 4단위 밀려 만들어짐 (tools/carmodels.py KIT_SHIFT) */
    static final float KIT_SHIFT = 4f;

    static final Map<EntityType<?>, List<Skin>> SKINS = new HashMap<>();
    public static final List<ModelResourceLocation> MODELS = new ArrayList<>();

    static ModelResourceLocation id(String n) {
        ModelResourceLocation m = ModelResourceLocation.standalone(TycoonCraft.id("vehicle/" + n));
        MODELS.add(m);
        return m;
    }

    /** 모델 단위 바퀴 (+x 쪽 x, y, 앞 z, 뒤 z) → 1/32 블록 */
    static Skin skin(String name, float wx, float wy, float wzf, float wzr, float shadow) {
        float x = (wx - 8) * 4, y = wy * 4, zf = (wzf - 8) * 4, zr = (wzr - 8) * 4;
        return new Skin(name, id(name + "_body"), id(name + "_wheel"), new float[][]{{x, y, zf}, {-x, y, zf}, {x, y, zr}, {-x, y, zr}},
                id(name + "_kit_spikes"), id(name + "_kit_plates"), id(name + "_kit_bullbar"), shadow);
    }

    static {
        // 기본 모양 (tools/carmodels.py SPECS 의 바퀴 위치와 같게)
        MINI = List.of(skin("mini", 14.65f, 2.9f, -0.6f, 16.4f, 1.1f));
        LUX = List.of(skin("lux", 16.85f, 3.5f, -5.6f, 22.0f, 1.4f));
        SUV = List.of(skin("suv", 16.75f, 3.9f, -4.0f, 20.2f, 1.4f));
        PICKUP = List.of(skin("pickup", 16.75f, 3.9f, -5.6f, 23.2f, 1.4f));
    }

    static List<Skin> MINI, LUX, SUV, PICKUP;

    public static Skin of(EntityType<?> type, int skin) {
        if (SKINS.isEmpty()) {
            SKINS.put(ModEntities.CAR_MINI.get(), MINI);
            SKINS.put(ModEntities.CAR_LUX.get(), LUX);
            SKINS.put(ModEntities.SUV.get(), SUV);
            SKINS.put(ModEntities.PICKUP.get(), PICKUP);
        }
        List<Skin> l = SKINS.get(type);
        return l.get(Math.floorMod(skin, l.size()));
    }

    private CarSkins() {}
}
