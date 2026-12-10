package com.tycooncraft.world;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.util.Mth;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;
import java.util.Optional;

/**
 * 구조물 생성: 작동하는 공장 / 상인 마을 / 폐공장.
 * 좌표는 origin 기준 (x 동쪽, z 남쪽, y=0 이 지면 위 첫 칸, y=-1 이 바닥)
 */
public final class StructureBuilder {
    public static final ResourceKey<LootTable> VILLAGE_CHEST = loot("chests/tycoon_village");
    public static final ResourceKey<LootTable> RUIN_CHEST = loot("chests/abandoned_factory");
    public static final ResourceKey<LootTable> GANG_VAULT = loot("chests/gang_vault");
    public static final ResourceKey<LootTable> GANG_SUPPLY = loot("chests/gang_supply");

    private final net.minecraft.world.level.WorldGenLevel level;
    private final BlockPos origin;
    private final RandomSource random;
    /** 월드 생성 중이면 지금 만드는 청크 영역 (그 밖은 건드리지 않음), 즉석 건설이면 null */
    @org.jetbrains.annotations.Nullable
    private final net.minecraft.world.level.levelgen.structure.BoundingBox clip;
    /** 이번 건설에서 놓은 블록 (청크 밖 블록도 기억 → 모든 청크에서 같은 결정을 내림) */
    private final java.util.Map<BlockPos, BlockState> placed = new java.util.HashMap<>();

    private StructureBuilder(ServerLevel level, BlockPos origin) {
        this(level, origin, level.getRandom(), null);
    }

    private StructureBuilder(net.minecraft.world.level.WorldGenLevel level, BlockPos origin, RandomSource random,
                             @org.jetbrains.annotations.Nullable net.minecraft.world.level.levelgen.structure.BoundingBox clip) {
        this.level = level;
        this.origin = origin;
        this.random = random;
        this.clip = clip;
    }

    /** 월드 생성용: 같은 seed 로 청크마다 다시 돌려도 결과가 똑같다 */
    public static void generate(String kind, net.minecraft.world.level.WorldGenLevel level, BlockPos origin, long seed,
                                net.minecraft.world.level.levelgen.structure.BoundingBox clip) {
        StructureBuilder b = new StructureBuilder(level, origin, RandomSource.create(seed), clip);
        if (kind.equals("village")) b.buildVillage();
        else if (kind.equals("hideout")) b.buildHideout();
        else b.buildRuin();
    }

    /** 월드 생성된 마을: 시작 청크가 로딩되면 상인만 배치 */
    public static void spawnVillageTraders(ServerLevel level, BlockPos origin) {
        new StructureBuilder(level, origin).traders();
    }

    /** v0.25.0 경비병: 큰 마을(64)은 입구 4곳+광장 2곳, 옛 마을(32)은 가운데 3명. 모자란 만큼만 채움 */
    public static int spawnGuards(ServerLevel level, BlockPos origin, int size) {
        int[][] spots = size >= 60 ? new int[][]{{31, 4}, {31, 59}, {4, 31}, {59, 31}, {26, 30}, {37, 33}} : new int[][]{{16, 8}, {16, 24}, {8, 16}};
        BlockPos center = origin.offset(size / 2, 0, size / 2);
        var box = new net.minecraft.world.phys.AABB(origin).expandTowards(size, 12, size).inflate(4);
        int have = level.getEntitiesOfClass(com.tycooncraft.village.VillageGuard.class, box).size(), made = 0;
        for (int i = have; i < spots.length; i++) {
            BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.offset(spots[i][0], 0, spots[i][1]));
            var g = com.tycooncraft.registry.ModEntities.VILLAGE_GUARD.get().create(level);
            if (g == null) continue;
            g.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
            g.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
            g.setHome(new BlockPos(center.getX(), p.getY(), center.getZ()));
            level.addFreshEntity(g);
            made++;
        }
        return made;
    }

    private boolean inside(BlockPos p) {
        return clip == null || clip.isInside(p);
    }

    private BlockState get(int x, int y, int z) {
        BlockPos p = at(x, y, z);
        BlockState s = placed.get(p);
        if (s != null) return s;
        return inside(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, TycoonCraft.id(path));
    }

    // ── 기본 도구 ──

    private BlockPos at(int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    private void set(int x, int y, int z, BlockState state) {
        BlockPos p = at(x, y, z);
        placed.put(p, state);
        if (inside(p)) level.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(x, y, z, state);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        fill(x1, y1, z1, x2, y2, z2, block.defaultBlockState());
    }

    /** 속이 빈 상자 (벽·바닥·천장) */
    private void hollow(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) {
                    boolean edge = x == x1 || x == x2 || y == y1 || y == y2 || z == z1 || z == z2;
                    set(x, y, z, edge ? block.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
    }

    /** 빈 곳(공기·물)만 채우기 = 기초 */
    private void foundation(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) {
                    BlockState s = get(x, y, z);
                    if (s.isAir() || s.liquid() || s.canBeReplaced()) set(x, y, z, block);
                }
    }

    private void chest(int x, int y, int z, Direction facing, ResourceKey<LootTable> table) {
        set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        long lootSeed = random.nextLong();
        if (table != null && inside(at(x, y, z)) && level.getBlockEntity(at(x, y, z)) instanceof ChestBlockEntity chest) {
            chest.setLootTable(table, lootSeed);
        }
    }

    private <T extends Mob> T spawnMob(EntityType<T> type, int x, int y, int z) {
        return spawnMob(type, x, y, z, null);
    }

    private <T extends Mob> T spawnMob(EntityType<T> type, int x, int y, int z, java.util.function.Consumer<T> before) {
        BlockPos p = at(x, y, z);
        float yaw = random.nextFloat() * 360;
        if (!inside(p)) return null;
        T mob = type.create(level.getLevel());
        if (mob == null) return null;
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
        mob.setPersistenceRequired();
        if (before != null) before.accept(mob);
        level.addFreshEntityWithPassengers(mob);      // 트럭처럼 승무원을 태운 몹도 함께
        return mob;
    }

    /** v0.43.66 상인 템플릿의 "적어 둔 금액" (예전 동전 액면가). 실제 값은 traderStock 이 가격표·×ECON 으로 매김 */
    record Face(long won) {}

    private static final java.util.Map<MerchantOffer, Long> FACE = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** 템플릿에 적어 둔 금액 (동전 액면가 합) */
    public static long face(MerchantOffer o) {
        Long f = FACE.get(o);
        if (f != null) return f;
        return com.tycooncraft.economy.Coins.valueOf(o.getResult()) + com.tycooncraft.economy.Coins.valueOf(o.getCostA());
    }

    private static MerchantOffer tagged(MerchantOffer o, long won) {
        FACE.put(o, won);
        return o;
    }

    private static ItemCost placeholder() {
        return new ItemCost(ModItems.COIN_GOLD.get(), 1);
    }

    private static MerchantOffer offer(Face cost, int costCount, Item result, int count) {
        return tagged(new MerchantOffer(placeholder(), Optional.empty(), new ItemStack(result, count), Integer.MAX_VALUE, 0, 0f), cost.won() * costCount);
    }

    private static MerchantOffer offer(Item cost, int costCount, Face result, int count) {
        return tagged(new MerchantOffer(new ItemCost(cost, costCount), Optional.empty(), new ItemStack(ModItems.COIN_GOLD.get()), Integer.MAX_VALUE, 0, 0f),
                result.won() * count);
    }

    private static MerchantOffer offer(Face cost, int costCount, Face costB, int costBCount, Item result, int count) {
        return tagged(new MerchantOffer(placeholder(), Optional.empty(), new ItemStack(result, count), Integer.MAX_VALUE, 0, 0f),
                cost.won() * costCount + costB.won() * costBCount);
    }

    private static MerchantOffer potion(Face cost, int n, net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> p) {
        return tagged(new MerchantOffer(placeholder(), Optional.empty(),
                net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, p), Integer.MAX_VALUE, 0, 0f), cost.won() * n);
    }

    private static MerchantOffer offer(Item cost, int costCount, Item result, int count) {
        return new MerchantOffer(new ItemCost(cost, costCount), Optional.empty(), new ItemStack(result, count), Integer.MAX_VALUE, 0, 0f);
    }

    private static MerchantOffer offer(Item cost, int costCount, Item costB, int costBCount, Item result, int count) {
        return new MerchantOffer(new ItemCost(cost, costCount), Optional.of(new ItemCost(costB, costBCount)),
                new ItemStack(result, count), Integer.MAX_VALUE, 0, 0f);
    }

    /** 무적·고정·사라지지 않는 상인 */
    private void trader(int x, int y, int z, String nameKey, VillagerProfession profession, List<MerchantOffer> offers) {
        BlockPos p = at(x, y, z);
        if (!inside(p)) return;
        Villager v = EntityType.VILLAGER.create(level.getLevel());
        if (v == null) return;
        v.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        v.setVillagerData(v.getVillagerData().setProfession(profession).setLevel(5));
        v.setVillagerXp(250);
        com.tycooncraft.economy.VillagerCoins.setOffers(v, offers);   // overrideOffers 는 클라이언트용(서버에선 아무것도 안 함)
        v.getPersistentData().putLong("tycooncraft_stock_day", level.getLevel().getDayTime() / 24000L);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistenceRequired();
        v.setCustomName(Component.translatable(nameKey).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        v.getPersistentData().putString("tycooncraft_trader", nameKey);
        v.setCustomNameVisible(true);
        level.addFreshEntity(v);
    }

    // ── 공장 ──

    private void factoryShell() {
        fill(0, 0, 0, 22, 9, 14, Blocks.AIR);
        foundation(0, -5, 0, 22, -2, 14, Blocks.STONE_BRICKS);
        hollow(0, -1, 0, 22, 7, 14, Blocks.STONE_BRICKS);
        fill(1, -1, 1, 21, -1, 13, Blocks.POLISHED_ANDESITE);
        for (int x : new int[]{0, 6, 11, 16, 22}) {
            fill(x, 0, 0, x, 6, 0, Blocks.DEEPSLATE_BRICKS);
            fill(x, 0, 14, x, 6, 14, Blocks.DEEPSLATE_BRICKS);
        }
        for (int[] seg : new int[][]{{1, 5}, {7, 10}, {12, 15}, {17, 21}}) {
            fill(seg[0], 2, 0, seg[1], 4, 0, Blocks.GLASS);
            fill(seg[0], 2, 14, seg[1], 4, 14, Blocks.GLASS);
        }
        fill(0, 0, 6, 0, 2, 8, Blocks.AIR);
        fill(0, 8, 0, 22, 8, 14, Blocks.DEEPSLATE_TILE_SLAB);
        for (int z : new int[]{5, 9}) fill(1, -1, z, 12, -1, z, Blocks.YELLOW_CONCRETE);
        fill(14, -1, 2, 21, -1, 12, Blocks.SMOOTH_STONE);
    }

    /** 폐공장: 무너지고 고장난 공장 + 재료 상자 + 몹·스포너 */
    public static void ruin(ServerLevel level, BlockPos origin) {
        new StructureBuilder(level, origin).buildRuin();
    }

    private void buildRuin() {
        StructureBuilder b = this;
        RandomSource r = b.random;
        b.factoryShell();

        // 낡은 벽
        for (int i = 0; i < 90; i++) {
            int side = r.nextInt(4);
            int x = side < 2 ? r.nextInt(23) : (side == 2 ? 0 : 22);
            int z = side < 2 ? (side == 0 ? 0 : 14) : r.nextInt(15);
            b.set(x, r.nextInt(8), z, r.nextBoolean() ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS);
        }
        // 깨진 창문·벽 구멍
        for (int x = 0; x <= 22; x++) for (int y = 2; y <= 4; y++) for (int z : new int[]{0, 14})
            if (b.get(x, y, z).is(Blocks.GLASS)) b.set(x, y, z, r.nextFloat() < 0.3f ? Blocks.GLASS : Blocks.AIR);
        // 무너진 지붕 + 잔해
        for (int i = 0; i < 6; i++) {
            int x = 2 + r.nextInt(17), z = 2 + r.nextInt(9), w = 1 + r.nextInt(3), d = 1 + r.nextInt(3);
            b.fill(x, 7, z, x + w, 8, z + d, Blocks.AIR);
            b.fill(x, 0, z, x + w, 0, z + d, r.nextBoolean() ? Blocks.GRAVEL : Blocks.COBBLESTONE);
        }
        // 바닥 파손
        Block[] cracks = {Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.MOSSY_COBBLESTONE, Blocks.COARSE_DIRT};
        for (int i = 0; i < 40; i++) b.set(1 + r.nextInt(21), -1, 1 + r.nextInt(13), cracks[r.nextInt(cracks.length)]);
        // 거미줄
        for (int i = 0; i < 28; i++) b.set(1 + r.nextInt(21), 3 + r.nextInt(4), 1 + r.nextInt(13), Blocks.COBWEB);

        // 고장난 라인
        for (int z : new int[]{3, 7, 11}) {
            for (int x = 2; x <= 11; x++) {
                float f = r.nextFloat();
                if (x % 2 == 1) b.set(x, 0, z, f < 0.75f ? ModBlocks.BROKEN_MACHINE.get() : Blocks.AIR);
                else b.set(x, 0, z, f < 0.6f ? Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST)
                        : Blocks.AIR.defaultBlockState());
            }
        }
        b.set(17, 0, 7, ModBlocks.BROKEN_MACHINE.get());
        b.set(18, 0, 7, ModBlocks.BROKEN_MACHINE.get());
        b.set(15, 0, 2, Blocks.CHIPPED_ANVIL);
        b.set(15, 0, 12, Blocks.DAMAGED_ANVIL);
        for (int[] p : new int[][]{{4, 3}, {11, 7}, {18, 11}}) b.set(p[0], 7, p[1], Blocks.REDSTONE_LAMP);

        // 재료 상자
        b.chest(17, 0, 2, Direction.SOUTH, RUIN_CHEST);
        b.chest(19, 0, 2, Direction.SOUTH, RUIN_CHEST);
        b.chest(20, 0, 12, Direction.NORTH, RUIN_CHEST);
        b.chest(13, 0, 7, Direction.WEST, RUIN_CHEST);

        // 스포너 + 몹
        b.spawner(7, 0, 5, EntityType.ZOMBIE);
        b.spawner(18, 0, 9, EntityType.SKELETON);
        b.spawnMob(EntityType.ZOMBIE, 4, 0, 4);
        b.spawnMob(EntityType.ZOMBIE, 9, 0, 9);
        b.spawnMob(EntityType.ZOMBIE, 14, 0, 6);
        b.spawnMob(EntityType.SKELETON, 18, 0, 4);
        b.spawnMob(EntityType.SKELETON, 6, 0, 12);
        b.spawnMob(EntityType.SPIDER, 12, 0, 10);
        b.spawnMob(EntityType.HUSK, 20, 0, 9);

        // 지하실 (40%): 사다리로 내려가면 파괴수 골렘이 기다림
        if (forceBasement || r.nextFloat() < BASEMENT_CHANCE) b.basement(r);
    }

    public static final float BASEMENT_CHANCE = 0.4f;
    public static boolean forceBasement;

    private void basement(RandomSource r) {
        if (origin.getY() - 14 <= level.getMinBuildHeight()) return;   // 땅이 너무 얕음 (평지 월드 등)
        hollow(2, -13, 1, 20, -5, 13, Blocks.DEEPSLATE_BRICKS);
        fill(3, -12, 2, 19, -6, 12, Blocks.AIR);
        fill(3, -13, 2, 19, -13, 12, Blocks.POLISHED_DEEPSLATE);
        for (int i = 0; i < 30; i++) set(3 + r.nextInt(17), -13, 2 + r.nextInt(11), r.nextBoolean() ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.COBBLED_DEEPSLATE);
        for (int i = 0; i < 25; i++) {
            int side = r.nextInt(4);
            int x = side < 2 ? 2 + r.nextInt(19) : (side == 2 ? 2 : 20);
            int z = side < 2 ? (side == 0 ? 1 : 13) : 1 + r.nextInt(13);
            set(x, -12 + r.nextInt(7), z, Blocks.CRACKED_DEEPSLATE_BRICKS);
        }
        // 기둥 + 조명
        for (int[] c : new int[][]{{6, 5}, {16, 5}, {6, 9}, {16, 9}}) {
            fill(c[0], -12, c[1], c[0], -6, c[1], Blocks.DEEPSLATE_TILES);
            set(c[0], -12, c[1] + (c[1] < 7 ? -1 : 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        for (int i = 0; i < 12; i++) set(3 + r.nextInt(17), -7 + r.nextInt(2), 2 + r.nextInt(11), Blocks.COBWEB);
        // 사다리 통로: 1층 바닥 (19, -1, 12) → 지하
        fill(19, -12, 12, 19, -1, 12, Blocks.AIR);
        for (int y = -12; y <= -1; y++)
            set(19, y, 12, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
        fill(19, -12, 13, 19, -1, 13, Blocks.DEEPSLATE_BRICKS);
        // 잔해와 상자 1개
        set(4, -12, 3, ModBlocks.BROKEN_MACHINE.get());
        set(5, -12, 3, ModBlocks.BROKEN_MACHINE.get());
        chest(4, -12, 11, Direction.EAST, RUIN_CHEST);
        // 그 골렘
        spawnMob(com.tycooncraft.registry.ModEntities.DESTROYER_GOLEM.get(), 11, -12, 7,
                g -> g.getPersistentData().putBoolean(com.tycooncraft.mob.DestroyerGolem.BASEMENT_TAG, true));
    }

    private void spawner(int x, int y, int z, EntityType<?> type) {
        set(x, y, z, Blocks.SPAWNER);
        if (inside(at(x, y, z)) && level.getBlockEntity(at(x, y, z)) instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(type, RandomSource.create(at(x, y, z).asLong()));
        }
    }

    // ── 마을 ──

    private void stall(int cx, int cz, Block roof) {
        for (int[] d : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) fill(cx + d[0], 0, cz + d[1], cx + d[0], 1, cz + d[1], Blocks.OAK_FENCE);
        set(cx - 1, 0, cz + 1, Blocks.BARREL);
        fill(cx - 1, 2, cz - 1, cx + 1, 2, cz + 1, roof);
        set(cx, 2, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
    }

    private void house(int x, int z, boolean doorSouth) {
        fill(x, -1, z, x + 6, -1, z + 6, Blocks.COBBLESTONE);
        hollow(x, 0, z, x + 6, 3, z + 6, Blocks.OAK_PLANKS);
        fill(x + 1, 0, z + 1, x + 5, 0, z + 5, Blocks.AIR);
        for (int[] c : new int[][]{{0, 0}, {6, 0}, {0, 6}, {6, 6}}) fill(x + c[0], 0, z + c[1], x + c[0], 3, z + c[1], Blocks.OAK_LOG);
        set(x + 3, 1, z, Blocks.GLASS_PANE);
        set(x + 3, 1, z + 6, Blocks.GLASS_PANE);
        set(x, 1, z + 3, Blocks.GLASS_PANE);
        set(x + 6, 1, z + 3, Blocks.GLASS_PANE);
        int dz = doorSouth ? z + 6 : z;
        fill(x + 3, 0, dz, x + 3, 1, dz, Blocks.AIR);
        fill(x - 1, 4, z - 1, x + 7, 4, z + 7, Blocks.SPRUCE_SLAB);
        fill(x, 4, z, x + 6, 4, z + 6, Blocks.SPRUCE_PLANKS);
        set(x + 3, 0, z + 3, Blocks.LANTERN);
        set(x + 1, 0, z + 1, Blocks.CRAFTING_TABLE);
        chest(x + 5, 0, z + 1, doorSouth ? Direction.SOUTH : Direction.NORTH, VILLAGE_CHEST);
    }

    /** 상인 마을: 광장·우물·노점 5개·집 4채·밭·환전기 */
    public static void village(ServerLevel level, BlockPos origin) {
        new StructureBuilder(level, origin).buildVillage();
    }

    /**
     * 상인별 상품 후보 전체 (v0.18: 매일 이 중에서 무작위로 골라 진열). 사는 값은 v0.17.1 기준 2배.
     * 금액 표시: cu=1, ir=10, go=100, em=1000 (×ECON 으로 실제 값, v0.43.66부터 동전이 아니라 숫자)
     */
    public static List<MerchantOffer> traderOffers(String key) {
        Face cu = new Face(1), ir = new Face(10), go = new Face(100), em = new Face(1000);   // v0.43.66 금액 표시 (1·10원 동전 삭제)
        return switch (key) {
            case "trader.tycooncraft.food" -> List.of(
                    offer(ir, 2, Items.BREAD, 2), offer(ir, 2, Items.APPLE, 3), offer(ir, 4, Items.COOKED_BEEF, 4),
                    offer(go, 1, Items.GOLDEN_CARROT, 4), offer(ir, 2, Items.WHEAT_SEEDS, 16), offer(ir, 2, Items.CARROT, 8),
                    offer(ir, 4, Items.COCOA_BEANS, 8), offer(ir, 4, Items.EGG, 8), offer(ir, 4, Items.COOKED_PORKCHOP, 4),
                    offer(ir, 3, Items.COOKED_CHICKEN, 4), offer(ir, 2, Items.BAKED_POTATO, 6), offer(ir, 3, Items.PUMPKIN_PIE, 2),
                    offer(ir, 8, Items.CAKE, 1), offer(ir, 4, Items.HONEY_BOTTLE, 2), offer(ir, 2, Items.MELON_SLICE, 12),
                    offer(ir, 2, Items.SWEET_BERRIES, 12), offer(ir, 4, Items.COOKED_SALMON, 4), offer(em, 1, Items.GOLDEN_APPLE, 1),
                    offer(ir, 3, Items.SUGAR_CANE, 8), offer(ir, 2, Items.POTATO, 8), offer(ir, 2, Items.BEETROOT_SEEDS, 16),
                    offer(ir, 3, Items.MELON_SEEDS, 8), offer(ir, 3, Items.PUMPKIN_SEEDS, 8), offer(ir, 3, Items.MUSHROOM_STEW, 1));
            case "trader.tycooncraft.builder" -> List.of(
                    offer(ir, 2, Items.STONE_BRICKS, 16), offer(ir, 2, Items.BRICKS, 16), offer(ir, 2, Items.SMOOTH_STONE, 16),
                    offer(ir, 4, cu, 8, Items.GLASS, 16), offer(ir, 2, Items.OAK_PLANKS, 32), offer(ir, 2, Items.TORCH, 16),
                    offer(ir, 6, Items.LANTERN, 4), offer(ir, 4, Items.WHITE_WOOL, 8), offer(ir, 2, Items.SPRUCE_PLANKS, 32),
                    offer(ir, 10, Items.QUARTZ_BLOCK, 8), offer(ir, 3, Items.TERRACOTTA, 16), offer(ir, 4, Items.WHITE_CONCRETE, 16),
                    offer(ir, 4, Items.GRAY_CONCRETE, 16), offer(ir, 4, Items.BLACK_CONCRETE, 16), offer(ir, 6, Items.IRON_BARS, 16),
                    offer(ir, 4, Items.DEEPSLATE_TILES, 16), offer(ir, 2, Items.POLISHED_ANDESITE, 16), offer(ir, 3, Items.OAK_LOG, 16),
                    offer(ir, 8, Items.GLOWSTONE, 8), offer(go, 1, Items.SEA_LANTERN, 4), offer(ir, 2, Items.LADDER, 16),
                    offer(ir, 3, Items.SCAFFOLDING, 16), offer(ir, 4, Items.CHAIN, 8), offer(ir, 2, Items.SANDSTONE, 16),
                    offer(ir, 2, Items.OAK_DOOR, 2));
            case "trader.tycooncraft.gear" -> List.of(
                    offer(ir, 10, Items.IRON_PICKAXE, 1), offer(ir, 10, Items.IRON_SWORD, 1), offer(ir, 8, Items.IRON_HELMET, 1),
                    offer(ir, 16, Items.IRON_CHESTPLATE, 1), offer(ir, 14, Items.IRON_LEGGINGS, 1), offer(ir, 8, Items.IRON_BOOTS, 1),
                    offer(ir, 6, Items.SHIELD, 1), offer(go, 6, Items.DIAMOND_PICKAXE, 1), offer(go, 6, Items.DIAMOND_SWORD, 1),
                    offer(ir, 6, ModItems.LIGHT_AMMO.get(), 16), offer(ir, 8, ModItems.HEAVY_AMMO.get(), 8),
                    offer(ir, 6, ModItems.SHOTGUN_SHELL.get(), 8), offer(go, 12, ModItems.PISTOL.get(), 1),
                    offer(go, 30, ModItems.SMG.get(), 1), offer(go, 28, ModItems.SHOTGUN.get(), 1), offer(em, 5, ModItems.RIFLE.get(), 1),
                    offer(ir, 8, Items.CROSSBOW, 1), offer(ir, 6, Items.BOW, 1), offer(ir, 4, Items.ARROW, 16), offer(ir, 10, Items.IRON_AXE, 1),
                    offer(ir, 6, Items.IRON_SHOVEL, 1), offer(ir, 4, Items.SHEARS, 1), offer(ir, 8, Items.SPYGLASS, 1),
                    offer(go, 8, ModItems.VEST_1.get(), 1), offer(go, 5, ModItems.HELMET_1.get(), 1), offer(go, 5, ModItems.PANTS_1.get(), 1),
                    offer(go, 4, ModItems.BOOTS_1.get(), 1), offer(go, 18, ModItems.POLICE_SHIELD.get(), 1),
                    offer(ir, 3, ModItems.BANDAGE.get(), 4), offer(go, 4, ModItems.MEDKIT.get(), 1), offer(ir, 8, ModItems.PAINKILLER.get(), 2), offer(go, 3, ModItems.SPLINT.get(), 1),
                    offer(ir, 6, ModItems.SPRAY_DESERT.get(), 1), offer(ir, 6, ModItems.SPRAY_WOODLAND.get(), 1), offer(em, 4, ModItems.SPRAY_GOLD.get(), 1));
            case "trader.tycooncraft.machines" -> List.of(   // v0.30 장치상: 자체 효과가 있는 장치 + 레드스톤 부품
                    offer(ir, 6, ModItems.LIFT_UP.get(), 2), offer(ir, 6, ModItems.LIFT_DOWN.get(), 2), offer(ir, 12, ModItems.SELL_STATION.get(), 1),
                    offer(go, 3, ModItems.SETTER.get(), 1), offer(go, 6, ModItems.TURRET.get(), 1), offer(em, 2, ModItems.EMP_GENERATOR.get(), 1),
                    offer(go, 2, ModItems.CCTV.get(), 1), offer(go, 3, ModItems.CCTV_SCREEN.get(), 1), offer(go, 2, ModItems.GUN_WORKBENCH.get(), 1),
                    offer(ir, 8, Items.HOPPER, 1), offer(ir, 2, Items.CHEST, 2), offer(ir, 2, Items.BARREL, 2), offer(ir, 4, Items.REDSTONE, 16),
                    offer(ir, 6, Items.PISTON, 2), offer(ir, 6, Items.OBSERVER, 2), offer(ir, 4, Items.REPEATER, 2), offer(ir, 6, Items.COMPARATOR, 1),
                    offer(ir, 4, Items.RAIL, 16), offer(go, 1, Items.POWERED_RAIL, 8), offer(ir, 8, Items.MINECART, 1),
                    offer(ir, 6, ModItems.FUEL_CANISTER.get(), 1), offer(ir, 6, ModItems.STEEL_PLATE.get(), 4), offer(ir, 4, ModItems.IRON_GEAR.get(), 4),
                    offer(ir, 3, ModItems.COPPER_WIRE.get(), 8));
            case "trader.tycooncraft.buyer" -> List.of(   // 상인이 사 주는 값은 그대로
                    offer(Items.ROTTEN_FLESH, 16, cu, 4), offer(Items.BONE, 8, cu, 5), offer(Items.STRING, 8, cu, 6),
                    offer(Items.SPIDER_EYE, 4, cu, 4), offer(Items.FEATHER, 16, cu, 5), offer(Items.LEATHER, 4, ir, 1),
                    offer(Items.GUNPOWDER, 4, ir, 1), offer(Items.SLIME_BALL, 4, ir, 1), offer(Items.ENDER_PEARL, 2, ir, 3),
                    offer(Items.PHANTOM_MEMBRANE, 2, ir, 1), offer(Items.BLAZE_ROD, 2, ir, 4), offer(Items.GHAST_TEAR, 1, ir, 5),
                    offer(Items.PRISMARINE_SHARD, 8, ir, 1), offer(Items.INK_SAC, 8, cu, 6), offer(Items.RABBIT_HIDE, 4, cu, 6),
                    offer(Items.GLOW_INK_SAC, 4, ir, 1), offer(Items.MAGMA_CREAM, 2, ir, 2), offer(Items.NAUTILUS_SHELL, 1, ir, 6),
                    offer(Items.HONEYCOMB, 4, ir, 1));
            // ── v0.24.0 산업 마을 새 상인 ──
            case "trader.tycooncraft.gun" -> List.of(
                    offer(go, 12, ModItems.PISTOL.get(), 1), offer(go, 18, ModItems.DUAL_PISTOLS.get(), 1), offer(go, 30, ModItems.SMG.get(), 1),
                    offer(go, 28, ModItems.SHOTGUN.get(), 1), offer(em, 5, ModItems.RIFLE.get(), 1), offer(em, 6, ModItems.VSS.get(), 1),
                    offer(em, 8, ModItems.SNIPER.get(), 1), offer(em, 8, ModItems.RPG.get(), 1),
                    offer(ir, 6, ModItems.LIGHT_AMMO.get(), 32), offer(ir, 8, ModItems.HEAVY_AMMO.get(), 16), offer(ir, 6, ModItems.SHOTGUN_SHELL.get(), 16),
                    offer(go, 3, ModItems.ROCKET.get(), 2), offer(go, 4, ModItems.HISPANO_AMMO.get(), 4),
                    offer(go, 3, ModItems.SILENCER.get(), 1), offer(go, 8, ModItems.SILENCER_ADVANCED.get(), 1),
                    offer(ir, 8, ModItems.FRAG_GRENADE.get(), 2), offer(ir, 6, ModItems.FLASH_GRENADE.get(), 2), offer(ir, 5, ModItems.SMOKE_GRENADE.get(), 2),
                    offer(go, 1, ModItems.GUN_BARREL.get(), 2), offer(go, 2, ModItems.GUN_RECEIVER.get(), 1), offer(go, 1, ModItems.GUN_STOCK.get(), 1),
                    offer(go, 2, ModItems.GUN_WORKBENCH.get(), 1), offer(go, 8, ModItems.VEST_1.get(), 1), offer(go, 16, ModItems.VEST_2.get(), 1),
                    offer(go, 3, ModItems.PARACHUTE.get(), 1));
            case "trader.tycooncraft.engineer" -> List.of(   // v0.30 기술자: 부품 (전기·자동화 삭제)
                    offer(ir, 8, ModItems.CIRCUIT.get(), 4), offer(go, 2, ModItems.ADVANCED_CIRCUIT.get(), 2), offer(go, 2, ModItems.MECHANISM.get(), 2),
                    offer(go, 9, ModItems.ENGINE.get(), 1), offer(ir, 6, ModItems.STEEL_GEAR.get(), 4), offer(ir, 6, ModItems.STEEL_ROD.get(), 8),
                    offer(ir, 5, ModItems.GOLD_WIRE.get(), 8), offer(ir, 6, ModItems.RUBBER.get(), 8), offer(ir, 6, ModItems.STEEL_INGOT.get(), 8),
                    offer(go, 3, ModItems.SHIP_MOTOR.get(), 1), offer(ir, 6, ModItems.SHIP_FLOAT.get(), 4), offer(go, 2, ModItems.SHIP_BOOSTER.get(), 1),
                    offer(go, 3, ModItems.SETTER.get(), 1), offer(go, 2, ModItems.CCTV.get(), 1), offer(go, 3, ModItems.CCTV_SCREEN.get(), 1),
                    offer(ir, 6, ModItems.LIFT_UP.get(), 2), offer(go, 6, ModItems.TURRET.get(), 1));
            case "trader.tycooncraft.scrap_buyer" -> List.of(   // 부품 매입: 시세(판매소 포화)와 상관없이 일정한 값
                    offer(ModItems.IRON_PLATE.get(), 16, cu, 40), offer(ModItems.COPPER_PLATE.get(), 16, cu, 40), offer(ModItems.STEEL_INGOT.get(), 8, cu, 20),
                    offer(ModItems.STEEL_PLATE.get(), 8, cu, 30), offer(ModItems.IRON_GEAR.get(), 8, cu, 30), offer(ModItems.STEEL_GEAR.get(), 4, cu, 30),
                    offer(ModItems.CIRCUIT.get(), 4, cu, 25), offer(ModItems.ADVANCED_CIRCUIT.get(), 2, ir, 6), offer(ModItems.MECHANISM.get(), 2, ir, 6),
                    offer(ModItems.COPPER_WIRE.get(), 32, cu, 30), offer(ModItems.STEEL_ROD.get(), 16, cu, 30), offer(ModItems.ENGINE.get(), 1, ir, 7),
                    offer(ModItems.GOLD_WIRE.get(), 16, ir, 5), offer(ModItems.GOLD_PLATE.get(), 8, ir, 5), offer(ModItems.RUBBER.get(), 16, cu, 30),
                    offer(ModItems.IRON_ROD.get(), 16, cu, 25));
            case "trader.tycooncraft.miner" -> List.of(
                    offer(ir, 2, Items.COAL, 16), offer(ir, 3, Items.RAW_IRON, 16), offer(ir, 3, Items.RAW_COPPER, 16), offer(ir, 6, Items.RAW_GOLD, 8),
                    offer(ir, 3, Items.REDSTONE, 16), offer(ir, 3, Items.LAPIS_LAZULI, 16), offer(ir, 4, Items.QUARTZ, 16),
                    offer(ir, 3, Items.AMETHYST_SHARD, 8), offer(ir, 2, Items.CLAY_BALL, 16), offer(ir, 6, Items.OBSIDIAN, 4), offer(go, 2, Items.DIAMOND, 1),
                    offer(ir, 2, Items.FLINT, 16), offer(ir, 4, Items.IRON_INGOT, 8), offer(ir, 4, Items.COPPER_INGOT, 16), offer(ir, 6, Items.GOLD_INGOT, 4),
                    offer(ir, 2, Items.COAL_BLOCK, 2), offer(ir, 4, Items.GLOWSTONE_DUST, 8), offer(ir, 2, Items.SAND, 32), offer(ir, 2, Items.GRAVEL, 32));
            case "trader.tycooncraft.chemist" -> List.of(   // v0.30 화약상 (화학 재료 삭제)
                    offer(ir, 4, Items.GUNPOWDER, 8), offer(ir, 6, Items.BLAZE_POWDER, 4), offer(ir, 3, Items.SLIME_BALL, 4), offer(ir, 8, Items.TNT, 2),
                    offer(ir, 3, ModItems.RUBBER.get(), 8), offer(ir, 4, Items.GLOWSTONE_DUST, 8), offer(ir, 2, Items.GLASS_BOTTLE, 8),
                    offer(ir, 8, ModItems.FRAG_GRENADE.get(), 2), offer(ir, 6, ModItems.FLASH_GRENADE.get(), 2), offer(ir, 5, ModItems.SMOKE_GRENADE.get(), 2),
                    offer(go, 3, ModItems.ROCKET.get(), 2), offer(ir, 4, Items.FIREWORK_ROCKET, 8), offer(ir, 6, ModItems.FUEL_CANISTER.get(), 2),
                    offer(ir, 3, Items.FIRE_CHARGE, 4), offer(ir, 6, Items.MAGMA_CREAM, 2));
            case "trader.tycooncraft.vehicle" -> List.of(
                    offer(ir, 6, ModItems.FUEL_CANISTER.get(), 2), offer(ir, 4, ModItems.WHEEL.get(), 4), offer(go, 9, ModItems.ENGINE.get(), 1),
                    offer(ir, 6, ModItems.STEEL_PLATE.get(), 8), offer(em, 1, ModItems.CAR_MINI.get(), 1), offer(em, 1, ModItems.CAR.get(), 1), offer(em, 2, ModItems.SUV.get(), 1),
                    offer(em, 1, ModItems.SKIN_KIT_MINI_CROSS.get(), 1), offer(em, 1, ModItems.SKIN_KIT_CAR_WAGON.get(), 1),
                    offer(em, 2, ModItems.SKIN_KIT_LUX_SPORT.get(), 1), offer(em, 2, ModItems.SKIN_KIT_LUX_WEDGE.get(), 1),
                    offer(em, 2, ModItems.LOCOMOTIVE.get(), 1), offer(em, 3, ModItems.HELICOPTER.get(), 1), offer(go, 6, ModItems.DRONE.get(), 1),
                    offer(ir, 4, Items.RAIL, 32), offer(go, 1, Items.POWERED_RAIL, 16), offer(ir, 8, Items.MINECART, 1),
                    offer(go, 3, ModItems.SHIP_MOTOR.get(), 1), offer(go, 2, ModItems.SHIP_HELM.get(), 1), offer(ir, 6, ModItems.SHIP_FLOAT.get(), 4),
                    offer(go, 2, ModItems.SHIP_BOOSTER.get(), 1), offer(ir, 4, Items.SADDLE, 1), offer(ir, 6, Items.OAK_BOAT, 1),
                    offer(go, 3, ModItems.PARACHUTE.get(), 1), offer(ir, 4, Items.LEAD, 2));
            case "trader.tycooncraft.pharmacist" -> List.of(
                    potion(ir, 6, Potions.HEALING), potion(ir, 10, Potions.STRONG_HEALING), potion(ir, 8, Potions.REGENERATION),
                    potion(ir, 8, Potions.FIRE_RESISTANCE), potion(ir, 6, Potions.SWIFTNESS), potion(ir, 6, Potions.NIGHT_VISION),
                    potion(ir, 6, Potions.WATER_BREATHING), potion(ir, 10, Potions.STRENGTH), potion(ir, 8, Potions.LEAPING),
                    potion(ir, 6, Potions.SLOW_FALLING), potion(ir, 12, Potions.LONG_REGENERATION), potion(ir, 8, Potions.INVISIBILITY),
                    offer(em, 1, Items.GOLDEN_APPLE, 1), offer(ir, 4, Items.MILK_BUCKET, 1), offer(ir, 4, Items.HONEY_BOTTLE, 2),
                    offer(go, 1, Items.GOLDEN_CARROT, 8), offer(ir, 3, Items.GLISTERING_MELON_SLICE, 2),
                    offer(ir, 6, Items.EXPERIENCE_BOTTLE, 4), offer(ir, 3, Items.BEETROOT_SOUP, 1));
            default -> null;
        };
    }

    private static MerchantOffer potion(Item cost, int n, net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> p) {
        return new MerchantOffer(new ItemCost(cost, n), Optional.empty(),
                net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, p), Integer.MAX_VALUE, 0, 0f);
    }

    /**
     * v0.43.60 물가 통일: 상점은 기준가 ×2.7 하나 (하루 흔들림 평균 ×1.05 → 판매소 판매가(×0.95)의 약 3배).
     * 예전의 "손노동 시간" 값(총·방어구 I·방패)과 바로 쓰는 물건 ×3 웃돈은 없앰 — 구매가가 판매가의 13~83배까지 벌어졌었음.
     */
    public static final double TRADER_MARKUP = 2.7, TRADER_PAY = 0.8, HOURS_BUY = 0.7;
    public static final double USABLE_MARKUP = 1.0;

    public static boolean usable(Item it) {
        return it instanceof com.tycooncraft.gun.GunItem || it instanceof com.tycooncraft.gun.GrenadeItem || it instanceof com.tycooncraft.gear.GearItem
                || it instanceof com.tycooncraft.gear.PoliceShieldItem || it instanceof com.tycooncraft.vehicle.VehicleItem || it instanceof com.tycooncraft.vehicle.DroneItem
                || com.tycooncraft.gun.GunCrafting.isGunOrAmmo(it) || it == ModItems.PARACHUTE.get() || it == ModItems.FUEL_CANISTER.get()
                || it instanceof com.tycooncraft.ship.DroneBayItem || it instanceof com.tycooncraft.mech.ProtoDestroyerItem
                || it == ModItems.SILENCER.get() || it == ModItems.SILENCER_ADVANCED.get();
    }

    /** v0.43.60: 웃돈 없음 (1배) */
    public static double usableMult(Item it) {
        return 1.0;
    }

    /** v0.43.60: "손노동 몇 시간어치" 값 폐지 → 모든 장비가 기준가를 따름 (0 = 시간 값 없음) */
    public static double hours(Item it) {
        return 0;
    }

    /** 자동 시험용: 흔들림 없이 이 상품을 파는 값 (원) */
    public static long stockOf(String trader, MerchantOffer o) {
        Item it = o.getResult().getItem();
        double h = hours(it);
        if (h > 0) return Math.round(h * com.tycooncraft.economy.PriceTable.MANUAL_HOUR * HOURS_BUY * o.getResult().getCount());
        return Math.round(com.tycooncraft.economy.PriceTable.basePrice(it) * o.getResult().getCount() * TRADER_MARKUP);
    }

    /** 금액을 한 칸(64개 이하)의 동전으로 */
    private static ItemStack oneStack(long won) {
        var ds = new java.util.ArrayList<>(com.tycooncraft.economy.Coins.denominations());
        java.util.Collections.reverse(ds);   // 작은 단위부터: 64개 안에 들어가는 가장 작은 단위 = 가장 정확
        for (Item c : ds) {
            long v = ((com.tycooncraft.economy.CoinItem) c).getValue();
            if (won >= v && won / v <= 64) return new ItemStack(c, (int) Math.max(1, Math.round((double) won / v)));
        }
        return new ItemStack(ModItems.COIN_GOLD.get(), (int) Math.max(1, Math.min(64, won / 100)));
    }

    /** 오늘의 진열: 후보 중 무작위 몇 개 (값은 고정, v0.43.65). 후보 순서는 유지. */
    public static List<MerchantOffer> traderStock(String key, net.minecraft.util.RandomSource rnd) {
        List<MerchantOffer> pool = traderOffers(key);
        if (pool == null) return null;
        // v0.24.0: 진열 늘림 (장비·기계·총기·기계공학 14개, 나머지 12개)
        int n = Math.min(pool.size(), key.endsWith("gear") || key.endsWith("machines") || key.endsWith("gun") || key.endsWith("engineer") ? 14 : 12);
        List<Integer> idx = new java.util.ArrayList<>();
        for (int i = 0; i < pool.size(); i++) idx.add(i);
        net.minecraft.Util.shuffle(idx, rnd);
        idx = new java.util.ArrayList<>(idx.subList(0, n));
        java.util.Collections.sort(idx);
        boolean buyer = key.endsWith("buyer");
        List<MerchantOffer> out = new java.util.ArrayList<>();
        for (int i : idx) {
            MerchantOffer o = pool.get(i);
            float f = 1.05f;   // v0.43.65 시세 흔들림 삭제: 예전 평균값(×1.05)으로 고정
            double price = buyer ? com.tycooncraft.economy.PriceTable.basePrice(o.getItemCostA().item().value())
                    : com.tycooncraft.economy.PriceTable.basePrice(o.getResult().getItem());
            double hrs = buyer ? 0 : hours(o.getResult().getItem());
            if (hrs > 0) {   // 시간 기준 장비 (±흔들림 포함)
                long won = Math.round(hrs * com.tycooncraft.economy.PriceTable.MANUAL_HOUR * HOURS_BUY * usableMult(o.getResult().getItem()) * o.getResult().getCount() * f);
                ItemStack[] c = com.tycooncraft.economy.VillagerCoins.coinsForTest((int) won);
                out.add(new MerchantOffer(new ItemCost(c[0].getItem(), c[0].getCount()),
                        c.length > 1 ? Optional.of(new ItemCost(c[1].getItem(), c[1].getCount())) : Optional.empty(),
                        o.getResult().copy(), Integer.MAX_VALUE, 0, 0f));
                continue;
            }
            if (price > 0) {   // 가격표 기준 (상인은 기준가의 3배에 팔고, 0.8배에 사 줌)
                if (buyer) {
                    long won = Math.max(1, Math.round(price * o.getItemCostA().count() * TRADER_PAY * (2.1f - f)));
                    out.add(new MerchantOffer(o.getItemCostA(), Optional.empty(), oneStack(won), Integer.MAX_VALUE, 0, 0f));
                } else {
                    long won = Math.max(1, Math.round(price * o.getResult().getCount() * TRADER_MARKUP * usableMult(o.getResult().getItem()) * f));
                    ItemStack[] c = com.tycooncraft.economy.VillagerCoins.coinsForTest((int) Math.min(Integer.MAX_VALUE, won));
                    out.add(new MerchantOffer(new ItemCost(c[0].getItem(), c[0].getCount()),
                            c.length > 1 ? Optional.of(new ItemCost(c[1].getItem(), c[1].getCount())) : Optional.empty(),
                            o.getResult().copy(), Integer.MAX_VALUE, 0, 0f));
                }
                continue;
            }
            // 가격표에 없는 것: 적어 둔 동전 금액 × 경제 배율 (v0.26.0)
            if (buyer) {   // 사 주는 값(결과 동전)이 흔들림
                long won = Math.max(1, Math.round(face(o) * com.tycooncraft.economy.PriceTable.ECON * (2.1f - f)));
                out.add(new MerchantOffer(o.getItemCostA(), o.getItemCostB(), oneStack(won), Integer.MAX_VALUE, 0, 0f));
            } else {
                ItemCost a = o.getItemCostA();
                long won = Math.max(1, Math.round(face(o) * com.tycooncraft.economy.PriceTable.ECON
                        * usableMult(o.getResult().getItem()) * f));
                ItemStack[] c = com.tycooncraft.economy.VillagerCoins.coinsForTest((int) Math.min(Integer.MAX_VALUE, won));
                out.add(new MerchantOffer(new ItemCost(c[0].getItem(), c[0].getCount()),
                        c.length > 1 ? Optional.of(new ItemCost(c[1].getItem(), c[1].getCount())) : Optional.empty(),
                        o.getResult().copy(), Integer.MAX_VALUE, 0, 0f));
            }
        }
        return out;
    }

    /** 테스트·명령어용: 갱단 아지트를 지금 바로 짓는다 */
    public static void hideout(ServerLevel level, BlockPos origin) {
        new StructureBuilder(level, origin).buildHideout();
        GangHQ.addManual(level, origin);
    }

    /**
     * v0.43.16 카르텔 본거지 (63×63): 이중 감시탑이 붙은 성벽, 남쪽 대문
     * <pre>
     *  북쪽 가운데   보스 홀 (35×25, 높이 11): 기둥·샹들리에·2층 발코니, 붉은 카펫 끝 금 왕좌, 철창 금고실
     *  서쪽          주민 노역장: 철창 감방 8칸에 갇혀 일하는 주민 (작업대·용광로·숫돌…), 감시 복도·광석 수레
     *  동쪽          철골렘 착취장: 쇠사슬에 묶인 철골렘 4마리 (철창 우리), 용광로·용암 가마솥·철 블록 더미
     *  남쪽 마당     2층 막사, 무장 트럭 차고, 마대 바리케이드·모닥불·깃발·물자 상자
     * </pre>
     * 포로는 두목을 쓰러뜨리면 풀려남 (GangHQ). 두목은 처음부터 있지 않고 조건이 되면 등장.
     */
    private void buildHideout() {
        StructureBuilder b = this;
        RandomSource r = b.random;
        final int N = GangHQ.SIZE;
        BlockState air = Blocks.AIR.defaultBlockState();
        b.fill(0, 0, 0, N, 15, N, air);
        b.foundation(0, -6, 0, N, -2, N, Blocks.DIRT);
        // ── 바닥: 흙 마당 + 포장도로 (대문→보스 홀, 동서 가로길) ──
        for (int x = 0; x <= N; x++)
            for (int z = 0; z <= N; z++) {
                boolean road = (x >= 28 && x <= 34 && z >= 30) || (z >= 37 && z <= 40 && x >= 2 && x <= N - 2);
                float f = r.nextFloat();
                Block g = road ? (f < 0.5f ? Blocks.POLISHED_ANDESITE : f < 0.8f ? Blocks.STONE_BRICKS : f < 0.92f ? Blocks.CRACKED_STONE_BRICKS : Blocks.GRAVEL)
                        : (f < 0.5f ? Blocks.COARSE_DIRT : f < 0.78f ? Blocks.GRAVEL : f < 0.93f ? Blocks.PACKED_MUD : Blocks.ROOTED_DIRT);
                b.set(x, -1, z, g);
            }
        // ── 성벽 (높이 6) + 철조망 + 버팀 기둥 ──
        for (int i = 0; i <= N; i++)
            for (int[] p : new int[][]{{i, 0}, {i, N}, {0, i}, {N, i}}) {
                boolean gate = p[1] == N && p[0] >= 28 && p[0] <= 34;
                if (gate) continue;
                boolean pillar = i % 7 == 0;
                for (int y = 0; y <= 5; y++) {
                    float f = r.nextFloat();
                    b.set(p[0], y, p[1], pillar ? Blocks.POLISHED_DEEPSLATE
                            : y == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS
                            : f < 0.5f ? Blocks.DEEPSLATE_BRICKS : f < 0.72f ? Blocks.CRACKED_DEEPSLATE_BRICKS : f < 0.9f ? Blocks.STONE_BRICKS : Blocks.TUFF_BRICKS);
                }
                b.set(p[0], 6, p[1], pillar ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
                if (pillar && i % 14 == 0) b.set(p[0], 7, p[1], Blocks.LANTERN);
            }
        // ── 대문: 양옆 성탑 + 아치 + 반쯤 내린 철창 ──
        for (int gx : new int[]{24, 35}) {
            b.fill(gx, 0, N - 3, gx + 3, 9, N, Blocks.POLISHED_BLACKSTONE_BRICKS);
            b.fill(gx + 1, 0, N - 2, gx + 2, 8, N - 1, air);
            for (int x = gx; x <= gx + 3; x += 3) for (int z = N - 3; z <= N; z += 3) b.set(x, 10, z, Blocks.POLISHED_BLACKSTONE_WALL);
            b.fill(gx, 9, N - 3, gx + 3, 9, N, Blocks.POLISHED_BLACKSTONE_SLAB);
            b.set(gx + 1, 0, N - 3, air);
            b.set(gx + 1, 1, N - 3, air);
            for (int y = 1; y <= 8; y++) b.set(gx + 2, y, N - 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
            b.set(gx + 1, 7, N + 0, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
            b.set(gx + 2, 7, N + 0, Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
            b.spawnMob(com.tycooncraft.registry.ModEntities.MARKSMAN.get(), gx + 1, 10, N - 1);
        }
        b.fill(28, 5, N, 34, 6, N, Blocks.POLISHED_BLACKSTONE_BRICKS);
        b.fill(28, 7, N, 34, 7, N, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        for (int x = 28; x <= 34; x++) b.set(x, 4, N, Blocks.IRON_BARS);
        b.set(31, 4, N - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // ── 모서리 감시탑 4 + 동·서·북 중간 탑 3 ──
        int[][] towers = {{0, 0}, {N - 4, 0}, {0, N - 4}, {N - 4, N - 4}, {0, 27}, {N - 4, 27}, {29, 0}};
        for (int ti = 0; ti < towers.length; ti++) {
            int x0 = towers[ti][0], z0 = towers[ti][1];
            int top = ti < 4 ? 11 : 9;
            b.fill(x0, 0, z0, x0 + 4, top - 1, z0 + 4, Blocks.DEEPSLATE_BRICKS);
            b.fill(x0 + 1, 0, z0 + 1, x0 + 3, top - 1, z0 + 3, air);
            for (int[] k : new int[][]{{0, 0}, {4, 0}, {0, 4}, {4, 4}}) b.fill(x0 + k[0], 0, z0 + k[1], x0 + k[0], top + 1, z0 + k[1], Blocks.POLISHED_DEEPSLATE);
            b.fill(x0 + 1, top - 1, z0 + 1, x0 + 3, top - 1, z0 + 3, Blocks.SPRUCE_PLANKS);
            for (int i = 1; i <= 3; i++) {
                b.set(x0 + i, top, z0, Blocks.SPRUCE_FENCE); b.set(x0 + i, top, z0 + 4, Blocks.SPRUCE_FENCE);
                b.set(x0, top, z0 + i, Blocks.SPRUCE_FENCE); b.set(x0 + 4, top, z0 + i, Blocks.SPRUCE_FENCE);
            }
            b.fill(x0 - 1, top + 2, z0 - 1, x0 + 5, top + 2, z0 + 5, Blocks.DEEPSLATE_TILE_SLAB);
            b.set(x0 + 2, top + 1, z0 + 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            for (int y = 0; y < top - 1; y++) b.set(x0 + 2, y, z0 + 3, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
            b.set(x0 + 2, top - 1, z0 + 3, air);
            // 안쪽 출입구 (마당 쪽 옆면 가운데)
            int ddx = x0 == 0 ? 4 : x0 == N - 4 ? 0 : 2, ddz = x0 == 0 || x0 == N - 4 ? 2 : 4;
            b.fill(x0 + ddx, 0, z0 + ddz, x0 + ddx, 1, z0 + ddz, air);
            b.spawnMob(ti % 2 == 0 ? com.tycooncraft.registry.ModEntities.MERCENARY.get() : com.tycooncraft.registry.ModEntities.MARKSMAN.get(), x0 + 1, top, z0 + 1);
        }
        hqHall(N);
        hqSweatshop();
        hqForge();
        hqYard(N);
    }

    /** 보스 홀 x14..48, z6..30 */
    private void hqHall(int N) {
        StructureBuilder b = this;
        RandomSource r = b.random;
        BlockState air = Blocks.AIR.defaultBlockState();
        int x0 = 14, x1 = 48, z0 = 6, z1 = 30, H = 10;
        b.fill(x0, -1, z0, x1, -1, z1, Blocks.POLISHED_BLACKSTONE);
        for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) if ((x + z) % 2 == 0) b.set(x, -1, z, Blocks.POLISHED_DEEPSLATE);
        for (int y = 0; y <= H; y++)
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (!edge) continue;
                    boolean pil = (x - x0) % 5 == 0 && (z - z0) % 6 == 0 || (x == x0 || x == x1) && (z - z0) % 6 == 0 || (z == z0 || z == z1) && (x - x0) % 5 == 0;
                    float f = r.nextFloat();
                    b.set(x, y, z, pil ? Blocks.POLISHED_DEEPSLATE : y <= 2 ? Blocks.POLISHED_BLACKSTONE_BRICKS : y == H ? Blocks.POLISHED_BLACKSTONE_BRICKS
                            : f < 0.75f ? Blocks.DEEPSLATE_BRICKS : f < 0.9f ? Blocks.DEEPSLATE_TILES : Blocks.CRACKED_DEEPSLATE_BRICKS);
                }
        // 창 (철창) — 동·서·남 벽
        for (int z = z0 + 3; z < z1; z += 6) for (int y = 4; y <= 7; y++) { b.set(x0, y, z, Blocks.IRON_BARS); b.set(x1, y, z, Blocks.IRON_BARS); b.set(x0, y, z + 1, Blocks.IRON_BARS); b.set(x1, y, z + 1, Blocks.IRON_BARS); }
        for (int x = x0 + 2; x < x1; x += 5) if (x < 28 || x > 34) for (int y = 4; y <= 7; y++) { b.set(x, y, z1, Blocks.IRON_BARS); b.set(x + 1, y, z1, Blocks.IRON_BARS); }
        // 정문 (남쪽, 금 테두리)
        b.fill(29, 0, z1, 33, 5, z1, air);
        b.fill(28, 0, z1, 28, 6, z1, Blocks.YELLOW_TERRACOTTA); b.fill(34, 0, z1, 34, 6, z1, Blocks.YELLOW_TERRACOTTA);
        b.fill(28, 6, z1, 34, 6, z1, Blocks.YELLOW_TERRACOTTA);
        b.fill(29, 7, z1, 33, 7, z1, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        b.set(31, 8, z1 + 1, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
        // 지붕 + 천창
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) b.set(x, H + 1, z, (x - x0) % 6 == 3 && z > z0 + 2 && z < z1 - 2 ? Blocks.TINTED_GLASS : Blocks.DEEPSLATE_TILES);
        for (int x = x0 - 1; x <= x1 + 1; x++) { b.set(x, H + 1, z0 - 1, Blocks.DEEPSLATE_TILE_SLAB); b.set(x, H + 1, z1 + 1, Blocks.DEEPSLATE_TILE_SLAB); }
        for (int z = z0; z <= z1; z++) { b.set(x0 - 1, H + 1, z, Blocks.DEEPSLATE_TILE_SLAB); b.set(x1 + 1, H + 1, z, Blocks.DEEPSLATE_TILE_SLAB); }
        // 안쪽 기둥 + 샹들리에
        for (int px : new int[]{20, 42})
            for (int pz = 12; pz <= 24; pz += 6) {
                b.fill(px, 0, pz, px + 1, H, pz + 1, Blocks.POLISHED_DEEPSLATE);
                b.set(px, 0, pz, Blocks.CHISELED_POLISHED_BLACKSTONE); b.set(px + 1, 0, pz + 1, Blocks.CHISELED_POLISHED_BLACKSTONE);
                b.set(px, 4, pz - 1, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
        for (int cx : new int[]{25, 31, 37})
            for (int cz : new int[]{14, 22}) {
                b.fill(cx, 8, cz, cx, H, cz, Blocks.CHAIN);
                b.set(cx, 7, cz, Blocks.YELLOW_TERRACOTTA);
                for (Direction d : Direction.Plane.HORIZONTAL) b.set(cx + d.getStepX(), 7, cz + d.getStepZ(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
        // 2층 발코니 (동·서)
        for (int z = z0 + 1; z < z1; z++) {
            for (int x : new int[]{x0 + 1, x0 + 2, x1 - 1, x1 - 2}) b.set(x, 5, z, Blocks.DARK_OAK_PLANKS);
            b.set(x0 + 3, 6, z, Blocks.DARK_OAK_FENCE);
            b.set(x1 - 3, 6, z, Blocks.DARK_OAK_FENCE);
            if (z % 4 == 0) { b.set(x0 + 3, 5, z, Blocks.DARK_OAK_LOG); b.set(x1 - 3, 5, z, Blocks.DARK_OAK_LOG); }
        }
        for (int y = 0; y <= 5; y++) { b.set(x0 + 1, y, z1 - 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.EAST));
            b.set(x1 - 1, y, z1 - 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST)); }
        b.set(x0 + 1, 5, z1 - 2, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.EAST));
        b.spawnMob(com.tycooncraft.registry.ModEntities.MARKSMAN.get(), x0 + 2, 6, z0 + 10);
        b.spawnMob(com.tycooncraft.registry.ModEntities.MERCENARY.get(), x1 - 2, 6, z0 + 16);
        // 붉은 카펫 + 금 왕좌 단
        for (int z = 12; z < z1; z++) for (int x = 30; x <= 32; x++) b.set(x, 0, z, x == 31 ? Blocks.RED_CARPET : Blocks.BLACK_CARPET);
        b.fill(24, 0, z0 + 1, 38, 0, 11, Blocks.POLISHED_BLACKSTONE);
        b.fill(27, 1, z0 + 1, 35, 1, 9, Blocks.POLISHED_BLACKSTONE_BRICKS);
        for (int x = 24; x <= 38; x++) b.set(x, 0, 11, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
        for (int x = 27; x <= 35; x++) b.set(x, 1, 9, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));
        b.set(31, 2, 7, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH));   // 왕좌
        b.fill(30, 2, 7, 30, 3, 7, Blocks.YELLOW_TERRACOTTA); b.fill(32, 2, 7, 32, 3, 7, Blocks.YELLOW_TERRACOTTA);
        b.fill(30, 2, z0 + 1, 32, 6, z0 + 1, Blocks.YELLOW_TERRACOTTA);
        b.set(31, 7, z0 + 1, Blocks.YELLOW_TERRACOTTA);
        b.set(31, 5, z0 + 2, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
        for (int x : new int[]{26, 36}) {
            b.set(x, 2, 8, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, false));
            b.set(x, 1, 8, Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        for (int x : new int[]{28, 34}) { b.set(x, 2, 8, Blocks.YELLOW_TERRACOTTA); b.set(x, 3, 8, Blocks.LANTERN); }
        // 돈 탁자·술통
        for (int[] p : new int[][]{{18, 9}, {44, 27}, {18, 27}}) {
            b.set(p[0], 0, p[1], Blocks.DARK_OAK_PLANKS); b.set(p[0] + 1, 0, p[1], Blocks.DARK_OAK_PLANKS);
            b.set(p[0], 1, p[1], Blocks.YELLOW_TERRACOTTA.defaultBlockState()); b.set(p[0] + 1, 1, p[1], Blocks.GREEN_TERRACOTTA);
        }
        for (int z = z0 + 14; z <= z0 + 20; z++) { b.set(x0 + 1, 0, z, Blocks.BARREL); if (z % 2 == 0) b.set(x0 + 1, 1, z, Blocks.BARREL); }
        b.chest(x0 + 1, 0, z0 + 22, Direction.EAST, GANG_SUPPLY);
        // 금고실 (동북 모서리, 철창 + 철문)
        int vx0 = 41, vx1 = 47, vz0 = 7, vz1 = 11;
        for (int y = 0; y <= 4; y++) {
            for (int x = vx0; x <= vx1; x++) b.set(x, y, vz1 + 1, Blocks.IRON_BARS);
            for (int z = vz0; z <= vz1 + 1; z++) b.set(vx0, y, z, Blocks.IRON_BARS);
        }
        b.fill(vx0, 5, vz0, vx1, 5, vz1 + 1, Blocks.POLISHED_BLACKSTONE_BRICKS);
        b.set(44, 0, vz1 + 1, Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.SOUTH));
        b.set(44, 1, vz1 + 1, Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        b.chest(42, 0, vz0, Direction.SOUTH, GANG_VAULT);
        b.chest(44, 0, vz0, Direction.SOUTH, GANG_VAULT);
        b.chest(46, 0, vz0, Direction.SOUTH, GANG_VAULT);
        b.set(43, 0, vz0, Blocks.YELLOW_TERRACOTTA); b.set(45, 0, vz0, Blocks.YELLOW_TERRACOTTA); b.set(47, 0, vz0, Blocks.YELLOW_TERRACOTTA);
        b.set(43, 1, vz0, Blocks.YELLOW_TERRACOTTA); b.set(47, 0, vz0 + 2, Blocks.GREEN_TERRACOTTA);
        // 홀 경비
        b.spawnMob(com.tycooncraft.registry.ModEntities.ENFORCER.get(), 27, 0, 27);
        b.spawnMob(com.tycooncraft.registry.ModEntities.ENFORCER.get(), 35, 0, 27);
        b.spawnMob(com.tycooncraft.registry.ModEntities.BRUTE.get(), 31, 0, 18);
    }

    /** 서쪽 주민 노역장 x2..12, z8..44 */
    private void hqSweatshop() {
        StructureBuilder b = this;
        RandomSource r = b.random;
        BlockState air = Blocks.AIR.defaultBlockState();
        int x0 = 2, x1 = 12, z0 = 8, z1 = 44, H = 6;
        b.fill(x0, -1, z0, x1, -1, z1, Blocks.STONE_BRICKS);
        for (int y = 0; y <= H; y++)
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (!edge) continue;
                    boolean post = (x == x0 || x == x1) && (z - z0) % 6 == 0 || (z == z0 || z == z1) && (x == x0 || x == x1);
                    b.set(x, y, z, post ? Blocks.STRIPPED_DARK_OAK_LOG : y == 0 ? Blocks.COBBLESTONE : y == 3 && (z - z0) % 3 == 1 ? Blocks.IRON_BARS : Blocks.DARK_OAK_PLANKS);
                }
        b.fill(x0, H + 1, z0, x1, H + 1, z1, Blocks.SPRUCE_SLAB);
        for (int z = z0; z <= z1; z++) b.set((x0 + x1) / 2, H + 1, z, Blocks.SPRUCE_PLANKS);
        b.fill(x1, 0, 26, x1, 2, 27, air);   // 출입구 (동쪽)
        b.set(x1 + 1, 3, 25, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        b.set(x1, 3, 25, Blocks.DARK_OAK_PLANKS);
        // 감방 8칸 (서쪽), 철창 앞면
        Block[] work = {Blocks.SMITHING_TABLE, Blocks.BLAST_FURNACE, Blocks.GRINDSTONE, Blocks.STONECUTTER, Blocks.LOOM, Blocks.FLETCHING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.SMOKER};
        net.minecraft.world.entity.npc.VillagerProfession[] jobs = {net.minecraft.world.entity.npc.VillagerProfession.TOOLSMITH, net.minecraft.world.entity.npc.VillagerProfession.ARMORER,
                net.minecraft.world.entity.npc.VillagerProfession.WEAPONSMITH, net.minecraft.world.entity.npc.VillagerProfession.MASON, net.minecraft.world.entity.npc.VillagerProfession.SHEPHERD,
                net.minecraft.world.entity.npc.VillagerProfession.FLETCHER, net.minecraft.world.entity.npc.VillagerProfession.CARTOGRAPHER, net.minecraft.world.entity.npc.VillagerProfession.BUTCHER};
        for (int i = 0; i < 8; i++) {
            int cz0 = z0 + 1 + i * 4, cz1 = cz0 + 2;
            for (int y = 0; y <= 3; y++) {
                for (int x = x0 + 1; x <= x0 + 4; x++) b.set(x, y, cz1 + 1, i < 7 ? Blocks.IRON_BARS : Blocks.DARK_OAK_PLANKS);
                for (int z = cz0; z <= cz1; z++) b.set(x0 + 5, y, z, Blocks.IRON_BARS);
            }
            b.fill(x0 + 1, 4, cz0, x0 + 5, 4, cz1 + 1, Blocks.DARK_OAK_PLANKS);
            b.set(x0 + 1, 0, cz0 + 1, work[i % work.length]);
            b.set(x0 + 1, 0, cz0, Blocks.HAY_BLOCK);
            b.set(x0 + 3, 0, cz1, Blocks.BROWN_CARPET);
            b.set(x0 + 3, 3, cz0 + 1, Blocks.CHAIN);
            final var job = jobs[i % jobs.length];
            b.spawnMob(EntityType.VILLAGER, x0 + 3, 0, cz0 + 1, v -> {
                v.getPersistentData().putBoolean(GangHQ.CAPTIVE, true);
                v.setVillagerData(v.getVillagerData().setProfession(job).setLevel(1));
            });
        }
        // 감시 복도: 광석 수레 선로, 감독관 책상, 물자 상자
        for (int z = z0 + 2; z <= z1 - 2; z++) b.set(x0 + 8, 0, z, Blocks.RAIL);
        b.set(x0 + 9, 0, z0 + 3, Blocks.DARK_OAK_PLANKS); b.set(x0 + 9, 1, z0 + 3, Blocks.LANTERN);
        b.chest(x0 + 9, 0, z1 - 2, Direction.WEST, GANG_SUPPLY);
        for (int z = z0 + 8; z <= z1 - 6; z += 7) {
            b.set(x0 + 9, 0, z, Blocks.BARREL); b.set(x0 + 9, 0, z + 1, r.nextBoolean() ? Blocks.BROWN_TERRACOTTA : Blocks.BLACK_TERRACOTTA);
            b.set(x0 + 7, H, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANGSTER.get(), x0 + 9, 0, z0 + 12);
        b.spawnMob(com.tycooncraft.registry.ModEntities.OUTLAW.get(), x0 + 9, 0, z0 + 30);
    }

    /** 동쪽 철골렘 착취장 x50..60, z8..44 */
    private void hqForge() {
        StructureBuilder b = this;
        RandomSource r = b.random;
        int x0 = 50, x1 = 60, z0 = 8, z1 = 44;
        b.fill(x0, -1, z0, x1, -1, z1, Blocks.POLISHED_BLACKSTONE);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (r.nextFloat() < 0.15f) b.set(x, -1, z, Blocks.BLACKSTONE);
        // 크레인 골조 (높이 8)
        for (int z = z0; z <= z1; z += 9) {
            b.fill(x0, 0, z, x0, 8, z, Blocks.POLISHED_ANDESITE);
            b.fill(x1, 0, z, x1, 8, z, Blocks.POLISHED_ANDESITE);
            b.fill(x0, 8, z, x1, 8, z, Blocks.POLISHED_BASALT.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        for (int x : new int[]{x0, x1}) b.fill(x, 8, z0, x, 8, z1, Blocks.POLISHED_BASALT.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z));
        b.fill(55, 8, z0, 55, 8, z1, Blocks.POLISHED_BASALT.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z));
        // 철골렘 우리 4개 (5×5 철창, 위에서 쇠사슬)
        for (int k = 0; k < 4; k++) {
            int cz = z0 + 2 + k * 9, cx = 53;
            for (int y = 0; y <= 4; y++)
                for (int x = cx; x <= cx + 4; x++)
                    for (int z = cz; z <= cz + 4; z++) {
                        boolean edge = x == cx || x == cx + 4 || z == cz || z == cz + 4 || y == 4;
                        if (edge) b.set(x, y, z, Blocks.IRON_BARS);
                    }
            b.fill(cx + 2, 5, cz + 2, cx + 2, 7, cz + 2, Blocks.CHAIN);
            b.fill(cx + 1, 5, cz + 1, cx + 1, 7, cz + 1, Blocks.CHAIN);
            b.fill(cx + 3, 5, cz + 3, cx + 3, 7, cz + 3, Blocks.CHAIN);
            b.set(cx + 2, -1, cz + 2, Blocks.POLISHED_ANDESITE);
            b.spawnMob(EntityType.IRON_GOLEM, cx + 2, 0, cz + 2, g -> {
                g.getPersistentData().putBoolean(GangHQ.CAPTIVE, true);
                g.setNoAi(true);   // 쇠사슬에 묶여 꼼짝 못함
            });
            // 우리 옆 작업장: 용광로·용암 가마솥·모루·철 블록 더미
            int wz = cz + 6;
            if (wz < z1 - 1) {
                b.set(x0 + 1, 0, wz, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.EAST));
                b.set(x0 + 1, 1, wz, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.EAST));
                b.set(x0 + 2, 0, wz, Blocks.LAVA_CAULDRON);
                b.set(x0 + 3, 0, wz, Blocks.GRINDSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
                b.set(x1 - 1, 0, wz, Blocks.POLISHED_ANDESITE); b.set(x1 - 2, 0, wz, Blocks.POLISHED_ANDESITE); b.set(x1 - 1, 1, wz, Blocks.POLISHED_ANDESITE);
                b.set(x1 - 1, 0, wz + 1, Blocks.BROWN_TERRACOTTA);
                b.set(x0 + 1, 0, wz + 1, Blocks.CAMPFIRE);
            }
        }
        b.chest(x1 - 1, 0, z0 + 1, Direction.WEST, GANG_SUPPLY);
        for (int z = z0 + 4; z <= z1; z += 9) b.set(x0 + 1, 7, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.spawnMob(com.tycooncraft.registry.ModEntities.BRUTE.get(), x0 + 2, 0, z0 + 20);
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANGSTER.get(), x0 + 2, 0, z0 + 34);
    }

    /** 남쪽 마당: 막사·차고·바리케이드·깃발 */
    private void hqYard(int N) {
        StructureBuilder b = this;
        RandomSource r = b.random;
        BlockState air = Blocks.AIR.defaultBlockState();
        // 2층 막사 x4..20, z47..58
        int bx0 = 4, bx1 = 20, bz0 = 47, bz1 = 58;
        b.fill(bx0, -1, bz0, bx1, -1, bz1, Blocks.SPRUCE_PLANKS);
        for (int y = 0; y <= 8; y++)
            for (int x = bx0; x <= bx1; x++)
                for (int z = bz0; z <= bz1; z++) {
                    boolean edge = x == bx0 || x == bx1 || z == bz0 || z == bz1;
                    if (!edge) continue;
                    boolean post = (x == bx0 || x == bx1) && (z == bz0 || z == bz1);
                    b.set(x, y, z, post ? Blocks.STRIPPED_SPRUCE_LOG : y == 4 ? Blocks.STRIPPED_SPRUCE_LOG
                            : (y == 2 || y == 6) && (x + z) % 4 == 0 ? Blocks.GLASS_PANE : Blocks.SPRUCE_PLANKS);
                }
        b.fill(bx0 + 1, 4, bz0 + 1, bx1 - 1, 4, bz1 - 1, Blocks.SPRUCE_PLANKS);
        b.fill(bx0, 9, bz0, bx1, 9, bz1, Blocks.DARK_OAK_SLAB);
        b.fill(12, 0, bz0, 13, 2, bz0, air);   // 문 (북쪽)
        for (int y = 0; y <= 4; y++) b.set(bx1 - 1, y, bz1 - 1, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.WEST));
        for (int fl : new int[]{0, 5})
            for (int x = bx0 + 2; x <= bx1 - 3; x += 3) {
                bed(x, fl, bz1 - 2, Direction.NORTH, Blocks.RED_BED);
                b.set(x + 1, fl, bz1 - 1, Blocks.BARREL);
            }
        b.set(8, 3, 52, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.set(16, 3, 52, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.chest(bx0 + 1, 0, bz0 + 1, Direction.SOUTH, GANG_SUPPLY);
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANGSTER.get(), 9, 0, 51);
        b.spawnMob(com.tycooncraft.registry.ModEntities.OUTLAW.get(), 15, 5, 51);
        // 차고 x42..58, z47..58 (북쪽 트인 창고) + 무장 트럭
        int gx0 = 42, gx1 = 58, gz0 = 47, gz1 = 58;
        b.fill(gx0, -1, gz0, gx1, -1, gz1, Blocks.SMOOTH_STONE);
        for (int y = 0; y <= 6; y++) {
            for (int x = gx0; x <= gx1; x++) b.set(x, y, gz1, y % 3 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.ANDESITE);
            for (int z = gz0; z <= gz1; z++) { b.set(gx0, y, z, Blocks.ANDESITE); b.set(gx1, y, z, Blocks.ANDESITE); }
        }
        b.fill(gx0, 7, gz0, gx1, 7, gz1, Blocks.SMOOTH_STONE_SLAB);
        for (int x = gx0; x <= gx1; x += 4) b.fill(x, 0, gz0, x, 6, gz0, Blocks.POLISHED_ANDESITE);
        b.fill(gx0, 6, gz0, gx1, 6, gz0, Blocks.POLISHED_ANDESITE);
        for (int x = gx0 + 2; x <= gx1 - 2; x += 6) b.set(x, 6, 52, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        b.set(gx0 + 1, 0, gz1 - 1, Blocks.GRINDSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)); b.set(gx0 + 2, 0, gz1 - 1, Blocks.SMITHING_TABLE); b.set(gx1 - 1, 0, gz1 - 1, Blocks.BARREL);
        b.set(gx1 - 2, 0, gz1 - 1, Blocks.BARREL); b.set(gx1 - 1, 1, gz1 - 1, Blocks.BARREL);
        b.set(48, -1, 55, Blocks.BLACK_CONCRETE); b.set(49, -1, 55, Blocks.BLACK_CONCRETE);   // 기름 자국
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANG_TRUCK.get(), 50, 0, 53);
        // 마대 바리케이드 (대문 안쪽, 부서진 틈)
        for (int x = 24; x <= 38; x++) if (x < 29 || x > 33) { b.set(x, 0, 54, Blocks.MUD_BRICK_WALL); if (r.nextFloat() < 0.7f) b.set(x, 1, 54, Blocks.MUD_BRICK_SLAB); }
        for (int x = 22; x <= 40; x++) if ((x < 27 || x > 35) && r.nextFloat() < 0.8f) b.set(x, 0, 44, Blocks.MUD_BRICK_WALL);
        // 모닥불 + 통나무 의자
        for (int[] c : new int[][]{{23, 48}, {39, 48}}) {
            b.set(c[0], 0, c[1], Blocks.CAMPFIRE);
            b.set(c[0] - 2, 0, c[1], Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z));
            b.set(c[0] + 2, 0, c[1], Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z));
            b.set(c[0], 0, c[1] + 2, Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        // 깃대: 붉은·검은 깃발
        b.fill(25, 0, 35, 25, 9, 35, Blocks.SPRUCE_FENCE);
        b.fill(26, 7, 35, 29, 8, 35, Blocks.RED_WOOL);
        b.fill(26, 6, 35, 29, 6, 35, Blocks.BLACK_WOOL);
        b.set(27, 7, 35, Blocks.BLACK_WOOL);
        b.fill(37, 0, 35, 37, 9, 35, Blocks.SPRUCE_FENCE);
        b.fill(33, 7, 35, 36, 8, 35, Blocks.RED_WOOL);
        b.fill(33, 6, 35, 36, 6, 35, Blocks.BLACK_WOOL);
        b.set(35, 7, 35, Blocks.BLACK_WOOL);
        // 물자 더미
        for (int[] p : new int[][]{{16, 34}, {17, 34}, {16, 35}, {46, 34}, {47, 35}, {46, 35}, {22, 59}, {40, 59}, {41, 59}}) {
            b.set(p[0], 0, p[1], r.nextFloat() < 0.5f ? Blocks.BARREL : Blocks.HAY_BLOCK);
            if (r.nextFloat() < 0.4f) b.set(p[0], 1, p[1], Blocks.BARREL);
        }
        for (int x = 4; x <= N - 4; x += 8) b.set(x, 0, 42, Blocks.LANTERN);
        for (int[] l : new int[][]{{27, 33}, {35, 33}, {27, 45}, {35, 45}, {27, 58}, {35, 58}}) {
            b.fill(l[0], 0, l[1], l[0], 3, l[1], Blocks.POLISHED_DEEPSLATE_WALL);
            b.set(l[0], 4, l[1], Blocks.LANTERN);
        }
        // 마당 경비
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANGSTER.get(), 30, 0, 50);
        b.spawnMob(com.tycooncraft.registry.ModEntities.GANGSTER.get(), 33, 0, 41);
        b.spawnMob(com.tycooncraft.registry.ModEntities.OUTLAW.get(), 22, 0, 39);
        b.spawnMob(com.tycooncraft.registry.ModEntities.MERCENARY.get(), 40, 0, 39);
    }

    private void bed(int x, int y, int z, Direction facing, Block bed) {
        BlockState foot = bed.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, facing)
                .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
        set(x, y, z, foot);
        set(x + facing.getStepX(), y, z + facing.getStepZ(), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
    }

    // ── v0.24.0 산업 마을 (64×64, 기존의 2배) ──

    /** 상인 12명: {x, z, 번역 키, 직업} */
    private static final Object[][] TRADERS = {
            {22, 22, "trader.tycooncraft.food", VillagerProfession.FARMER, Blocks.YELLOW_WOOL},
            {26, 22, "trader.tycooncraft.builder", VillagerProfession.MASON, Blocks.LIGHT_GRAY_WOOL},
            {37, 22, "trader.tycooncraft.gear", VillagerProfession.ARMORER, Blocks.RED_WOOL},
            {41, 22, "trader.tycooncraft.gun", VillagerProfession.WEAPONSMITH, Blocks.BLACK_WOOL},
            {22, 41, "trader.tycooncraft.machines", VillagerProfession.TOOLSMITH, Blocks.BLUE_WOOL},
            {26, 41, "trader.tycooncraft.engineer", VillagerProfession.LIBRARIAN, Blocks.ORANGE_WOOL},
            {37, 41, "trader.tycooncraft.buyer", VillagerProfession.CLERIC, Blocks.GREEN_WOOL},
            {41, 41, "trader.tycooncraft.scrap_buyer", VillagerProfession.LEATHERWORKER, Blocks.BROWN_WOOL},
            {22, 26, "trader.tycooncraft.miner", VillagerProfession.CARTOGRAPHER, Blocks.CYAN_WOOL},
            {22, 37, "trader.tycooncraft.chemist", VillagerProfession.SHEPHERD, Blocks.LIME_WOOL},
            {41, 26, "trader.tycooncraft.vehicle", VillagerProfession.FLETCHER, Blocks.WHITE_WOOL},
            {41, 37, "trader.tycooncraft.pharmacist", VillagerProfession.BUTCHER, Blocks.PINK_WOOL},
    };
    public static final int VILLAGE_SIZE = 64;

    /** 상인 12명 + 주민 + 경비 골렘 (월드 생성 때는 청크가 실제로 로딩될 때 따로 배치) */
    private void traders() {
        for (Object[] t : TRADERS) {
            String key = (String) t[2];
            trader((int) t[0], 0, (int) t[1], key, (VillagerProfession) t[3], traderStock(key, random));
        }
        // 오가는 주민 (일거리 블록을 차지하지 않는 주민) + 아이들
        int[][] spots = {{31, 12}, {31, 52}, {12, 31}, {52, 31}, {26, 32}, {40, 30}, {31, 24}, {31, 39}, {8, 20}, {20, 50}, {50, 8}, {54, 50}};
        for (int i = 0; i < spots.length; i++) {
            int[] sp = spots[i];
            final boolean baby = i >= 8;
            spawnMob(EntityType.VILLAGER, sp[0], 0, sp[1], v -> {
                v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.NITWIT));
                if (baby) v.setAge(-24000);
                v.getPersistentData().putBoolean("tycooncraft_resident", true);
            });
        }
        spawnMob(EntityType.IRON_GOLEM, 31, 0, 18, g -> g.setPlayerCreated(false));
        spawnMob(EntityType.IRON_GOLEM, 31, 0, 46, g -> g.setPlayerCreated(false));
    }

    private void buildVillage() {
        StructureBuilder b = this;
        final int N = VILLAGE_SIZE - 1;
        b.fill(0, 0, 0, N, 16, N, Blocks.AIR);
        b.fill(0, -1, 0, N, -1, N, Blocks.GRASS_BLOCK);
        b.foundation(0, -10, 0, N, -2, N, Blocks.DIRT);

        // 큰길 (+자, 4칸) — 가장자리는 석재 벽돌
        b.fill(30, -1, 0, 33, -1, N, Blocks.POLISHED_ANDESITE);
        b.fill(0, -1, 30, N, -1, 33, Blocks.POLISHED_ANDESITE);
        for (int i = 0; i <= N; i++) {
            if (i < 19 || i > 44) {
                b.set(29, -1, i, Blocks.STONE_BRICKS); b.set(34, -1, i, Blocks.STONE_BRICKS);
                b.set(i, -1, 29, Blocks.STONE_BRICKS); b.set(i, -1, 34, Blocks.STONE_BRICKS);
            }
        }
        // v0.26.0 블랙마켓 맨홀 (서쪽 큰길 바닥)
        b.set(14, -1, 31, ModBlocks.MANHOLE.get());
        // 골목길
        b.fill(9, -1, 19, 9, -1, 44, Blocks.DIRT_PATH);
        b.fill(19, -1, 9, 44, -1, 9, Blocks.DIRT_PATH);
        b.fill(19, -1, 54, 44, -1, 54, Blocks.DIRT_PATH);
        b.fill(54, -1, 19, 54, -1, 44, Blocks.DIRT_PATH);

        // 중앙 광장
        b.fill(19, -1, 19, 44, -1, 44, Blocks.STONE_BRICKS);
        b.fill(20, -1, 20, 43, -1, 43, Blocks.SMOOTH_STONE);
        for (int x = 21; x <= 42; x += 3) for (int z = 21; z <= 42; z += 3) b.set(x, -1, z, Blocks.POLISHED_ANDESITE);
        // 분수 (8×8) + 시계탑 기둥
        b.fill(28, -1, 28, 35, -1, 35, Blocks.CHISELED_STONE_BRICKS);
        b.fill(28, 0, 28, 35, 0, 35, Blocks.STONE_BRICK_WALL);
        b.fill(29, 0, 29, 34, 0, 34, Blocks.AIR);
        b.fill(29, -1, 29, 34, -1, 34, Blocks.WATER);
        b.fill(31, -1, 31, 32, 6, 32, Blocks.STONE_BRICKS);
        b.fill(31, 7, 31, 32, 7, 32, Blocks.CHISELED_STONE_BRICKS);
        b.fill(30, 8, 30, 33, 8, 33, Blocks.STONE_BRICK_SLAB);
        for (int[] c : new int[][]{{30, 30}, {33, 30}, {30, 33}, {33, 33}}) b.set(c[0], 9, c[1], Blocks.LANTERN);
        b.set(31, 9, 31, Blocks.BELL);
        // 환전기 4대, 판매소 2대
        for (int[] c : new int[][]{{27, 27}, {36, 27}, {27, 36}, {36, 36}}) b.set(c[0], 0, c[1], ModBlocks.EXCHANGE.get());
        b.set(24, 0, 31, ModBlocks.SELL_STATION.get());
        b.set(39, 0, 32, ModBlocks.SELL_STATION.get());
        // 노점 12개
        for (Object[] t : TRADERS) b.stall((int) t[0], (int) t[1], (Block) t[4]);
        // 가로등
        for (int i = 4; i <= N - 4; i += 8) {
            if (i > 18 && i < 45) continue;
            b.lamp(28, i); b.lamp(35, i); b.lamp(i, 28); b.lamp(i, 35);
        }
        for (int[] c : new int[][]{{19, 19}, {44, 19}, {19, 44}, {44, 44}}) b.lamp(c[0], c[1]);

        if (clip == null) b.traders();

        // 주택가 (북서·남서) 8채
        b.house(2, 2, true); b.house(11, 2, true); b.house(2, 11, true); b.house(11, 11, true);
        b.house(2, 47, false); b.house(11, 47, false); b.house(2, 56, false); b.house(11, 56, false);
        // 북동: 공장 지구 (공장·굴뚝·물탱크)
        b.industryHall(VILLAGE_HALL[0], VILLAGE_HALL[1]);
        b.waterTower(51, 21);
        // 남동: 창고 + 밭
        b.storageYard(46, 47);
        b.fill(56, -1, 47, 62, -1, 61, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        b.fill(59, -1, 47, 59, -1, 61, Blocks.WATER);
        BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
        BlockState carrot = Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, 7);
        b.fill(56, 0, 47, 58, 0, 61, wheat);
        b.fill(60, 0, 47, 62, 0, 61, carrot);
        // 서쪽 끝: 사격장 (총기상 손님용)
        b.range(2, 22);
        // 울타리 (큰길 입구는 열어 둠) + 입구 아치
        for (int i = 0; i <= N; i++) {
            if (i >= 29 && i <= 34) continue;
            b.set(i, 0, 0, Blocks.SPRUCE_FENCE); b.set(i, 0, N, Blocks.SPRUCE_FENCE);
            b.set(0, 0, i, Blocks.SPRUCE_FENCE); b.set(N, 0, i, Blocks.SPRUCE_FENCE);
        }
        for (int[] g : new int[][]{{29, 0, 34, 0}, {29, N, 34, N}, {0, 29, 0, 34}, {N, 29, N, 34}}) {
            b.fill(g[0], 0, g[1], g[0], 4, g[1], Blocks.STONE_BRICKS);
            b.fill(g[2], 0, g[3], g[2], 4, g[3], Blocks.STONE_BRICKS);
            b.fill(g[0], 5, g[1], g[2], 5, g[3], Blocks.STONE_BRICK_SLAB);
            b.set((g[0] + g[2]) / 2, 4, (g[1] + g[3]) / 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private void lamp(int x, int z) {
        fill(x, 0, z, x, 2, z, Blocks.DARK_OAK_FENCE);
        set(x, 3, z, Blocks.LANTERN);
    }

    /** v0.43.40 공방 안쪽 줄 (공방 원점 기준 x, 블록) */
    public static final Object[][] VILLAGE_HALL_ROW = {
            {3, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.NORTH)},
            {4, Blocks.CRAFTING_TABLE.defaultBlockState()},
            {5, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, Direction.NORTH)},
            {6, Blocks.CRAFTING_TABLE.defaultBlockState()},
            {8, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.NORTH)},
            {9, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.SmokerBlock.FACING, Direction.NORTH)},
            {11, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, Direction.NORTH)},
            {12, Blocks.CRAFTING_TABLE.defaultBlockState()}};
    public static final int[] VILLAGE_HALL = {46, 2};

    /** 공방 건물 16×14: 벽돌 벽·유리창·굴뚝, 안에 작업대·용광로·장치 전시 (v0.30: 기계·전기 삭제) */
    private void industryHall(int x, int z) {
        hollow(x, -1, z, x + 15, 6, z + 13, Blocks.BRICKS);
        fill(x + 1, -1, z + 1, x + 14, -1, z + 12, Blocks.POLISHED_ANDESITE);
        for (int i = 0; i <= 15; i += 5) {
            fill(x + i, 0, z, x + i, 6, z, Blocks.DEEPSLATE_BRICKS);
            fill(x + i, 0, z + 13, x + i, 6, z + 13, Blocks.DEEPSLATE_BRICKS);
        }
        for (int i : new int[]{2, 7, 12}) {
            fill(x + i, 2, z, x + i + 1, 4, z, Blocks.GLASS);
            fill(x + i, 2, z + 13, x + i + 1, 4, z + 13, Blocks.GLASS);
        }
        fill(x, 0, z + 5, x, 2, z + 8, Blocks.AIR);           // 서쪽 큰 문
        fill(x, 7, z, x + 15, 7, z + 13, Blocks.DEEPSLATE_TILE_SLAB);
        fill(x + 1, -1, z + 6, x + 14, -1, z + 7, Blocks.YELLOW_CONCRETE);
        // 굴뚝
        fill(x + 13, 0, z + 2, x + 14, 14, z + 3, Blocks.BRICKS);
        fill(x + 13, 15, z + 2, x + 14, 15, z + 3, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, true));
        // v0.30 공방: 작업대·제작대·화로·용광로 + 자체 효과 장치 전시 (운송기 엔진·부유체·부스터·세터·리프트·포탑)
        Direction S = Direction.SOUTH, N = Direction.NORTH;
        set(x + 2, 0, z + 3, Blocks.CRAFTING_TABLE);
        set(x + 3, 0, z + 3, ModBlocks.GUN_WORKBENCH.get());
        set(x + 4, 0, z + 3, Blocks.CRAFTING_TABLE);
        set(x + 6, 0, z + 3, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, S));
        set(x + 7, 0, z + 3, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, S));
        set(x + 8, 0, z + 3, Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, S));
        set(x + 10, 0, z + 3, Blocks.ANVIL);
        set(x + 11, 0, z + 3, Blocks.SMITHING_TABLE);
        // v0.43.40 운송기 부품·기계 전시 삭제 (부숴서 공짜로 가져가던 것) → 제작대·화로·용광로 줄
        for (Object[] w : VILLAGE_HALL_ROW) set(x + (int) w[0], 0, z + 10, (BlockState) w[1]);
        for (int i = 2; i <= 13; i += 11) set(x + i, 5, z + 6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(x + 1, 0, z + 1, Blocks.CRAFTING_TABLE);
        chest(x + 1, 0, z + 12, Direction.EAST, VILLAGE_CHEST);
    }

    /** 물탱크 (4×4 다리 + 통) */
    private void waterTower(int x, int z) {
        for (int[] c : new int[][]{{0, 0}, {3, 0}, {0, 3}, {3, 3}}) fill(x + c[0], 0, z + c[1], x + c[0], 7, z + c[1], Blocks.DARK_OAK_LOG);
        fill(x - 1, 8, z - 1, x + 4, 8, z + 4, Blocks.SPRUCE_PLANKS);
        hollow(x - 1, 8, z - 1, x + 4, 12, z + 4, Blocks.SPRUCE_PLANKS);
        fill(x, 9, z, x + 3, 11, z + 3, Blocks.WATER);
        fill(x - 1, 13, z - 1, x + 4, 13, z + 4, Blocks.SPRUCE_SLAB);
        for (int y = 0; y <= 7; y++) set(x + 4, y, z + 1, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.EAST));
    }

    /** 창고 마당: 지붕 있는 창고 + 나무통·상자 더미 */
    private void storageYard(int x, int z) {
        fill(x, -1, z, x + 8, -1, z + 14, Blocks.GRAVEL);
        hollow(x, 0, z, x + 8, 4, z + 7, Blocks.SPRUCE_PLANKS);
        for (int[] c : new int[][]{{0, 0}, {8, 0}, {0, 7}, {8, 7}}) fill(x + c[0], 0, z + c[1], x + c[0], 4, z + c[1], Blocks.STRIPPED_SPRUCE_LOG);
        fill(x + 3, 0, z, x + 5, 2, z, Blocks.AIR);
        fill(x - 1, 5, z - 1, x + 9, 5, z + 8, Blocks.SPRUCE_SLAB);
        fill(x + 1, 0, z + 5, x + 7, 1, z + 6, Blocks.BARREL);
        chest(x + 1, 0, z + 1, Direction.SOUTH, null);
        chest(x + 7, 0, z + 1, Direction.SOUTH, null);
        chest(x + 4, 0, z + 6, Direction.NORTH, VILLAGE_CHEST);
        for (int[] c : new int[][]{{1, 10}, {2, 10}, {1, 11}, {5, 12}, {6, 12}, {6, 11}}) set(x + c[0], 0, z + c[1], Blocks.BARREL);
        set(x + 1, 1, z + 10, Blocks.BARREL);
        for (int[] c : new int[][]{{3, 9}, {4, 9}, {3, 13}}) set(x + c[0], 0, z + c[1], Blocks.HAY_BLOCK);
    }

    /** 사격장: 모래주머니 벽 + 과녁 */
    private void range(int x, int z) {
        fill(x, -1, z, x + 5, -1, z + 5, Blocks.COARSE_DIRT);
        fill(x, 0, z, x, 1, z + 5, Blocks.HAY_BLOCK);
        for (int i = 1; i <= 4; i += 3) set(x + 1, 0, z + i, Blocks.TARGET);
        fill(x + 5, 0, z, x + 5, 0, z + 5, Blocks.SANDSTONE_WALL);
    }
}
