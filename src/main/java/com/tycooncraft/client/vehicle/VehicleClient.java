package com.tycooncraft.client.vehicle;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.gun.GunItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import com.tycooncraft.vehicle.FueledVehicle;
import com.tycooncraft.vehicle.VehicleHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** 탈것 클라이언트 등록: 렌더러, 부품 모델, 계기판, 입력·소리 연결 */
@EventBusSubscriber(modid = TycoonCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VehicleClient {

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        VehicleHooks.client = new VehicleClientHooks();
        // 소음기 단 총은 소음기 모델로
        event.enqueueWork(() -> {
            for (Item gun : new Item[]{ModItems.PISTOL.get(), ModItems.SMG.get(), ModItems.RIFLE.get(), ModItems.SHOTGUN.get(), ModItems.SNIPER.get()}) {
                ItemProperties.register(gun, TycoonCraft.id("silenced"), (stack, level, entity, seed) -> GunItem.silencerTier(stack) / 2f);
            }
            ItemProperties.register(ModItems.POLICE_SHIELD.get(), net.minecraft.resources.ResourceLocation.withDefaultNamespace("blocking"),
                    (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1f : 0f);
            ItemProperties.register(ModItems.CHAINSAW.get(), TycoonCraft.id("chain"),   // v0.43.48 체인: 누르는 동안만 돎 (공회전엔 클러치가 풀려 멈춤)
                    (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? (entity.tickCount % 3) / 2f : 0f);
            ItemProperties.register(ModItems.SPLINT.get(), TycoonCraft.id("using"),   // v0.43.48 부목을 대는 중엔 정강이를 따라 눕힘
                    (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1f : 0f);
        });
    }

    @SubscribeEvent
    public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(VehicleKeyBinds.DESCEND);
        event.register(VehicleKeyBinds.CAM_TILT);
        event.register(VehicleKeyBinds.CAR_SKIN);
        event.register(VehicleKeyBinds.IGNITION);
        event.register(com.tycooncraft.client.gun.GunInput.RELOAD);
        event.register(com.tycooncraft.client.gun.GunInput.FIRE_MODE);
        event.register(com.tycooncraft.client.gun.GunInput.ATTACH);
    }

    @SubscribeEvent
    public static void shaders(net.neoforged.neoforge.client.event.RegisterShadersEvent e) {
        CarShaders.register(e);   // v0.43.76 차 반사
    }

    @SubscribeEvent
    public static void particles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent e) {
        com.tycooncraft.client.BulletFx.registerProviders(e);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(com.tycooncraft.client.mob.BossModels.GOLEM, com.tycooncraft.client.mob.DestroyerGolemGeo::createBodyLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.CartelKingpinRenderer.LAYER, com.tycooncraft.client.mob.CartelKingpinGeo::createBodyLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.CarrierModels.SCOUT, com.tycooncraft.client.mob.CarrierModels::scoutLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.CarrierModels.CARRIER, com.tycooncraft.client.mob.CarrierModels::carrierLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.CarrierModels.DRONE, com.tycooncraft.client.mob.CarrierModels::droneLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mech.ProtoClient.LAYER, com.tycooncraft.client.mob.ProtoDestroyerGeo::createBodyLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.AbyssalWither.LAYER, com.tycooncraft.client.mob.AbyssalWitherGeo::createBodyLayer);
        event.registerLayerDefinition(com.tycooncraft.client.mob.VoidDragon.LAYER, com.tycooncraft.client.mob.DragonArmorGeo::createBodyLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CAR.get(), PassengerCarRenderer::new);   // v0.43.71 세단 S 도 모양 표로
        for (var t : java.util.List.of(ModEntities.CAR_MINI, ModEntities.CAR_LUX, ModEntities.SUV, ModEntities.PICKUP))
            event.registerEntityRenderer(t.get(), PassengerCarRenderer::new);   // v0.43.68
        event.registerEntityRenderer(ModEntities.TRUCK.get(), TruckRenderer::new);
        event.registerEntityRenderer(ModEntities.HELL_BIKE.get(), HellBikeRenderer::new);
        event.registerEntityRenderer(ModEntities.HELICOPTER.get(), HelicopterRenderer::new);
        event.registerEntityRenderer(ModEntities.LOCOMOTIVE.get(), LocomotiveRenderer::new);
        event.registerEntityRenderer(ModEntities.DRONE.get(), DroneRenderer::new);
        event.registerEntityRenderer(ModEntities.TANK.get(), TankRenderer::new);
        event.registerEntityRenderer(ModEntities.FIGHTER_JET.get(), JetRenderer::new);
        event.registerEntityRenderer(ModEntities.ROCKET.get(), RocketRenderer::new);
        event.registerEntityRenderer(ModEntities.AUTO_MINER.get(), AutoMinerRenderer::new);
        event.registerEntityRenderer(ModEntities.BALLISTIC_MISSILE.get(), com.tycooncraft.client.missile.BallisticMissileRenderer::new);
        event.registerEntityRenderer(ModEntities.DESTROYER_GOLEM.get(), com.tycooncraft.client.mob.BossRenderers.Golem::new);
        event.registerEntityRenderer(ModEntities.PROTO_DESTROYER.get(), com.tycooncraft.client.mech.ProtoClient.Renderer::new);
        event.registerEntityRenderer(ModEntities.PROTO_SCOUT.get(), com.tycooncraft.client.mob.CarrierModels.ProtoScoutRenderer::new);
        event.registerEntityRenderer(ModEntities.PILOT_BODY.get(), com.tycooncraft.client.mech.PilotBodyRenderer::new);
        // 바닐라 보스 외형 교체
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.WITHER, com.tycooncraft.client.mob.AbyssalWither.Renderer::new);
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.ENDER_DRAGON, com.tycooncraft.client.mob.VoidDragon.Renderer::new);
        event.registerEntityRenderer(ModEntities.GANG_TRUCK.get(), GangTruckRenderer::new);
        event.registerEntityRenderer(ModEntities.SHIP.get(), com.tycooncraft.client.ship.ShipRenderer::new);
        com.tycooncraft.client.ship.ShipClient.init();
        event.registerEntityRenderer(ModEntities.GRENADE.get(), ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 0.75f, false));
        event.registerEntityRenderer(ModEntities.SPIDER_SHOT.get(), ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 1.3f, true));
        event.registerEntityRenderer(ModEntities.GANGSTER.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.VILLAGE_GUARD.get(), com.tycooncraft.client.mob.GuardRenderer::new);
        event.registerEntityRenderer(ModEntities.BM_DEALER.get(), com.tycooncraft.client.mob.DealerRenderer::new);
        event.registerEntityRenderer(ModEntities.SCOUT_DESTROYER.get(), com.tycooncraft.client.mob.CarrierModels.ScoutRenderer::new);
        event.registerEntityRenderer(ModEntities.AERIAL_DESTROYER.get(), com.tycooncraft.client.mob.CarrierModels.CarrierRenderer::new);
        event.registerEntityRenderer(ModEntities.MINI_DRONE.get(), com.tycooncraft.client.mob.CarrierModels.DroneRenderer::new);
        event.registerEntityRenderer(ModEntities.MERCENARY.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.OUTLAW.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.ENFORCER.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.BRUTE.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.MARKSMAN.get(), com.tycooncraft.client.mob.GunnerRenderer::new);
        event.registerEntityRenderer(ModEntities.CARTEL_BOSS.get(), com.tycooncraft.client.mob.CartelKingpinRenderer::new);   // v0.43.16 전용 모델
        event.registerEntityRenderer(ModEntities.MUTANT_SPIDER.get(), com.tycooncraft.client.mob.MutantSpiderRenderer::new);
        event.registerBlockEntityRenderer(com.tycooncraft.registry.ModBlockEntities.TURRET.get(), TurretRenderer::new);
        event.registerBlockEntityRenderer(com.tycooncraft.registry.ModBlockEntities.CIWS.get(), CiwsRenderer::new);
        event.registerBlockEntityRenderer(com.tycooncraft.registry.ModBlockEntities.MISSILE_LAUNCHER.get(), com.tycooncraft.client.missile.MissileLauncherRenderer::new);
        event.registerBlockEntityRenderer(com.tycooncraft.registry.ModBlockEntities.CCTV.get(), com.tycooncraft.client.cctv.CctvRenderer::new);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation id : VehicleModels.ALL) event.register(id);
        CarCockpit.BY_SKIN.size();   // v0.43.76 운전대 모델도 목록에 올라가게 먼저 불러 둠
        for (ModelResourceLocation id : CarSkins.MODELS) event.register(id);   // v0.43.68 승용차 모양
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, TycoonCraft.id("vehicle_hud"), (g, delta) -> renderHud(g));
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, TycoonCraft.id("drone_hud"), (g, delta) -> DroneClient.renderHud(g));
        event.registerAboveAll(TycoonCraft.id("flash_overlay"), (g, delta) -> renderFlash(g));
    }

    /** 계기판: 핫바 오른쪽 — 속도, 연료, 내구도 (헬기는 고도) */
    private static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Entity v = mc.player.getVehicle();
        if (!(v instanceof FueledVehicle fv)) return;
        Font font = mc.font;
        int w = 124, h = fv.showAltitude() ? 50 : 40;
        int x = g.guiWidth() / 2 + 96, y = g.guiHeight() - h - 3;
        if (x + w > g.guiWidth() - 2) {
            x = g.guiWidth() - w - 2;
            y = g.guiHeight() - h - 26;
        }
        g.fill(x, y, x + w, y + h, 0xB0101418);
        g.fill(x, y, x + w, y + 1, 0xFFD4A63A);
        g.fill(x, y + h - 1, x + w, y + h, 0x80D4A63A);

        g.drawString(font, Component.translatable(fv.hudName()), x + 4, y + 4, 0xFFD4A63A, false);
        int kmh = (int) Math.round(VehicleClientHooks.speedKmh(v));
        String sp = kmh + " km/h";
        g.drawString(font, sp, x + w - 4 - font.width(sp), y + 4, 0xFFFFFFFF, false);

        float fuel = fv.maxFuel() > 0 ? (float) fv.getFuel() / fv.maxFuel() : 0;
        bar(g, font, x + 4, y + 16, w - 8, Component.translatable("hud.tycooncraft.fuel"), fuel,
                fuel < 0.15f ? 0xFFE04030 : 0xFFE0B030);
        float hp = fv.healthFraction();
        bar(g, font, x + 4, y + 27, w - 8, Component.translatable("hud.tycooncraft.hull"), hp,
                hp < 0.3f ? 0xFFE04030 : 0xFF50C878);
        if (fv.showAltitude()) {
            String alt = Component.translatable("hud.tycooncraft.altitude", (int) Math.floor(v.getY())).getString();
            g.drawString(font, alt, x + 4, y + 39, 0xFF9FD8FF, false);
            if (v instanceof com.tycooncraft.vehicle.HelicopterEntity heli && !heli.hasLift()) {
                String sp2 = Component.translatable("hud.tycooncraft.spool", (int) (heli.rotor * 100)).getString();
                g.drawString(font, sp2, x + w - 4 - font.width(sp2), y + 39, 0xFFFFC060, false);
            }
        }
        if (fv.getFuel() <= 0) {
            Component warn = Component.translatable("hud.tycooncraft.no_fuel");
            g.drawString(font, warn, x + (w - font.width(warn)) / 2, y - 11, 0xFFFF5040, true);
        } else if (v instanceof com.tycooncraft.vehicle.VehicleEntity ve && ve.usesIgnition() && ve.getControllingPassenger() == mc.player && ve.ignition() != 2) {
            Component warn = ve.ignition() == 1 ? Component.translatable("hud.tycooncraft.cranking")
                    : Component.translatable("hud.tycooncraft.engine_off", VehicleKeyBinds.IGNITION.getTranslatedKeyMessage());
            int col = ve.ignition() == 1 ? 0xFFFFC040 : ((mc.player.tickCount / 10) % 2 == 0 ? 0xFFFFFFFF : 0xFFB0B4BC);
            g.drawString(font, warn, x + (w - font.width(warn)) / 2, y - 11, col, true);
        }
    }

    private static void bar(GuiGraphics g, Font font, int x, int y, int w, Component label, float frac, int color) {
        int lw = 30;
        g.drawString(font, label, x, y, 0xFFB0B4BC, false);
        int bx = x + lw, bw = w - lw;
        g.fill(bx, y + 1, bx + bw, y + 7, 0xFF2A2E36);
        g.fill(bx, y + 1, bx + Math.max(0, Math.round(bw * frac)), y + 7, color);
        g.fill(bx, y + 1, bx + Math.max(0, Math.round(bw * frac)), y + 2, 0x40FFFFFF);
    }

    /** 섬광탄: 화면 전체가 하얗게, 마지막 2초 동안 서서히 걷힘 */
    private static void renderFlash(net.minecraft.client.gui.GuiGraphics g) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        var eff = mc.player.getEffect(com.tycooncraft.registry.ModEffects.FLASHED);
        if (eff == null) return;
        float a = Math.min(1f, eff.getDuration() / 40f);
        int alpha = (int) (255 * a);
        if (alpha <= 2) return;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), (alpha << 24) | 0xFFFFFF);
    }

    private VehicleClient() {}
}
