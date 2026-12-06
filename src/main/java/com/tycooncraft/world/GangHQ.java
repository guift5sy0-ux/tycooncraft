package com.tycooncraft.world;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.mob.CartelBoss;
import com.tycooncraft.mob.GunnerEntity;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * v0.43.16 갱단 본거지 (63×63) 운영:
 * <ul>
 *  <li>본거지 안에 플레이어가 있으면 5초마다 40% 확률로 갱단원 1~2명이 마당에 계속 나타남 (본거지당 최대 12명, 변종 25%)</li>
 *  <li>접속한 모든 플레이어(생존 모드)가 3등급 이상 갑옷을 한 번이라도 얻으면 → 본거지에 들어갈 때 카르텔 두목이 보스 홀에 확정 등장</li>
 *  <li>두목을 쓰러뜨리면 그 본거지의 포로(주민·철골렘)가 풀려나고, 두목은 3일 뒤 다시 자리를 잡음</li>
 * </ul>
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class GangHQ {
    public static final int SIZE = 62;
    /** 새 본거지에서 두목이 서는 곳 (보스 홀 왕좌 앞) */
    public static final int[] THRONE = {31, 0, 15};
    public static final String CAPTIVE = "tycooncraft_captive", HQ_TAG = "tycooncraft_hq", ARMOR_FLAG = "tycooncraft_t3_armor";
    public static final float SPAWN_CHANCE = 0.4f, VARIANT = 0.25f;
    public static final int CAP = 12, BOSS_RESPAWN_DAYS = 3;
    /** 시험·명령어로 즉석에서 지은 본거지 (월드 생성 구조물이 아니라 구조물 정보가 없음) */
    public static final List<long[]> MANUAL = new ArrayList<>();
    public static int spawned, bossSpawns, unlockAnnounced;
    public static boolean testUnlocked;

    // ── 3등급 이상 갑옷 ──
    private static Set<Item> T3;

    static Set<Item> t3() {
        if (T3 == null) T3 = Set.of(ModItems.VEST_3.get(), ModItems.HELMET_3.get(), ModItems.PANTS_3.get(), ModItems.BOOTS_3.get(),
                ModItems.HELMET_4.get(), ModItems.VEST_4.get(), ModItems.JUGGERNAUT_LEGGINGS.get(), ModItems.COMBAT_BOOTS.get());
        return T3;
    }

    static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean hasT3(Player p) {
        for (ItemStack s : p.getInventory().items) if (t3().contains(s.getItem())) return true;
        for (ItemStack s : p.getInventory().armor) if (t3().contains(s.getItem())) return true;
        return t3().contains(p.getOffhandItem().getItem());
    }

    public static boolean flagged(Player p) {
        return persisted(p).getBoolean(ARMOR_FLAG);
    }

    /** 생존 모드로 접속한 모든 플레이어가 3등급 이상 갑옷을 얻었는가 */
    public static boolean unlocked(MinecraftServer s) {
        if (testUnlocked) return true;
        int n = 0;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator()) continue;
            n++;
            if (!flagged(p)) return false;
        }
        return n > 0;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        MinecraftServer s = e.getServer();
        if (s.getTickCount() % 40 == 0) {
            boolean before = unlocked(s);
            for (ServerPlayer p : s.getPlayerList().getPlayers())
                if (!flagged(p) && hasT3(p)) persisted(p).putBoolean(ARMOR_FLAG, true);
            if (!before && unlocked(s)) unlockAnnounced++;   // v0.43.18: 알림 문구 없음
        }
        if (s.getTickCount() % 10 == 5) {   // v0.43.34 철창이 뚫린 우리의 철골렘은 바로 풀려나 갱단에게 달려듦
            ServerLevel l = s.overworld();
            for (ServerPlayer p : l.players()) {
                if (p.isSpectator()) continue;
                checkCages(l, p.getBoundingBox().inflate(48, 16, 48));
            }
        }
        if (s.getTickCount() % 100 != 0) return;
        ServerLevel ow = s.overworld();
        Data.get(ow);   // 명령어로 지은 본거지 목록 불러오기
        Set<Long> done = new HashSet<>();
        for (ServerPlayer p : ow.players()) {
            if (p.isSpectator()) continue;
            VillageRefit.check(ow, p);
            int[] hq = find(ow, p.blockPosition());
            if (hq == null || !done.add(BlockPos.asLong(hq[0], hq[1], hq[2]))) continue;
            tickHQ(ow, hq);
        }
    }

    public static int golemsFreed;

    public static void checkCages(ServerLevel l, AABB area) {
        for (IronGolem g : l.getEntitiesOfClass(IronGolem.class, area, g -> g.getPersistentData().getBoolean(CAPTIVE)))
            if (cageBroken(l, g)) releaseGolem(l, g);
    }

    /** 철골렘 우리(가로세로 5칸, 높이 4칸 철창)의 옆면 철창이 하나라도 없어졌나 */
    static boolean cageBroken(ServerLevel l, IronGolem g) {
        BlockPos c = g.blockPosition();
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2) continue;
                for (int y = 0; y <= 3; y++) {
                    BlockPos b = c.offset(dx, y, dz);
                    if (!l.isLoaded(b)) return false;
                    if (!l.getBlockState(b).is(Blocks.IRON_BARS)) return true;
                }
            }
        return false;
    }

    /** 풀려난 철골렘: 사슬을 끊고 가장 가까운 갱단원을 공격 (갱단원도 철골렘을 노림) */
    static void releaseGolem(ServerLevel l, IronGolem g) {
        g.getPersistentData().remove(CAPTIVE);
        g.setNoAi(false);
        g.setPlayerCreated(true);   // 플레이어 편 (플레이어는 안 때림)
        g.setPersistenceRequired();
        BlockPos c = g.blockPosition();
        for (BlockPos b : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(1, 4, 1)))
            if (l.getBlockState(b).is(Blocks.CHAIN)) l.destroyBlock(b, false);
        GunnerEntity near = null;
        double best = 40 * 40;
        for (GunnerEntity e : l.getEntitiesOfClass(GunnerEntity.class, g.getBoundingBox().inflate(40), GunnerEntity::isAlive)) {
            double d = e.distanceToSqr(g);
            if (d < best) { best = d; near = e; }
        }
        if (near != null) g.setTarget(near);
        l.playSound(null, g.getX(), g.getY(), g.getZ(), net.minecraft.sounds.SoundEvents.IRON_GOLEM_REPAIR, net.minecraft.sounds.SoundSource.NEUTRAL, 1.2f, 0.7f);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER, g.getX(), g.getY() + 2.4, g.getZ(), 6, 0.5, 0.3, 0.5, 0);
        golemsFreed++;
    }

    /** v0.43.28: 명령어로 지은 본거지 — 월드에 저장해서 다시 접속해도 갱단 보충·보스 등장이 됨 */
    public static void addManual(ServerLevel l, BlockPos o) {
        Data d = Data.get(l);
        MANUAL.removeIf(m -> m[0] == o.getX() && m[2] == o.getZ());
        MANUAL.add(new long[]{o.getX(), o.getY(), o.getZ(), SIZE});
        d.setDirty();
    }

    /** 이 위치가 속한 본거지 {원점 x, y, z, 크기} */
    public static int[] find(ServerLevel l, BlockPos pos) {
        for (long[] m : MANUAL) {
            int x = (int) m[0], y = (int) m[1], z = (int) m[2], n = (int) m[3];
            if (pos.getX() >= x - 2 && pos.getX() <= x + n + 2 && pos.getZ() >= z - 2 && pos.getZ() <= z + n + 2 && Math.abs(pos.getY() - y) < 24)
                return new int[]{x, y, z, n};
        }
        StructureStart st = l.structureManager().getStructureWithPieceAt(pos, WorldGen.structureTag("hideout"));
        if (st == null || !st.isValid() || st.getPieces().isEmpty()) return null;
        if (!(st.getPieces().get(0) instanceof com.tycooncraft.world.gen.TycoonPiece tp)) return null;
        BoundingBox bb = tp.getBoundingBox();
        BlockPos o = tp.origin();
        return new int[]{o.getX(), o.getY(), o.getZ(), bb.getXSpan() - 3};
    }

    static AABB box(int[] hq) {
        return new AABB(hq[0] - 1, hq[1] - 3, hq[2] - 1, hq[0] + hq[3] + 2, hq[1] + 18, hq[2] + hq[3] + 2);
    }

    public static void tickHQ(ServerLevel l, int[] hq) {
        RandomSource r = l.random;
        AABB box = box(hq);
        BlockPos center = new BlockPos(hq[0] + hq[3] / 2, hq[1], hq[2] + hq[3] / 2);
        // 갱단원 보충
        int alive = l.getEntitiesOfClass(GunnerEntity.class, box, g -> !(g instanceof CartelBoss) && g.isAlive()).size();
        if (alive < CAP && r.nextFloat() < SPAWN_CHANCE) {
            int n = 1 + (r.nextFloat() < 0.4f ? 1 : 0);
            for (int i = 0; i < n; i++) {
                BlockPos at = yardSpot(l, r, hq);
                if (at == null) break;
                EntityType<GunnerEntity> type = pick(r);
                GunnerEntity g = type.create(l);
                if (g == null) continue;
                g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
                g.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
                g.getPersistentData().putLong(HQ_TAG, BlockPos.asLong(hq[0], hq[1], hq[2]));
                g.restrictTo(center, hq[3] / 2 + 6);
                g.setPersistenceRequired();
                if (l.addFreshEntity(g)) spawned++;
            }
        }
        ensureVault(l, hq);
        convertValuables(l, hq);
        // 카르텔 두목 확정 등장
        if (!unlocked(l.getServer())) return;
        // 본거지 전체 엔티티가 올라온 뒤에만 판단 (아직 안 불러온 두목을 못 보고 하나 더 세우지 않게)
        for (int[] c : new int[][]{{0, 0}, {hq[3], 0}, {0, hq[3]}, {hq[3], hq[3]}, {hq[3] / 2, hq[3] / 2}})
            if (!l.isPositionEntityTicking(new BlockPos(hq[0] + c[0], hq[1], hq[2] + c[1]))) return;
        if (!l.getEntitiesOfClass(CartelBoss.class, box.inflate(24)).isEmpty()) return;
        Data d = Data.get(l);
        long key = BlockPos.asLong(hq[0], hq[1], hq[2]);
        long next = d.next(key);
        if (next != Long.MAX_VALUE && day(l) < next) return;   // MAX = 세웠는데 사라짐(처치 아님) → 다시 세움
        BlockPos at = hq[3] >= SIZE ? new BlockPos(hq[0] + THRONE[0], hq[1] + THRONE[1], hq[2] + THRONE[2])
                : new BlockPos(hq[0] + 16, hq[1], hq[2] + 10);   // 예전(31×31) 본거지: 창고 안
        if (!l.isPositionEntityTicking(at)) return;
        CartelBoss boss = ModEntities.CARTEL_BOSS.get().create(l);
        if (boss == null) return;
        boss.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
        boss.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        boss.getPersistentData().putLong(HQ_TAG, key);
        boss.restrictTo(center, hq[3] / 2 + 14);
        if (l.addFreshEntity(boss)) {
            bossSpawns++;
            d.set(key, Long.MAX_VALUE);   // 살아 있는 동안은 다시 안 세움 (죽으면 3일 뒤)
        }
    }

    /** v0.43.33 예전에 지은 본거지의 진짜 금·철·에메랄드·원석·석탄 블록과 모루를 장식용(부수면 안 나옴)으로 한 번 바꿈 */
    public static int converted;

    static void convertValuables(ServerLevel l, int[] hq) {
        if (hq[3] < SIZE) return;
        Data d = Data.get(l);
        long flag = BlockPos.asLong(hq[0], hq[1], hq[2]) ^ 0x5DEECE66EL;   // v0.43.40 새 키: 장식 블록 바꾼 본거지도 한 번 더
        if (d.next(flag) != 0) return;
        if (!l.isLoaded(new BlockPos(hq[0], hq[1], hq[2])) || !l.isLoaded(new BlockPos(hq[0] + SIZE, hq[1], hq[2] + SIZE))
                || !l.isLoaded(new BlockPos(hq[0] + SIZE, hq[1], hq[2])) || !l.isLoaded(new BlockPos(hq[0], hq[1], hq[2] + SIZE))) return;
        var m = new BlockPos.MutableBlockPos();
        for (int x = -1; x <= SIZE + 1; x++)
            for (int z = -1; z <= SIZE + 1; z++)
                for (int y = -2; y <= 16; y++) {
                    m.set(hq[0] + x, hq[1] + y, hq[2] + z);
                    var st = l.getBlockState(m);
                    // v0.43.40 금·철 모양 장식 블록도 평범한 블록으로 (판매 불가, 부수면 그대로 나옴)
                    net.minecraft.world.level.block.Block to = st.is(Blocks.GOLD_BLOCK) || st.is(com.tycooncraft.registry.ModBlocks.HQ_GOLD.get()) ? Blocks.YELLOW_TERRACOTTA
                            : st.is(Blocks.IRON_BLOCK) || st.is(com.tycooncraft.registry.ModBlocks.HQ_IRON.get()) ? Blocks.POLISHED_ANDESITE
                            : st.is(Blocks.EMERALD_BLOCK) || st.is(com.tycooncraft.registry.ModBlocks.HQ_EMERALD.get()) ? Blocks.GREEN_TERRACOTTA
                            : st.is(Blocks.RAW_IRON_BLOCK) || st.is(com.tycooncraft.registry.ModBlocks.HQ_RAW_IRON.get()) ? Blocks.BROWN_TERRACOTTA
                            : st.is(Blocks.COAL_BLOCK) || st.is(com.tycooncraft.registry.ModBlocks.HQ_COAL.get()) ? Blocks.BLACK_TERRACOTTA
                            : st.is(net.minecraft.tags.BlockTags.ANVIL) ? Blocks.GRINDSTONE : null;
                    if (to == null) continue;
                    l.setBlock(m, to == Blocks.GRINDSTONE ? Blocks.GRINDSTONE.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR) : to.defaultBlockState(), 2);
                    converted++;
                }
        d.set(flag, 1);
    }

    /** v0.43.25 보스 홀 금고실 안쪽의 카르텔 금고 (카르텔 열쇠로 엶). 예전에 지은 본거지에도 생김 */
    public static final int[] VAULT = {46, 0, 10};
    public static int vaultsPlaced;

    static void ensureVault(ServerLevel l, int[] hq) {
        if (hq[3] < SIZE) return;
        BlockPos v = new BlockPos(hq[0] + VAULT[0], hq[1] + VAULT[1], hq[2] + VAULT[2]);
        if (!l.isLoaded(v) || l.getBlockState(v).is(com.tycooncraft.registry.ModBlocks.LOCKED_CHEST.get())) return;
        l.setBlock(v, com.tycooncraft.registry.ModBlocks.LOCKED_CHEST.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.WEST), 3);
        if (l.getBlockEntity(v) instanceof com.tycooncraft.blackmarket.LockedChestBlockEntity be) be.restock(l.random, com.tycooncraft.blackmarket.LockedChestBlockEntity.CARTEL);
        vaultsPlaced++;
    }

    static EntityType<GunnerEntity> pick(RandomSource r) {
        if (r.nextFloat() < VARIANT) {
            int k = r.nextInt(10);
            return k < 4 ? ModEntities.ENFORCER.get() : k < 7 ? ModEntities.BRUTE.get() : ModEntities.MARKSMAN.get();
        }
        int k = r.nextInt(10);
        return k < 5 ? ModEntities.GANGSTER.get() : k < 8 ? ModEntities.OUTLAW.get() : ModEntities.MERCENARY.get();
    }

    /** 마당의 빈 땅 (지붕 위 X, 플레이어 바로 옆 X) */
    static BlockPos yardSpot(ServerLevel l, RandomSource r, int[] hq) {
        for (int tries = 0; tries < 16; tries++) {
            int x = hq[0] + 3 + r.nextInt(hq[3] - 5), z = hq[2] + 3 + r.nextInt(hq[3] - 5);
            BlockPos p = new BlockPos(x, hq[1], z);
            if (!l.isPositionEntityTicking(p)) continue;
            if (!l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir() || !l.getBlockState(p.above(2)).isAir()) continue;
            if (!l.getBlockState(p.below()).isSolidRender(l, p.below())) continue;
            if (!l.canSeeSky(p.above(2))) continue;   // 건물 안(감옥·보스 홀)엔 안 생김
            if (l.getNearestPlayer(x + 0.5, p.getY(), z + 0.5, 10, false) != null) continue;
            return p;
        }
        return null;
    }

    /** 두목 사망: 본거지 포로 해방 + 3일 뒤 재등장. 풀려난 수 반환 */
    public static int onBossDeath(ServerLevel l, CartelBoss boss) {
        long key = boss.getPersistentData().getLong(HQ_TAG);
        AABB area;
        if (key != 0) {
            BlockPos o = BlockPos.of(key);
            int[] hq = find(l, o.offset(SIZE / 2, 1, SIZE / 2));
            area = hq != null ? box(hq) : boss.getBoundingBox().inflate(48, 12, 48);
            Data.get(l).set(key, day(l) + BOSS_RESPAWN_DAYS);
        } else area = boss.getBoundingBox().inflate(48, 12, 48);
        int freed = 0;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, area, e -> e.getPersistentData().getBoolean(CAPTIVE))) {
            e.getPersistentData().remove(CAPTIVE);
            if (e instanceof IronGolem g) {
                g.setNoAi(false);
                g.setPlayerCreated(true);   // 풀어준 플레이어 편
            }
            if (e instanceof Mob m) m.setPersistenceRequired();
            BlockPos c = e.blockPosition();
            for (BlockPos b : BlockPos.betweenClosed(c.offset(-3, 0, -3), c.offset(3, 4, 3)))
                if (l.getBlockState(b).is(Blocks.IRON_BARS) || l.getBlockState(b).is(Blocks.CHAIN)) l.destroyBlock(b, false);
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 1.5, e.getZ(), 12, 0.6, 0.6, 0.6, 0);
            if (e instanceof Villager v) v.playCelebrateSound();
            freed++;
        }
        return freed;
    }

    static long day(ServerLevel l) {
        return l.getServer().overworld().getDayTime() / 24000L;
    }

    /** 본거지별 다음 두목 등장일 */
    public static class Data extends SavedData {
        static Object loadedFor;
        final java.util.Map<Long, Long> next = new java.util.HashMap<>();

        static Data get(ServerLevel l) {
            var st = l.getServer().overworld().getDataStorage();
            if (loadedFor != st) {   // 다른 월드로 들어가면 예전 월드의 수동 본거지 목록을 비움
                loadedFor = st;
                MANUAL.clear();
            }
            return st.computeIfAbsent(new Factory<>(Data::new, Data::load), "tycooncraft_gang_hq");
        }

        long next(long key) {
            return next.getOrDefault(key, 0L);
        }

        void set(long key, long v) {
            next.put(key, v);
            setDirty();
        }

        static Data load(CompoundTag t, HolderLookup.Provider r) {
            Data d = new Data();
            long[] k = t.getLongArray("k"), v = t.getLongArray("v");
            for (int i = 0; i < Math.min(k.length, v.length); i++) d.next.put(k[i], v[i]);
            MANUAL.clear();
            long[] m = t.getLongArray("m");
            for (int i = 0; i + 3 < m.length; i += 4) MANUAL.add(new long[]{m[i], m[i + 1], m[i + 2], m[i + 3]});
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            t.putLongArray("k", next.keySet().stream().mapToLong(Long::longValue).toArray());
            t.putLongArray("v", next.values().stream().mapToLong(Long::longValue).toArray());
            long[] m = new long[MANUAL.size() * 4];
            for (int i = 0; i < MANUAL.size(); i++) System.arraycopy(MANUAL.get(i), 0, m, i * 4, 4);
            t.putLongArray("m", m);
            return t;
        }
    }

    private GangHQ() {}
}
