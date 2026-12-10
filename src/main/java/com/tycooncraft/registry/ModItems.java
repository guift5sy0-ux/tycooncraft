package com.tycooncraft.registry;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.economy.CoinItem;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.vehicle.VehicleItem;
import com.tycooncraft.gun.RpgItem;
import com.tycooncraft.gear.GearItem;
import com.tycooncraft.mob.FlareItem;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import com.tycooncraft.vehicle.DroneItem;
import com.tycooncraft.gun.GunStats;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TycoonCraft.MODID);

    // ── 화폐 (₩) ──
    public static final DeferredItem<CoinItem> COIN_GOLD = coin("coin_gold", 100);
    public static final DeferredItem<CoinItem> COIN_EMERALD = coin("coin_emerald", 1_000);
    public static final DeferredItem<CoinItem> COIN_SILVER = coin("coin_silver", 500);
    public static final DeferredItem<CoinItem> COIN_DIAMOND = coin("coin_diamond", 10_000);
    public static final DeferredItem<CoinItem> BILL_5K = coin("bill_5k", 5_000);
    public static final DeferredItem<CoinItem> BILL_50K = coin("bill_50k", 50_000);
    public static final DeferredItem<CoinItem> CHECK_100K = coin("check_100k", 100_000);
    public static final DeferredItem<CoinItem> GOLD_BAR_1M = coin("gold_bar_1m", 1_000_000);
    // v0.43.66 지갑·은행 카드
    public static final DeferredItem<com.tycooncraft.economy.WalletItem> WALLET = ITEMS.register("wallet",
            () -> new com.tycooncraft.economy.WalletItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<com.tycooncraft.economy.BankCardItem> BANK_CARD = ITEMS.register("bank_card",
            () -> new com.tycooncraft.economy.BankCardItem(new Item.Properties().stacksTo(1)));

    // ── 1차: 가루 ──
    // ── 2차: 합금 ──
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");
    // ── 3차: 판 / 선 / 봉 ──
    public static final DeferredItem<Item> IRON_PLATE = ITEMS.registerSimpleItem("iron_plate");
    public static final DeferredItem<Item> COPPER_PLATE = ITEMS.registerSimpleItem("copper_plate");
    public static final DeferredItem<Item> GOLD_PLATE = ITEMS.registerSimpleItem("gold_plate");
    public static final DeferredItem<Item> STEEL_PLATE = ITEMS.registerSimpleItem("steel_plate");
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire");
    public static final DeferredItem<Item> GOLD_WIRE = ITEMS.registerSimpleItem("gold_wire");
    public static final DeferredItem<Item> IRON_ROD = ITEMS.registerSimpleItem("iron_rod");
    public static final DeferredItem<Item> STEEL_ROD = ITEMS.registerSimpleItem("steel_rod");
    // ── 4차: 기어 ──
    public static final DeferredItem<Item> IRON_GEAR = ITEMS.registerSimpleItem("iron_gear");
    public static final DeferredItem<Item> STEEL_GEAR = ITEMS.registerSimpleItem("steel_gear");
    // ── 5차: 조립품 ──
    public static final DeferredItem<Item> CIRCUIT = ITEMS.registerSimpleItem("circuit");
    public static final DeferredItem<Item> ADVANCED_CIRCUIT = ITEMS.registerSimpleItem("advanced_circuit");
    public static final DeferredItem<Item> MECHANISM = ITEMS.registerSimpleItem("mechanism");
    public static final DeferredItem<Item> ENGINE = ITEMS.registerSimpleItem("engine");

    // ── 총기 부품 & 탄약 ──
    public static final DeferredItem<Item> GUN_BARREL = ITEMS.registerSimpleItem("gun_barrel");
    public static final DeferredItem<Item> GUN_RECEIVER = ITEMS.registerSimpleItem("gun_receiver");
    public static final DeferredItem<Item> GUN_STOCK = ITEMS.registerSimpleItem("gun_stock");
    public static final DeferredItem<Item> LIGHT_AMMO = ITEMS.registerSimpleItem("light_ammo");
    public static final DeferredItem<Item> HEAVY_AMMO = ITEMS.registerSimpleItem("heavy_ammo");
    public static final DeferredItem<Item> SHOTGUN_SHELL = ITEMS.registerSimpleItem("shotgun_shell");

    // ── 총 ── (피해, 탄 수, 퍼짐, 사거리, 탄창, 발사 간격, 재장전, 연사, 조준, 반동, 탄약, 발사음, 재장전음)
    public static final DeferredItem<GunItem> PISTOL = ITEMS.register("pistol", () -> new GunItem(new Item.Properties(),
            new GunStats(7f, 1, 0.012f, 48, 12, 6, 30, false, false, 2.5f, LIGHT_AMMO, ModSounds.PISTOL_FIRE, ModSounds.PISTOL_RELOAD)));
    public static final DeferredItem<GunItem> SMG = ITEMS.register("smg", () -> new GunItem(new Item.Properties(),
            new GunStats(5f, 1, 0.03f, 40, 30, 3, 40, true, false, 1.2f, LIGHT_AMMO, ModSounds.SMG_FIRE, ModSounds.SMG_RELOAD)));
    public static final DeferredItem<GunItem> RIFLE = ITEMS.register("rifle", () -> new GunItem(new Item.Properties(),
            new GunStats(8f, 1, 0.015f, 80, 30, 4, 50, true, false, 1.8f, HEAVY_AMMO, ModSounds.RIFLE_FIRE, ModSounds.RIFLE_RELOAD)));
    public static final DeferredItem<GunItem> SHOTGUN = ITEMS.register("shotgun", () -> new GunItem(new Item.Properties(),
            new GunStats(4f, 8, 0.09f, 20, 6, 18, 50, false, false, 6f, SHOTGUN_SHELL, ModSounds.SHOTGUN_FIRE, ModSounds.SHOTGUN_RELOAD)));
    /** v0.19.5: RT-20 대물 저격총 (단발, 히스파노 20mm 탄, 피해 70, 전차·디스트로이어에 1.1배) */
    public static final DeferredItem<Item> HISPANO_AMMO = ITEMS.register("hispano_ammo", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<GunItem> RT20 = ITEMS.register("rt20", () -> new GunItem(new Item.Properties(),
            new GunStats(70f, 1, 0.012f, 220, 1, 30, 70, false, true, 22f, HISPANO_AMMO, ModSounds.RT20_FIRE, ModSounds.SNIPER_RELOAD)));
    public static final DeferredItem<GunItem> SNIPER = ITEMS.register("sniper", () -> new GunItem(new Item.Properties(),
            new GunStats(30f, 1, 0.05f, 160, 5, 30, 60, false, true, 8f, HEAVY_AMMO, ModSounds.SNIPER_FIRE, ModSounds.SNIPER_RELOAD)));

    // ── 총기 부착물 & 드론 ──
    /** v0.17 총기 파츠 10종 */
    public static final java.util.Map<com.tycooncraft.gun.GunPart, DeferredItem<com.tycooncraft.gun.GunPartItem>> GUN_PART_ITEMS = new java.util.EnumMap<>(com.tycooncraft.gun.GunPart.class);
    static {
        for (com.tycooncraft.gun.GunPart p : com.tycooncraft.gun.GunPart.values())
            GUN_PART_ITEMS.put(p, ITEMS.register("part_" + p.id, () -> new com.tycooncraft.gun.GunPartItem(p, new Item.Properties().stacksTo(16))));
    }
    public static final DeferredItem<Item> SILENCER = ITEMS.register("silencer", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<DroneItem> DRONE = ITEMS.register("drone", () -> new DroneItem(new Item.Properties(), 1));
    public static final DeferredItem<DroneItem> DRONE_MK2 = ITEMS.register("drone_mk2", () -> new DroneItem(new Item.Properties(), 2));
    public static final DeferredItem<Item> SILENCER_ADVANCED = ITEMS.register("silencer_advanced", () -> new Item(new Item.Properties().stacksTo(16)));

    // ── 신형 총기 ──
    public static final DeferredItem<GunItem> VSS = ITEMS.register("vss", () -> new GunItem(new Item.Properties(),
            new GunStats(7f, 1, 0.008f, 100, 10, 6, 40, false, true, 2.0f, LIGHT_AMMO, ModSounds.SILENCED_FIRE, ModSounds.RIFLE_RELOAD)));
    public static final DeferredItem<GunItem> DUAL_PISTOLS = ITEMS.register("dual_pistols", () -> new GunItem(new Item.Properties(),
            new GunStats(5.5f, 1, 0.032f, 40, 24, 2, 22, true, false, 1.3f, LIGHT_AMMO, ModSounds.PISTOL_FIRE, ModSounds.PISTOL_RELOAD)));
    public static final DeferredItem<RpgItem> RPG = ITEMS.register("rpg", () -> new RpgItem(new Item.Properties(),
            new GunStats(0f, 1, 0f, 0, 1, 20, 80, false, false, 5f, ModItems.ROCKET, ModSounds.RPG_FIRE, ModSounds.RIFLE_RELOAD)));
    public static final DeferredItem<Item> ROCKET = ITEMS.register("rocket", () -> new Item(new Item.Properties().stacksTo(16)));

    // ── v0.43 새 총 5종 ──
    /** 경기관총: 탄통 100발, 웅크리면 반동·퍼짐 절반 */
    public static final DeferredItem<GunItem> LMG = ITEMS.register("lmg", () -> new GunItem(new Item.Properties(),
            new GunStats(7.5f, 1, 0.03f, 90, 100, 3, 110, true, false, 1.5f, HEAVY_AMMO, ModSounds.LMG_FIRE, ModSounds.RIFLE_RELOAD)));
    /** 미니건: 1초 예열 뒤 초당 20발, 들고 있으면 느려짐 */
    public static final DeferredItem<com.tycooncraft.gun.MinigunItem> MINIGUN = ITEMS.register("minigun", () -> new com.tycooncraft.gun.MinigunItem(new Item.Properties(),
            new GunStats(4f, 1, 0.06f, 64, 200, 1, 160, true, false, 0.35f, HEAVY_AMMO, ModSounds.MINIGUN_FIRE, ModSounds.RIFLE_RELOAD)));
    /** 지정사수소총: 10발 반자동, 저배율 조준경 */
    public static final DeferredItem<GunItem> DMR = ITEMS.register("dmr", () -> new GunItem(new Item.Properties(),
            new GunStats(15f, 1, 0.006f, 140, 10, 7, 50, false, true, 3.5f, HEAVY_AMMO, ModSounds.DMR_FIRE, ModSounds.RIFLE_RELOAD)));
    /** 화염방사기: 연료통 1개 = 가득(10초), 사거리 9칸, 불을 붙임 */
    public static final DeferredItem<com.tycooncraft.gun.FlamethrowerItem> FLAMETHROWER = ITEMS.register("flamethrower", () -> new com.tycooncraft.gun.FlamethrowerItem(new Item.Properties(),
            new GunStats(2f, 1, 0.0f, 9, 200, 1, 60, true, false, 0f, ModItems.FUEL_CANISTER, ModSounds.FLAME_LOOP, ModSounds.RIFLE_RELOAD)));
    public static final DeferredItem<Item> TANK_SHELL = ITEMS.register("tank_shell", () -> new Item(new Item.Properties().stacksTo(16)));

    // ── 방탄 장비 & 낙하산 ──
    public static final DeferredItem<GearItem> VEST_1 = gear("vest_1", ModArmorMaterials.TACTICAL_LIGHT, ArmorItem.Type.CHESTPLATE, 15, "tooltip.tycooncraft.vest", 30);
    public static final DeferredItem<GearItem> VEST_2 = gear("vest_2", ModArmorMaterials.TACTICAL_MEDIUM, ArmorItem.Type.CHESTPLATE, 25, "tooltip.tycooncraft.vest", 35);
    public static final DeferredItem<GearItem> VEST_3 = gear("vest_3", ModArmorMaterials.TACTICAL_HEAVY, ArmorItem.Type.CHESTPLATE, 35, "tooltip.tycooncraft.vest", 40);
    public static final DeferredItem<GearItem> HELMET_1 = gear("helmet_1", ModArmorMaterials.TACTICAL_LIGHT, ArmorItem.Type.HELMET, 15, "tooltip.tycooncraft.helmet", 38);
    public static final DeferredItem<GearItem> HELMET_2 = gear("helmet_2", ModArmorMaterials.TACTICAL_MEDIUM, ArmorItem.Type.HELMET, 25, "tooltip.tycooncraft.helmet", 46);
    public static final DeferredItem<GearItem> HELMET_3 = gear("helmet_3", ModArmorMaterials.TACTICAL_HEAVY, ArmorItem.Type.HELMET, 35, "tooltip.tycooncraft.helmet", 54);
    // v0.17: 전술 바지·전투화 1~3단계
    public static final DeferredItem<GearItem> PANTS_1 = gear("pants_1", ModArmorMaterials.TACTICAL_LIGHT, ArmorItem.Type.LEGGINGS, 15, "tooltip.tycooncraft.pants", 6);
    public static final DeferredItem<GearItem> PANTS_2 = gear("pants_2", ModArmorMaterials.TACTICAL_MEDIUM, ArmorItem.Type.LEGGINGS, 25, "tooltip.tycooncraft.pants", 7);
    public static final DeferredItem<GearItem> PANTS_3 = gear("pants_3", ModArmorMaterials.TACTICAL_HEAVY, ArmorItem.Type.LEGGINGS, 35, "tooltip.tycooncraft.pants", 8);
    public static final DeferredItem<GearItem> BOOTS_1 = gear("boots_1", ModArmorMaterials.TACTICAL_LIGHT, ArmorItem.Type.BOOTS, 15, "tooltip.tycooncraft.boots", 4, 15);
    public static final DeferredItem<GearItem> BOOTS_2 = gear("boots_2", ModArmorMaterials.TACTICAL_MEDIUM, ArmorItem.Type.BOOTS, 25, "tooltip.tycooncraft.boots", 5, 20);
    public static final DeferredItem<GearItem> BOOTS_3 = gear("boots_3", ModArmorMaterials.TACTICAL_HEAVY, ArmorItem.Type.BOOTS, 35, "tooltip.tycooncraft.boots", 6, 25);
    // 중장갑 세트 (4종)
    public static final DeferredItem<com.tycooncraft.gear.PoliceShieldItem> POLICE_SHIELD = ITEMS.register("police_shield",
            () -> new com.tycooncraft.gear.PoliceShieldItem(new Item.Properties().durability(1200).attributes(com.tycooncraft.gear.PoliceShieldItem.attributes())));
    public static final DeferredItem<GearItem> HELMET_4 = gear("helmet_4", ModArmorMaterials.JUGGERNAUT, ArmorItem.Type.HELMET, 45, "tooltip.tycooncraft.helmet", 62);
    public static final DeferredItem<GearItem> VEST_4 = gear("vest_4", ModArmorMaterials.JUGGERNAUT, ArmorItem.Type.CHESTPLATE, 45, "tooltip.tycooncraft.vest", 45);
    public static final DeferredItem<GearItem> JUGGERNAUT_LEGGINGS = gear("juggernaut_leggings", ModArmorMaterials.JUGGERNAUT, ArmorItem.Type.LEGGINGS, 45, "tooltip.tycooncraft.jugg_legs", 9);
    public static final DeferredItem<GearItem> COMBAT_BOOTS = gear("combat_boots", ModArmorMaterials.JUGGERNAUT, ArmorItem.Type.BOOTS, 45, "tooltip.tycooncraft.jugg_boots", 7);
    public static final DeferredItem<GearItem> PARACHUTE = ITEMS.register("parachute", () -> new GearItem(ModArmorMaterials.PARACHUTE, ArmorItem.Type.LEGGINGS,
            new Item.Properties().stacksTo(1), "tooltip.tycooncraft.parachute"));

    // ── 보스 소환 & 스폰알 ──
    // v0.12: 유황, 수류탄, 자동 굴착기
    public static final DeferredItem<com.tycooncraft.gun.GrenadeItem> FRAG_GRENADE = ITEMS.register("frag_grenade",
            () -> new com.tycooncraft.gun.GrenadeItem(new Item.Properties(), "tooltip.tycooncraft.frag_grenade"));
    public static final DeferredItem<com.tycooncraft.gun.GrenadeItem> FLASH_GRENADE = ITEMS.register("flash_grenade",
            () -> new com.tycooncraft.gun.GrenadeItem(new Item.Properties(), "tooltip.tycooncraft.flash_grenade"));
    public static final DeferredItem<com.tycooncraft.gun.GrenadeItem> SMOKE_GRENADE = ITEMS.register("smoke_grenade",
            () -> new com.tycooncraft.gun.GrenadeItem(new Item.Properties(), "tooltip.tycooncraft.smoke_grenade"));
    public static final DeferredItem<Item> VENOM_SPIT = ITEMS.registerSimpleItem("venom_spit");
    public static final DeferredItem<Item> WHEEL = ITEMS.registerSimpleItem("wheel");
    // v0.43.30 자동 굴착기 되살림
    public static final DeferredItem<Item> DRILL_HEAD = ITEMS.registerSimpleItem("drill_head");
    public static final DeferredItem<com.tycooncraft.miner.AutoMinerItem> AUTO_MINER = ITEMS.register("auto_miner",
            () -> new com.tycooncraft.miner.AutoMinerItem(new Item.Properties()));

    // v0.43.48 의료품
    public static final DeferredItem<com.tycooncraft.gear.MedicalItem> BANDAGE = ITEMS.register("bandage", () -> new com.tycooncraft.gear.MedicalItem(new Item.Properties().stacksTo(16), com.tycooncraft.gear.MedicalItem.Kind.BANDAGE));
    public static final DeferredItem<com.tycooncraft.gear.MedicalItem> MEDKIT = ITEMS.register("medkit", () -> new com.tycooncraft.gear.MedicalItem(new Item.Properties().stacksTo(4), com.tycooncraft.gear.MedicalItem.Kind.MEDKIT));
    public static final DeferredItem<com.tycooncraft.gear.MedicalItem> PAINKILLER = ITEMS.register("painkiller", () -> new com.tycooncraft.gear.MedicalItem(new Item.Properties().stacksTo(8), com.tycooncraft.gear.MedicalItem.Kind.PAINKILLER));
    // v0.43.50 총 도색 스프레이
    public static final DeferredItem<com.tycooncraft.gear.SprayCanItem> SPRAY_DESERT = spray("desert"), SPRAY_WOODLAND = spray("woodland"), SPRAY_ARCTIC = spray("arctic"),
            SPRAY_CRIMSON = spray("crimson"), SPRAY_GOLD = spray("gold"), SPRAY_CARBON = spray("carbon"), SPRAY_REMOVER = spray("");

    private static DeferredItem<com.tycooncraft.gear.SprayCanItem> spray(String skin) {
        return ITEMS.register("spray_" + (skin.isEmpty() ? "remover" : skin), () -> new com.tycooncraft.gear.SprayCanItem(new Item.Properties().stacksTo(16), skin));
    }

    public static final DeferredItem<com.tycooncraft.gear.MedicalItem> SPLINT = ITEMS.register("splint", () -> new com.tycooncraft.gear.MedicalItem(new Item.Properties().stacksTo(4), com.tycooncraft.gear.MedicalItem.Kind.SPLINT));
    public static final DeferredItem<com.tycooncraft.gear.ChainsawItem> CHAINSAW = ITEMS.register("chainsaw", () -> new com.tycooncraft.gear.ChainsawItem(new Item.Properties().durability(600)
            .attributes(com.tycooncraft.gear.ChainsawItem.attributes())));
    public static final DeferredItem<FlareItem> CARTEL_FLARE = ITEMS.register("cartel_flare", () -> new FlareItem(new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> ENFORCER_EGG = ITEMS.register("gang_enforcer_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.ENFORCER, 0x141418, 0x6A0E10, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BRUTE_EGG = ITEMS.register("gang_brute_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BRUTE, 0x2A1430, 0xE04020, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MARKSMAN_EGG = ITEMS.register("gang_marksman_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.MARKSMAN, 0x26301C, 0xC8B060, new Item.Properties()));
    /** v0.29 언더시티 갱단 금고 열쇠 (1회용) */
    public static final DeferredItem<Item> UNDERCITY_KEY = ITEMS.register("undercity_key",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack st, TooltipContext ctx, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) {
                    tip.add(net.minecraft.network.chat.Component.translatable("tooltip.tycooncraft.undercity_key").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    /** v0.43.25 카르텔 보스가 떨어뜨리는 카르텔 금고 열쇠 (본거지 보스 홀 금고실의 카르텔 금고를 한 번 엶) */
    public static final DeferredItem<Item> CARTEL_KEY = ITEMS.register("cartel_key",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack st, TooltipContext ctx, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) {
                    tip.add(net.minecraft.network.chat.Component.translatable("tooltip.tycooncraft.cartel_key").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    public static final DeferredItem<BlockItem> LOCKED_CHEST = ITEMS.registerSimpleBlockItem(ModBlocks.LOCKED_CHEST);
    public static final DeferredItem<DeferredSpawnEggItem> GANGSTER_EGG = ITEMS.register("gangster_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GANGSTER, 0x1C1C20, 0xB01E22, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MERCENARY_EGG = ITEMS.register("mercenary_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.MERCENARY, 0x56603E, 0x2A2C26, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> OUTLAW_EGG = ITEMS.register("outlaw_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.OUTLAW, 0xA0221E, 0x6E4A28, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SPIDER_EGG = ITEMS.register("mutant_spider_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.MUTANT_SPIDER, 0x361214, 0x5ADC46, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BOSS_EGG = ITEMS.register("cartel_boss_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.CARTEL_BOSS, 0xE8E6DE, 0xAA1A1E, new Item.Properties()));

    public static final DeferredItem<DeferredSpawnEggItem> GANG_TRUCK_EGG = ITEMS.register("gang_truck_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GANG_TRUCK, 0x1E1D1C, 0xA81414, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GOLEM_EGG = ITEMS.register("destroyer_golem_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.DESTROYER_GOLEM, 0x565C64, 0xE0B020, new Item.Properties()));
    // 보스 전리품 (판매용)
    public static final DeferredItem<com.tycooncraft.mech.ProtoDestroyerItem> PROTO_DESTROYER = ITEMS.register("proto_destroyer",
            () -> new com.tycooncraft.mech.ProtoDestroyerItem(new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<Item> DESTROYER_CORE = ITEMS.register("destroyer_core", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    // ── 탈것 & 연료 ──
    // ── v0.16 산업 아이템 50종 ──
    public static final DeferredItem<Item> RUBBER = ITEMS.registerSimpleItem("rubber");

    public static final DeferredItem<Item> FUEL_CANISTER = ITEMS.registerSimpleItem("fuel_canister");
    public static final DeferredItem<VehicleItem> TRUCK = ITEMS.register("truck",   // v0.43.49
            () -> new VehicleItem(new Item.Properties(), ModEntities.TRUCK, false, "tooltip.tycooncraft.truck"));
    public static final DeferredItem<com.tycooncraft.vehicle.VehicleKitItem> KIT_SPIKES = ITEMS.register("vehicle_spikes",
            () -> new com.tycooncraft.vehicle.VehicleKitItem(new Item.Properties().stacksTo(1), com.tycooncraft.vehicle.VehicleEntity.KIT_SPIKES, "tooltip.tycooncraft.kit_spikes"));
    public static final DeferredItem<com.tycooncraft.vehicle.VehicleKitItem> KIT_PLATES = ITEMS.register("vehicle_plating",
            () -> new com.tycooncraft.vehicle.VehicleKitItem(new Item.Properties().stacksTo(1), com.tycooncraft.vehicle.VehicleEntity.KIT_PLATES, "tooltip.tycooncraft.kit_plates"));
    public static final DeferredItem<com.tycooncraft.vehicle.VehicleKitItem> KIT_BULLBAR = ITEMS.register("vehicle_bullbar",
            () -> new com.tycooncraft.vehicle.VehicleKitItem(new Item.Properties().stacksTo(1), com.tycooncraft.vehicle.VehicleEntity.KIT_BULLBAR, "tooltip.tycooncraft.kit_bullbar"));
    public static final DeferredItem<VehicleItem> CAR = ITEMS.register("car",
            () -> new VehicleItem(new Item.Properties(), ModEntities.CAR, false, "tooltip.tycooncraft.car"));
    // v0.43.68 승용차
    public static final DeferredItem<VehicleItem> CAR_MINI = ITEMS.register("car_mini", () -> new VehicleItem(new Item.Properties(), ModEntities.CAR_MINI, false, "tooltip.tycooncraft.car_mini")),
            CAR_LUX = ITEMS.register("car_lux", () -> new VehicleItem(new Item.Properties(), ModEntities.CAR_LUX, false, "tooltip.tycooncraft.car_lux")),
            SUV = ITEMS.register("suv", () -> new VehicleItem(new Item.Properties(), ModEntities.SUV, false, "tooltip.tycooncraft.suv")),
            PICKUP = ITEMS.register("pickup", () -> new VehicleItem(new Item.Properties(), ModEntities.PICKUP, false, "tooltip.tycooncraft.pickup"));
    // v0.43.71 세단 모양 스킨 키트
    public static final DeferredItem<com.tycooncraft.vehicle.CarSkinKitItem> SKIN_KIT_MINI_CROSS = skinKit("mini_cross", "car_mini"),
            SKIN_KIT_CAR_WAGON = skinKit("car_wagon", "car"),
            SKIN_KIT_LUX_SPORT = skinKit("lux_sport", "car_lux"),
            SKIN_KIT_LUX_WEDGE = skinKit("lux_wedge", "car_lux");

    private static DeferredItem<com.tycooncraft.vehicle.CarSkinKitItem> skinKit(String skin, String target) {
        return ITEMS.register("skin_kit_" + skin, () -> new com.tycooncraft.vehicle.CarSkinKitItem(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON), target, skin));
    }
    public static final DeferredItem<VehicleItem> HELL_BIKE = ITEMS.register("hell_bike",
            () -> new VehicleItem(new Item.Properties().fireResistant(), ModEntities.HELL_BIKE, false, "tooltip.tycooncraft.hell_bike"));
    public static final DeferredItem<VehicleItem> LOCOMOTIVE = ITEMS.register("locomotive",
            () -> new VehicleItem(new Item.Properties(), ModEntities.LOCOMOTIVE, true, "tooltip.tycooncraft.locomotive"));
    public static final DeferredItem<VehicleItem> TANK = ITEMS.register("tank",
            () -> new VehicleItem(new Item.Properties(), ModEntities.TANK, false, "tooltip.tycooncraft.tank"));
    public static final DeferredItem<VehicleItem> FIGHTER_JET = ITEMS.register("fighter_jet",
            () -> new VehicleItem(new Item.Properties(), ModEntities.FIGHTER_JET, false, "tooltip.tycooncraft.fighter_jet"));
    public static final DeferredItem<VehicleItem> HELICOPTER = ITEMS.register("helicopter",
            () -> new VehicleItem(new Item.Properties(), ModEntities.HELICOPTER, false, "tooltip.tycooncraft.helicopter"));

    // ── 블록 아이템 ──
    public static final DeferredItem<BlockItem> SELL_STATION = ITEMS.registerSimpleBlockItem(ModBlocks.SELL_STATION);
    public static final DeferredItem<BlockItem> HDX = ITEMS.registerSimpleBlockItem(ModBlocks.HDX);
    public static final DeferredItem<BlockItem> EXCHANGE = ITEMS.registerSimpleBlockItem(ModBlocks.EXCHANGE);
    public static final DeferredItem<BlockItem> GUN_WORKBENCH = ITEMS.registerSimpleBlockItem(ModBlocks.GUN_WORKBENCH);
    // v0.43.63 차량 제작기 + 차량 전용 부품
    public static final DeferredItem<BlockItem> VEHICLE_WORKBENCH = ITEMS.registerSimpleBlockItem(ModBlocks.VEHICLE_WORKBENCH);
    public static final DeferredItem<Item> CHASSIS_FRAME = ITEMS.registerSimpleItem("chassis_frame"), SUSPENSION = ITEMS.registerSimpleItem("suspension"),
            TRANSMISSION = ITEMS.registerSimpleItem("transmission"), ECU = ITEMS.registerSimpleItem("ecu"), HEAVY_ENGINE = ITEMS.registerSimpleItem("heavy_engine"),
            ARMORED_GLASS = ITEMS.registerSimpleItem("armored_glass"), TANK_TRACK = ITEMS.registerSimpleItem("tank_track"), ROTOR = ITEMS.registerSimpleItem("rotor"),
            JET_ENGINE = ITEMS.registerSimpleItem("jet_engine", new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> CONVEYOR = ITEMS.registerSimpleBlockItem(ModBlocks.CONVEYOR);
    public static final DeferredItem<BlockItem> CHECKPOINT = ITEMS.register("checkpoint", () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.CHECKPOINT.get(), new Item.Properties()) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack st, TooltipContext ctx, java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag f) {
            tip.add(net.minecraft.network.chat.Component.translatable("tooltip.tycooncraft.checkpoint").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });
    public static final DeferredItem<BlockItem> SLOPE_CONVEYOR = ITEMS.registerSimpleBlockItem(ModBlocks.SLOPE_CONVEYOR);
    public static final DeferredItem<BlockItem> SHIP_MOTOR = ITEMS.registerSimpleBlockItem(ModBlocks.SHIP_MOTOR);
    public static final DeferredItem<BlockItem> SHIP_CORE_ENGINE = ITEMS.registerSimpleBlockItem(ModBlocks.SHIP_CORE_ENGINE);
    public static final DeferredItem<BlockItem> SHIP_BOOSTER = ITEMS.registerSimpleBlockItem(ModBlocks.SHIP_BOOSTER);
    public static final DeferredItem<BlockItem> SETTER = ITEMS.registerSimpleBlockItem(ModBlocks.SETTER);
    public static final DeferredItem<BlockItem> SHIP_HELM = ITEMS.registerSimpleBlockItem(ModBlocks.SHIP_HELM);
    public static final DeferredItem<BlockItem> ADVANCED_HELM = ITEMS.registerSimpleBlockItem(ModBlocks.ADVANCED_HELM);
    public static final DeferredItem<BlockItem> SHIP_FLOAT = ITEMS.registerSimpleBlockItem(ModBlocks.SHIP_FLOAT);
    public static final DeferredItem<BlockItem> EMP_GENERATOR = ITEMS.registerSimpleBlockItem(ModBlocks.EMP_GENERATOR);
    public static final DeferredItem<BlockItem> LIFT_UP = ITEMS.registerSimpleBlockItem(ModBlocks.LIFT_UP);
    public static final DeferredItem<BlockItem> LIFT_DOWN = ITEMS.registerSimpleBlockItem(ModBlocks.LIFT_DOWN);
    public static final DeferredItem<BlockItem> BROKEN_MACHINE = ITEMS.registerSimpleBlockItem(ModBlocks.BROKEN_MACHINE);
    public static final DeferredItem<BlockItem> HQ_GOLD = ITEMS.registerSimpleBlockItem(ModBlocks.HQ_GOLD);
    public static final DeferredItem<BlockItem> HQ_IRON = ITEMS.registerSimpleBlockItem(ModBlocks.HQ_IRON);
    public static final DeferredItem<BlockItem> HQ_EMERALD = ITEMS.registerSimpleBlockItem(ModBlocks.HQ_EMERALD);
    public static final DeferredItem<BlockItem> HQ_RAW_IRON = ITEMS.registerSimpleBlockItem(ModBlocks.HQ_RAW_IRON);
    public static final DeferredItem<BlockItem> HQ_COAL = ITEMS.registerSimpleBlockItem(ModBlocks.HQ_COAL);
    public static final DeferredItem<BlockItem> TURRET = ITEMS.registerSimpleBlockItem(ModBlocks.TURRET);
    public static final DeferredItem<BlockItem> CIWS = ITEMS.registerSimpleBlockItem(ModBlocks.CIWS);
    // v0.42 탄도 미사일
    public static final DeferredItem<Item> COMPRESSED_HDX = ITEMS.registerSimpleItem("compressed_hdx");
    public static final DeferredItem<Item> MISSILE_EXPLOSIVE = ITEMS.register("missile_explosive", () -> new Item(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<com.tycooncraft.missile.MissileItem> MISSILE = ITEMS.register("missile",
            () -> new com.tycooncraft.missile.MissileItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<BlockItem> MISSILE_LAUNCHER = ITEMS.register("missile_launcher",
            () -> new BlockItem(ModBlocks.MISSILE_LAUNCHER.get(), new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<Item> BLACK_MARKET_PASS = ITEMS.register("black_market_pass",
            () -> new Item(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<BlockItem> MANHOLE = ITEMS.registerSimpleBlockItem(ModBlocks.MANHOLE);
    public static final DeferredItem<com.tycooncraft.blackmarket.MissionItem> SMUGGLE_PACKAGE = ITEMS.register("smuggle_package",
            () -> new com.tycooncraft.blackmarket.MissionItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), true));
    public static final DeferredItem<com.tycooncraft.blackmarket.MissionItem> STOLEN_CARGO = ITEMS.register("stolen_cargo",
            () -> new com.tycooncraft.blackmarket.MissionItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false));
    public static final DeferredItem<com.tycooncraft.ship.DroneBayItem> DRONE_SWARM = ITEMS.register("drone_swarm",
            () -> new com.tycooncraft.ship.DroneBayItem(ModBlocks.DRONE_SWARM.get(), new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<com.tycooncraft.mech.ProtoDestroyerItem> PROTO_SCOUT = ITEMS.register("proto_scout",
            () -> new com.tycooncraft.mech.ProtoDestroyerItem(new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC), true));
    public static final DeferredItem<Item> SCOUT_CORE = ITEMS.register("scout_core", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> FLIGHT_CORE = ITEMS.register("flight_core", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SCOUT_DESTROYER_EGG = ITEMS.register("scout_destroyer_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.SCOUT_DESTROYER, 0x2A2D33, 0xE83020, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> AERIAL_DESTROYER_EGG = ITEMS.register("aerial_destroyer_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.AERIAL_DESTROYER, 0x4A4F58, 0x30C0FF, new Item.Properties()));
    public static final DeferredItem<BlockItem> CCTV = ITEMS.registerSimpleBlockItem(ModBlocks.CCTV);
    public static final DeferredItem<BlockItem> CCTV_SCREEN = ITEMS.registerSimpleBlockItem(ModBlocks.CCTV_SCREEN);

    private static DeferredItem<GearItem> gear(String name, net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> mat, ArmorItem.Type type,
                                               int durability, String tip, Object... pct) {
        Item.Properties props = new Item.Properties().durability(type.getDurability(durability));
        if (mat == ModArmorMaterials.JUGGERNAUT) props = props.fireResistant();   // v0.43.19: 중장갑은 네더라이트처럼 용암·불에 안 탐
        final Item.Properties fp = props;
        return ITEMS.register(name, () -> new GearItem(mat, type, fp, tip, pct));
    }

    private static DeferredItem<CoinItem> coin(String name, long value) {
        return ITEMS.register(name, () -> new CoinItem(new Item.Properties(), value));
    }

    private ModItems() {}
}
