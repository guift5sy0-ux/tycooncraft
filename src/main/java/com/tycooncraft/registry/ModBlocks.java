package com.tycooncraft.registry;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.block.ExchangeBlock;
import com.tycooncraft.block.LiftBlock;
import com.tycooncraft.block.SellStationBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TycoonCraft.MODID);

    // v0.34: 드론 편대 격납고 (운송기 전용)
    public static final DeferredBlock<com.tycooncraft.ship.DroneBayBlock> DRONE_SWARM = BLOCKS.register("drone_swarm",
            () -> new com.tycooncraft.ship.DroneBayBlock(machineProps().strength(3.5f, 6.0f).requiresCorrectToolForDrops()));

    // v0.33: 강화 폭약
    public static final DeferredBlock<com.tycooncraft.explosive.HdxBlock> HDX = BLOCKS.register("hdx",
            () -> new com.tycooncraft.explosive.HdxBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.TNT)));

    // ── 판매 & 화폐 ──
    public static final DeferredBlock<SellStationBlock> SELL_STATION = BLOCKS.register("sell_station",
            () -> new SellStationBlock(machineProps().strength(3.0f, 6.0f).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<ExchangeBlock> EXCHANGE = BLOCKS.register("exchange",
            () -> new ExchangeBlock(machineProps().strength(3.0f, 6.0f).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.tycooncraft.gun.GunWorkbenchBlock> GUN_WORKBENCH = BLOCKS.register("gun_workbench",
            () -> new com.tycooncraft.gun.GunWorkbenchBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.WOOD)
                    .strength(2.5f).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion()));

    // ── v0.43.63 차량 제작기 ──
    public static final DeferredBlock<com.tycooncraft.vehicle.bench.VehicleWorkbenchBlock> VEHICLE_WORKBENCH = BLOCKS.register("vehicle_workbench",
            () -> new com.tycooncraft.vehicle.bench.VehicleWorkbenchBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(3.5f, 6.0f).sound(net.minecraft.world.level.block.SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));

    // ── v0.26.0 블랙마켓 ──
    public static final DeferredBlock<com.tycooncraft.blackmarket.ManholeBlock> MANHOLE = BLOCKS.register("manhole",
            () -> new com.tycooncraft.blackmarket.ManholeBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.NETHERITE_BLOCK).noLootTable()));
    public static final DeferredBlock<com.tycooncraft.blackmarket.BountyBoardBlock> BOUNTY_BOARD = BLOCKS.register("bounty_board",
            () -> new com.tycooncraft.blackmarket.BountyBoardBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.WOOD).noLootTable()));
    /** v0.29 언더시티 갱단 금고 상자: 열쇠 1개로 한 번 열림, 하루 뒤 다시 채워지고 잠김 */
    public static final DeferredBlock<com.tycooncraft.blackmarket.LockedChestBlock> LOCKED_CHEST = BLOCKS.register("locked_chest",
            () -> new com.tycooncraft.blackmarket.LockedChestBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.WOOD).noLootTable()));
    public static final DeferredBlock<com.tycooncraft.blackmarket.BMBlock> MISSION_BOARD = BLOCKS.register("mission_board",
            () -> new com.tycooncraft.blackmarket.BMBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.WOOD).noLootTable(), 0));
    public static final DeferredBlock<com.tycooncraft.blackmarket.BMBlock> SLOT_MACHINE = BLOCKS.register("slot_machine",
            () -> new com.tycooncraft.blackmarket.BMBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.METAL).lightLevel(s -> 9).noLootTable(), 1));
    public static final DeferredBlock<com.tycooncraft.blackmarket.BMBlock> ROULETTE_TABLE = BLOCKS.register("roulette_table",
            () -> new com.tycooncraft.blackmarket.BMBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.WOOD).noOcclusion().noLootTable(), 2));
    public static final DeferredBlock<com.tycooncraft.blackmarket.BMBlock> MOD_BENCH = BLOCKS.register("mod_bench",
            () -> new com.tycooncraft.blackmarket.BMBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.ANVIL).noLootTable(), 3));
    public static final DeferredBlock<com.tycooncraft.blackmarket.VaultBlock> BM_VAULT = BLOCKS.register("bm_vault",
            () -> new com.tycooncraft.blackmarket.VaultBlock(BlockBehaviour.Properties.of().strength(-1.0f, 3_600_000f).sound(net.minecraft.world.level.block.SoundType.NETHERITE_BLOCK).noLootTable()));
    public static final DeferredBlock<com.tycooncraft.cctv.CctvBlock> CCTV = BLOCKS.register("cctv",
            () -> new com.tycooncraft.cctv.CctvBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(1.5f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.cctv.ScreenBlock> CCTV_SCREEN = BLOCKS.register("cctv_screen",
            () -> new com.tycooncraft.cctv.ScreenBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                    .strength(1.5f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().lightLevel(s -> 7)));

    // ── 배 ──
    // ── 운반 (v0.43.30 되살림) ──
    public static final DeferredBlock<com.tycooncraft.block.ConveyorBlock> CONVEYOR = BLOCKS.register("conveyor",
            () -> new com.tycooncraft.block.ConveyorBlock(machineProps().strength(1.0f).noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.block.CheckpointBlock> CHECKPOINT = BLOCKS.register("checkpoint",
            () -> new com.tycooncraft.block.CheckpointBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(3.5f, 6f).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                    .lightLevel(s -> s.getValue(com.tycooncraft.block.CheckpointBlock.ROW) == 2 ? (s.getValue(com.tycooncraft.block.CheckpointBlock.ALARM) ? 13 : 6) : (s.getValue(com.tycooncraft.block.CheckpointBlock.ALARM) ? 8 : 0))));
    public static final DeferredBlock<com.tycooncraft.block.SlopeConveyorBlock> SLOPE_CONVEYOR = BLOCKS.register("slope_conveyor",
            () -> new com.tycooncraft.block.SlopeConveyorBlock(machineProps().strength(1.0f).noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.ship.ShipMotorBlock> SHIP_MOTOR = BLOCKS.register("ship_motor",
            () -> new com.tycooncraft.ship.ShipMotorBlock(machineProps().strength(2.0f, 6.0f)));
    /** v0.27.1 비행 코어 엔진: 운송기 엔진의 상위호환 (엔진 6개분 추진 + 부유체 40개분 부양 + 연료 40% 절약) */
    public static final DeferredBlock<com.tycooncraft.ship.ShipMotorBlock> SHIP_CORE_ENGINE = BLOCKS.register("ship_core_engine",
            () -> new com.tycooncraft.ship.ShipMotorBlock(machineProps().strength(3.0f, 12.0f).lightLevel(s -> 10)));
    // v0.35: 상위 조종간 (조향이 빠름)
    public static final DeferredBlock<com.tycooncraft.ship.ShipHelmBlock> ADVANCED_HELM = BLOCKS.register("advanced_helm",
            () -> new com.tycooncraft.ship.ShipHelmBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.METAL).strength(2.5f).noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.ship.ShipHelmBlock> SHIP_HELM = BLOCKS.register("ship_helm",
            () -> new com.tycooncraft.ship.ShipHelmBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(1.5f).noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.setter.SetterBlock> SETTER = BLOCKS.register("setter",
            () -> new com.tycooncraft.setter.SetterBlock(machineProps().strength(3.0f, 6.0f)));
    public static final DeferredBlock<com.tycooncraft.ship.ShipBoosterBlock> SHIP_BOOSTER = BLOCKS.register("ship_booster",
            () -> new com.tycooncraft.ship.ShipBoosterBlock(machineProps().strength(2.5f, 6.0f)));
    public static final DeferredBlock<com.tycooncraft.ship.ShipFloatBlock> SHIP_FLOAT = BLOCKS.register("ship_float",
            () -> new com.tycooncraft.ship.ShipFloatBlock(machineProps().strength(1.5f, 4.0f)));
    public static final DeferredBlock<com.tycooncraft.machine.EmpGeneratorBlock> EMP_GENERATOR = BLOCKS.register("emp_generator",
            () -> new com.tycooncraft.machine.EmpGeneratorBlock(machineProps().strength(4.0f, 12.0f).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(com.tycooncraft.machine.EmpGeneratorBlock.ACTIVE) ? 12 : 0)));
    public static final DeferredBlock<LiftBlock> LIFT_UP = BLOCKS.register("lift_up",
            () -> new LiftBlock(machineProps().strength(1.5f), true));
    public static final DeferredBlock<LiftBlock> LIFT_DOWN = BLOCKS.register("lift_down",
            () -> new LiftBlock(machineProps().strength(1.5f), false));

    // ── 폐공장 장식 ──
    public static final DeferredBlock<com.tycooncraft.missile.MissileLauncherBlock> MISSILE_LAUNCHER = BLOCKS.register("missile_launcher",
            () -> new com.tycooncraft.missile.MissileLauncherBlock(machineProps().strength(8.0f, 1200.0f).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.turret.CiwsBlock> CIWS = BLOCKS.register("ciws",
            () -> new com.tycooncraft.turret.CiwsBlock(machineProps().strength(5.0f, 12.0f).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<com.tycooncraft.turret.TurretBlock> TURRET = BLOCKS.register("turret",
            () -> new com.tycooncraft.turret.TurretBlock(machineProps().strength(4.0f, 12.0f).requiresCorrectToolForDrops().noOcclusion()));
    // v0.43.33 갱단 본거지 장식용 가짜 광물 블록: 똑같아 보이지만 부수면 아무것도 안 나옴 (뜯어 팔기 방지)
    public static final DeferredBlock<Block> HQ_GOLD = BLOCKS.registerBlock("hq_gold", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK).noLootTable());
    public static final DeferredBlock<Block> HQ_IRON = BLOCKS.registerBlock("hq_iron", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noLootTable());
    public static final DeferredBlock<Block> HQ_EMERALD = BLOCKS.registerBlock("hq_emerald", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_BLOCK).noLootTable());
    public static final DeferredBlock<Block> HQ_RAW_IRON = BLOCKS.registerBlock("hq_raw_iron", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_IRON_BLOCK).noLootTable());
    public static final DeferredBlock<Block> HQ_COAL = BLOCKS.registerBlock("hq_coal", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.COAL_BLOCK).noLootTable());
    public static final DeferredBlock<Block> BROKEN_MACHINE = BLOCKS.registerSimpleBlock("broken_machine",
            machineProps().strength(3.0f, 6.0f).requiresCorrectToolForDrops());


    private static BlockBehaviour.Properties machineProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL);
    }

    private ModBlocks() {}
}
