package com.tycooncraft;

import com.tycooncraft.devtest.AutoTest;
import com.tycooncraft.event.TycoonCommands;
import com.tycooncraft.event.TycoonEvents;
import com.tycooncraft.registry.ModBlockEntities;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.mob.GunnerEntity;
import com.tycooncraft.registry.ModRecipes;
import com.tycooncraft.network.HornPayload;
import com.tycooncraft.registry.ModCreativeTabs;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModMenus;
import com.tycooncraft.registry.ModSounds;
import com.tycooncraft.registry.ModParticles;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * TycoonCraft - 친구들과 공장을 짓고 가공품을 팔아 돈을 버는 경제·공장 모드.
 */
@Mod(TycoonCraft.MODID)
public class TycoonCraft {
    public static final String MODID = "tycooncraft";

    public TycoonCraft(IEventBus modBus) {
        com.tycooncraft.world.gen.ModStructures.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        com.tycooncraft.registry.ModArmorMaterials.MATERIALS.register(modBus);
        com.tycooncraft.registry.ModEffects.EFFECTS.register(modBus);

        modBus.addListener(this::registerCapabilities);
        modBus.addListener(HornPayload::register);
        modBus.addListener(this::attributes);
        modBus.addListener(this::spawnPlacements);
        // v0.33: 발사기에 HDX → 점화된 HDX 가 튀어나옴 (TNT 처럼)
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                net.minecraft.world.level.block.DispenserBlock.registerBehavior(ModItems.HDX.get(), new net.minecraft.core.dispenser.DefaultDispenseItemBehavior() {
                    @Override
                    protected net.minecraft.world.item.ItemStack execute(net.minecraft.core.dispenser.BlockSource src, net.minecraft.world.item.ItemStack stack) {
                        var level = src.level();
                        var pos = src.pos().relative(src.state().getValue(net.minecraft.world.level.block.DispenserBlock.FACING));
                        var p = com.tycooncraft.explosive.HdxBlock.PrimedHdx.at(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, null, ModBlocks.HDX.get().defaultBlockState());
                        level.addFreshEntity(p);
                        level.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.TNT_PRIMED, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.85f);
                        stack.shrink(1);
                        return stack;
                    }
                })));

        NeoForge.EVENT_BUS.register(TycoonEvents.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.economy.VillagerCoins.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.economy.Bank.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.alliance.Alliances.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.economy.PriceTable.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.gear.PoliceShieldItem.class);
        NeoForge.EVENT_BUS.addListener(com.tycooncraft.ship.ShipCollisions::onDetonate);
        NeoForge.EVENT_BUS.register(TycoonCommands.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.gear.Parachute.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.gun.GunEvents.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.mob.VanillaBossBuffs.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.gear.JuggernautEvents.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.vehicle.VehicleArmor.class);
        NeoForge.EVENT_BUS.register(com.tycooncraft.turret.TurretEvents.class);
        com.tycooncraft.devtest.MpTest.init();
        NeoForge.EVENT_BUS.register(com.tycooncraft.world.gen.VillageTraders.class);
        if (AutoTest.ENABLED) NeoForge.EVENT_BUS.register(AutoTest.class);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(ModEntities.GANGSTER.get(), GunnerEntity.attributes(GunnerEntity.Kind.GANGSTER).build());
        event.put(ModEntities.VILLAGE_GUARD.get(), com.tycooncraft.village.VillageGuard.attributes().build());
        event.put(ModEntities.BM_DEALER.get(), com.tycooncraft.blackmarket.BlackMarketDealer.attributes().build());
        event.put(ModEntities.SCOUT_DESTROYER.get(), com.tycooncraft.mob.carrier.ScoutDestroyer.attributes().build());
        event.put(ModEntities.AERIAL_DESTROYER.get(), com.tycooncraft.mob.carrier.AerialDestroyer.attributes().build());
        event.put(ModEntities.MINI_DRONE.get(), com.tycooncraft.mob.carrier.MiniDrone.attributes().build());
        event.put(ModEntities.MERCENARY.get(), GunnerEntity.attributes(GunnerEntity.Kind.MERCENARY).build());
        event.put(ModEntities.OUTLAW.get(), GunnerEntity.attributes(GunnerEntity.Kind.OUTLAW).build());
        event.put(ModEntities.ENFORCER.get(), GunnerEntity.attributes(GunnerEntity.Kind.ENFORCER).build());
        event.put(ModEntities.BRUTE.get(), GunnerEntity.attributes(GunnerEntity.Kind.BRUTE).build());
        event.put(ModEntities.MARKSMAN.get(), GunnerEntity.attributes(GunnerEntity.Kind.MARKSMAN).build());
        event.put(ModEntities.CARTEL_BOSS.get(), GunnerEntity.attributes(GunnerEntity.Kind.BOSS).build());
        event.put(ModEntities.MUTANT_SPIDER.get(), com.tycooncraft.mob.MutantSpider.attributes().build());
        event.put(ModEntities.GANG_TRUCK.get(), com.tycooncraft.mob.GangTruck.attributes().build());
        event.put(ModEntities.DESTROYER_GOLEM.get(), com.tycooncraft.mob.DestroyerGolem.attributes().build());
        event.put(ModEntities.PROTO_DESTROYER.get(), com.tycooncraft.mech.ProtoDestroyer.attributes().build());
        event.put(ModEntities.PROTO_SCOUT.get(), com.tycooncraft.mech.ProtoScout.attributes().build());
        event.put(ModEntities.PILOT_BODY.get(), com.tycooncraft.mech.PilotBody.attributes().build());
    }

    private void spawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        // v0.37.2 총 든 몹(갱단원·용병·무법자): 근처 플레이어가 총을 가진 뒤에만 자연 스폰 (맨손 초반 보호)
        for (var type : java.util.List.of(ModEntities.GANGSTER.get(), ModEntities.MERCENARY.get(), ModEntities.OUTLAW.get())) {
            event.register(type, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(t, level, reason, pos, random)
                            && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL || armedNearby(level, pos)),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        // v0.27.0 정찰 디스트로이어: 밤에 떼로 (조건 통과 후 1/3)
        event.register(ModEntities.SCOUT_DESTROYER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                        && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL || random.nextInt(3) == 0),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // 보스급: 자연 스폰은 드물게 (조건 통과 후에도 1/5~1/8)
        event.register(ModEntities.DESTROYER_GOLEM.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                        && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL
                            || (random.nextInt(5) == 0 && com.tycooncraft.mob.carrier.DestroyerProgress.golemUnlocked(level.getLevel().getServer()))),   // v0.43.25: 정찰 5마리 처치 후
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // 갱단 트럭: 밤에 드물게 (조건 통과 후 1/4)
        event.register(ModEntities.GANG_TRUCK.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                        && (reason != net.minecraft.world.entity.MobSpawnType.NATURAL || (random.nextInt(4) == 0 && armedNearby(level, pos))),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.MUTANT_SPIDER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules, net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** 가장 가까운 플레이어(128블록 안)가 총을 하나라도 갖고 있는지 — 총 든 몹 자연 스폰 조건 */
    public static boolean armedNearby(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
        var p = level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 128, false);
        if (p == null) return false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).getItem() instanceof com.tycooncraft.gun.GunItem) return true;
        return false;
    }

    /** 호퍼·다른 기계가 아이템을 넣고 뺄 수 있게 */
    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SELL_STATION.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SHIP_MOTOR.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SETTER.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CIWS.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.TURRET.get(),
                (be, side) -> be.getItemHandler());
    }
}
