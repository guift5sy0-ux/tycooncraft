package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;

/**
 * 탈것 부품 모델(models/vehicle/*.json): 블록 모델 형식이라 크기 제한(-16~32)이 있어
 * 작게 만들어 두고 그릴 때 K배 확대한다. 단위: 1 = 1/32 블록.
 */
public final class VehicleModels {
    public static final ModelResourceLocation CAR_BODY = id("car_body");
    public static final ModelResourceLocation CAR_WHEEL = id("car_wheel");
    public static final ModelResourceLocation LOCO_BODY = id("loco_body");
    public static final ModelResourceLocation LOCO_WHEELS = id("loco_wheels");
    public static final ModelResourceLocation HELI_BODY = id("heli_body");
    public static final ModelResourceLocation HELI_ROTOR = id("heli_rotor");
    public static final ModelResourceLocation HELI_TAIL_ROTOR = id("heli_tail_rotor");
    public static final ModelResourceLocation DRONE_BODY = id("drone_body");
    public static final ModelResourceLocation DRONE_PROP = id("drone_prop");
    public static final ModelResourceLocation DRONE2_BODY = id("drone2_body");
    public static final ModelResourceLocation DRONE_PROP2 = id("drone_prop2");
    public static final ModelResourceLocation TANK_HULL = id("tank_hull");
    public static final ModelResourceLocation TANK_WHEEL = id("tank_wheel");
    public static final ModelResourceLocation TANK_TURRET = id("tank_turret");
    public static final ModelResourceLocation TANK_BARREL = id("tank_barrel");
    public static final ModelResourceLocation JET_BODY = id("jet_body");
    public static final ModelResourceLocation ROCKET = id("rocket");
    public static final ModelResourceLocation SHELL = id("shell");
    public static final ModelResourceLocation TURRET_HEAD = id("turret_head");
    public static final ModelResourceLocation TURRET_GUN = id("turret_gun");
    public static final ModelResourceLocation CIWS_HEAD = id("ciws_head");
    public static final ModelResourceLocation HELM_BODY = id("helm_body");
    public static final ModelResourceLocation HELM_WHEEL = id("helm_wheel");
    public static final ModelResourceLocation HELM_BODY_ADV = id("helm_body_adv"), HELM_WHEEL_ADV = id("helm_wheel_adv");
    public static final ModelResourceLocation CIWS_GUN = id("ciws_gun");
    public static final ModelResourceLocation CHUTE_CANOPY = id("parachute_canopy");
    public static final ModelResourceLocation CHUTE_PACK = id("parachute_pack");
    public static final ModelResourceLocation GANG_TRUCK_BODY = id("gang_truck_body");
    public static final ModelResourceLocation GANG_TRUCK_WHEEL = id("gang_truck_wheel");
    public static final ModelResourceLocation GANG_MG = id("gang_mg");
    public static final ModelResourceLocation CCTV_HEAD = id("cctv_head");
    public static final ModelResourceLocation HELL_BODY = id("hell_bike_body"), HELL_BODY_GLOW = id("hell_bike_body_glow"), HELL_FRONT = id("hell_bike_front"),
            HELL_FRONT_GLOW = id("hell_bike_front_glow"), HELL_WHEEL_F = id("hell_bike_wheel_f"), HELL_GLOW_F = id("hell_bike_glow_f"), HELL_WHEEL_R = id("hell_bike_wheel_r"),
            HELL_GLOW_R = id("hell_bike_glow_r"), HELL_STAND = id("hell_bike_stand");
    public static final ModelResourceLocation MISSILE = id("missile"), LAUNCHER_BASE = id("missile_launcher_base");
    public static final ModelResourceLocation MINER_BODY = id("miner_body"), MINER_WHEEL = id("miner_wheel"), MINER_DRILL = id("miner_drill");
    // v0.43.49 화물차·보호구
    public static final ModelResourceLocation TRUCK_CAB_INSIDE = id("truck_cab_inside");
    public static final ModelResourceLocation TRUCK_BODY = id("truck_body"), TRUCK_KIT_SPIKES = id("truck_kit_spikes"), TRUCK_KIT_PLATES = id("truck_kit_plates"), TRUCK_KIT_BULLBAR = id("truck_kit_bullbar"),
            CAR_KIT_SPIKES = id("car_kit_spikes"), CAR_KIT_PLATES = id("car_kit_plates"), CAR_KIT_BULLBAR = id("car_kit_bullbar");
    public static final ModelResourceLocation[] ALL = {TRUCK_CAB_INSIDE, TRUCK_BODY, TRUCK_KIT_SPIKES, TRUCK_KIT_PLATES, TRUCK_KIT_BULLBAR, CAR_KIT_SPIKES, CAR_KIT_PLATES, CAR_KIT_BULLBAR, MINER_BODY, MINER_WHEEL, MINER_DRILL, MISSILE, LAUNCHER_BASE, HELL_BODY, HELL_BODY_GLOW, HELL_FRONT, HELL_FRONT_GLOW, HELL_WHEEL_F, HELL_GLOW_F, HELL_WHEEL_R, HELL_GLOW_R, HELL_STAND, CCTV_HEAD, GANG_TRUCK_BODY, GANG_TRUCK_WHEEL, GANG_MG, CAR_BODY, CAR_WHEEL, LOCO_BODY, LOCO_WHEELS, HELI_BODY, HELI_ROTOR, HELI_TAIL_ROTOR, DRONE_BODY, DRONE_PROP,
            DRONE2_BODY, DRONE_PROP2, TANK_HULL, TANK_WHEEL, TANK_TURRET, TANK_BARREL, JET_BODY, ROCKET, SHELL, TURRET_HEAD, TURRET_GUN, CIWS_HEAD, CIWS_GUN, HELM_BODY, HELM_WHEEL, HELM_BODY_ADV, HELM_WHEEL_ADV, CHUTE_CANOPY, CHUTE_PACK};

    private static ModelResourceLocation id(String name) {
        return ModelResourceLocation.standalone(TycoonCraft.id("vehicle/" + name));
    }

    public static VertexConsumer cutout(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
    }

    public static VertexConsumer buffer(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
    }

    /** 차체: 모델 원점(8,0,8)이 엔티티 바닥 중심 */
    public static void body(PoseStack ps, VertexConsumer vc, ModelResourceLocation id, float k, int light) {
        draw(ps, vc, id, k, false, light);
    }

    /** 차체 틀에 색 배율을 곱해 그림 (v0.43.77 시동 거는 중 흐린 등) */
    public static void bodyTint(PoseStack ps, VertexConsumer vc, ModelResourceLocation id, float k, int light, float tint) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        ps.pushPose();
        ps.scale(k, k, k);
        ps.translate(-0.5f, 0f, -0.5f);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer()
                .renderModel(ps.last(), vc, null, model, tint, tint, tint, light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    /** 부품: 모델 중심(8,8,8)이 현재 위치 */
    public static void part(PoseStack ps, VertexConsumer vc, ModelResourceLocation id, float k, int light) {
        draw(ps, vc, id, k, true, light);
    }

    private static void draw(PoseStack ps, VertexConsumer vc, ModelResourceLocation id, float k, boolean centred, int light) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        ps.pushPose();
        ps.scale(k, k, k);
        ps.translate(-0.5f, centred ? -0.5f : 0f, -0.5f);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer()
                .renderModel(ps.last(), vc, null, model, 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    /** 맞았을 때 흔들림 (보트와 같은 방식) */
    public static void hurtWobble(PoseStack ps, int hurtTime, float partialTick) {
        float h = hurtTime - partialTick;
        if (h > 0) ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(h) * h * 0.6f));
    }

    /** v0.43.51 서스펜션 자세: 차체 높이(엔티티 기준) → 피치(앞 들림) → 롤(오른쪽 들림). 바퀴도 이 안에서 그림 */
    public static void suspension(PoseStack ps, net.minecraft.world.entity.Entity e, com.tycooncraft.vehicle.Suspension s, float pt) {
        if (s == null) return;
        ps.translate(0, s.bodyY(pt) - net.minecraft.util.Mth.lerp(pt, e.yOld, e.getY()), 0);
        ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(s.pitch(pt)));
        ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(s.roll(pt)));
    }

    public static void translateUnits(PoseStack ps, double x, double y, double z) {
        ps.translate(x / 32.0, y / 32.0, z / 32.0);
    }

    private VehicleModels() {}
}
