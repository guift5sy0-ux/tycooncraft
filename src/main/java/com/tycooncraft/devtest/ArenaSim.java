package com.tycooncraft.devtest;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/**
 * v0.43.25 시험용 투기장 (TC_ARENA): 모드 몹끼리 실제로 싸움 붙여서 'A n마리 vs B m마리' 승패 기록.
 * 서로 가장 가까운 상대를 계속 겨누게 강제. 여러 판을 멀리 떨어진 곳에서 동시에.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class ArenaSim {
    static final boolean ON = System.getenv("TC_ARENA") != null;
    public static volatile boolean done;
    static final boolean MATRIX = System.getenv("TC_MATRIX") != null;
    static final int PAR = MATRIX ? 10 : 6, LIMIT = 3600, GAP = 220;
    static boolean started;
    static int startTick;

    record Spec(String a, int na, String b, int nb, int trial, Job job) {
        Spec(String a, int na, String b, int nb, int trial) { this(a, na, b, nb, trial, null); }
    }

    static final class Battle {
        Spec s;
        int slot, t0;
        BlockPos at;
        final List<Mob> A = new ArrayList<>(), B = new ArrayList<>();
        float hpA0, hpB0;
        int goneA, goneB;
        Job job;
    }

    /** 이 투기장 판에서 서로 다른 편인지 (같은 세력끼리도 싸우게). 투기장이 아니면 항상 false → 평소 동작 그대로 */
    public static boolean foes(net.minecraft.world.entity.Entity a, net.minecraft.world.entity.Entity b) {
        if (!ON || a == null || b == null) return false;
        int sa = side(a), sb = side(b);
        return sa != 0 && sb != 0 && sa != sb;
    }

    static int side(net.minecraft.world.entity.Entity e) {
        var t = e.getTags();
        return t.contains("arena_a") ? 1 : t.contains("arena_b") ? 2 : 0;
    }

    // ---------- 전 유닛 리그전 (TC_MATRIX): 1대1 → 진 쪽을 몇 마리 붙여야 이기는지 찾기 ----------
    static final String[] UNITS = {"gangster", "mercenary", "outlaw", "enforcer", "brute", "marksman", "cartel_boss", "gang_truck",
            "mutant_spider", "village_guard", "destroyer", "scout", "aerial"};
    static final int[] LADDER = {1, 2, 3, 4, 5, 6, 8, 10, 12, 14, 16, 20, 24};
    static final int TRIALS = 3;

    static final class Job {
        final String x, y;
        String w, l;
        int lo = 1, hi = -1, k, xWins, yWins, pend;
        final List<String> wins = new ArrayList<>();
        final StringBuilder hist = new StringBuilder();
        Job(String x, String y) { this.x = x; this.y = y; }

        void begin() {
            for (int t = 0; t < TRIALS; t++)
                QUEUE.add(t % 2 == 0 ? new Spec(x, 1, y, 1, t, this) : new Spec(y, 1, x, 1, t, this));
            pend = TRIALS;
        }

        void result(String winnerId) {
            wins.add(winnerId == null ? "-" : winnerId);
            if (--pend > 0) return;
            if (w == null) {   // 1대1 끝
                for (String id : wins) { if (id.equals(x)) xWins++; else if (id.equals(y)) yWins++; }
                w = xWins >= yWins ? x : y;
                l = w.equals(x) ? y : x;
                hist.append("1v1 ").append(xWins).append('-').append(yWins);
                if ((w.equals(x) ? yWins : xWins) >= 2) { finish(1); return; }
                next(2);
            } else {
                int lw = 0;
                for (String id : wins) if (id.equals(l)) lw++;
                hist.append(" | ").append(k).append(':').append(lw).append('/').append(TRIALS);
                if (lw >= 2) hi = k; else lo = k;
                if (hi < 0) {
                    if (k >= 24) { finish(-1); return; }
                    next(k < 4 ? 4 : k < 8 ? 8 : k < 16 ? 16 : 24);
                } else {
                    List<Integer> mid = new ArrayList<>();
                    for (int v : LADDER) if (v > lo && v < hi) mid.add(v);
                    if (mid.isEmpty()) { finish(hi); return; }
                    next(mid.get(mid.size() / 2));
                }
            }
        }

        void next(int n) {
            k = n;
            wins.clear();
            for (int t = 0; t < TRIALS; t++) QUEUE.add(new Spec(l, n, w, 1, t, this));
            pend = TRIALS;
        }

        void finish(int ratio) {
            System.out.println("[AUTOTEST] MATRIX " + x + " " + y + " strong=" + w + " weak=" + l + " ratio=" + (ratio < 0 ? ">24" : String.valueOf(ratio))
                    + " hist=" + hist);
        }
    }

    static final Deque<Spec> QUEUE = new ArrayDeque<>();
    static final List<Battle> RUN = new ArrayList<>();
    static final boolean[] BUSY = new boolean[PAR];

    static Supplier<? extends EntityType<? extends Mob>> type(String id) {
        return switch (id) {
            case "gangster" -> ModEntities.GANGSTER;
            case "mercenary" -> ModEntities.MERCENARY;
            case "outlaw" -> ModEntities.OUTLAW;
            case "enforcer" -> ModEntities.ENFORCER;
            case "brute" -> ModEntities.BRUTE;
            case "marksman" -> ModEntities.MARKSMAN;
            case "cartel_boss" -> ModEntities.CARTEL_BOSS;
            case "gang_truck" -> ModEntities.GANG_TRUCK;
            case "mutant_spider" -> ModEntities.MUTANT_SPIDER;
            case "village_guard" -> ModEntities.VILLAGE_GUARD;
            case "destroyer" -> ModEntities.DESTROYER_GOLEM;
            case "scout" -> ModEntities.SCOUT_DESTROYER;
            case "aerial" -> ModEntities.AERIAL_DESTROYER;
            default -> throw new IllegalArgumentException(id);
        };
    }

    static void plan() {
        if (MATRIX) {
            for (int i = 0; i < UNITS.length; i++)
                for (int j = i + 1; j < UNITS.length; j++) new Job(UNITS[i], UNITS[j]).begin();
            return;
        }
        if (System.getenv("TC_ARENA2") != null) {   // 재확인: 멀리 밀려나 사라지는 경우 확인
            for (int trial = 0; trial < 2; trial++) {
                for (int n = 3; n <= 5; n++) QUEUE.add(new Spec("brute", n, "destroyer", 1, trial));
                for (int n = 1; n <= 3; n++) QUEUE.add(new Spec("gang_truck", n, "destroyer", 1, trial));
            }
            return;
        }
        String[][] vsGolem = {
                {"gangster", "5,6,7,8,10"}, {"mercenary", "2,3,4"}, {"outlaw", "3,4,5,6"},
                {"enforcer", "3,4,5,6"}, {"brute", "2,3,4"}, {"marksman", "3,4,5,6,8"},
                {"gang_truck", "1"}, {"mutant_spider", "3,4,5"}, {"village_guard", "1,2,3"}};
        for (int trial = 0; trial < 3; trial++) {
            for (String[] m : vsGolem)
                for (String n : m[1].split(",")) QUEUE.add(new Spec(m[0], Integer.parseInt(n), "destroyer", 1, trial));
            for (int g = 1; g <= 2; g++) QUEUE.add(new Spec("cartel_boss", 1, "destroyer", g, trial));
            QUEUE.add(new Spec("gang_truck", 1, "destroyer", 2, trial));
            for (int n = 1; n <= 2; n++) QUEUE.add(new Spec("scout", n, "gangster", 1, trial));
            for (int n = 1; n <= 2; n++) QUEUE.add(new Spec("gangster", n, "scout", 1, trial));
            for (int n : new int[]{6, 8, 10, 12}) QUEUE.add(new Spec("mercenary", n, "aerial", 1, trial));
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (!ON || done) return;
        MinecraftServer s = e.getServer();
        ServerLevel l = s.overworld();
        if (!started) {
            if (s.getPlayerList().getPlayers().isEmpty() || s.getTickCount() < 200) return;
            started = true;
            startTick = s.getTickCount();
            s.setDifficulty(Difficulty.NORMAL, true);
            l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, s);
            l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, s);
            l.setDayTime(6000);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            plan();
            System.out.println("[AUTOTEST] ARENA start battles=" + QUEUE.size());
        }
        while (!QUEUE.isEmpty()) {
            int slot = -1;
            for (int i = 0; i < PAR; i++) if (!BUSY[i]) { slot = i; break; }
            if (slot < 0) break;
            start(l, QUEUE.poll(), slot);
        }
        int now = s.getTickCount();
        for (var it = RUN.iterator(); it.hasNext(); ) {
            Battle b = it.next();
            for (Mob m : b.A) if (m.isRemoved() && !m.isDeadOrDying()) b.goneA++;
            for (Mob m : b.B) if (m.isRemoved() && !m.isDeadOrDying()) b.goneB++;
            if ((now - b.t0) % 10 == 5) adopt(l, b);
            b.A.removeIf(m -> !m.isAlive());
            b.B.removeIf(m -> !m.isAlive());
            if ((now - b.t0) % 10 == 0) {
                retarget(b.A, b.B);
                retarget(b.B, b.A);
            }
            boolean end = b.A.isEmpty() || b.B.isEmpty() || now - b.t0 > LIMIT;
            if (!end) continue;
            float hpA = 0, hpB = 0;
            for (Mob m : b.A) hpA += m.getHealth();
            for (Mob m : b.B) hpB += m.getHealth();
            String win = b.B.isEmpty() && !b.A.isEmpty() ? "A" : b.A.isEmpty() && !b.B.isEmpty() ? "B" : b.A.isEmpty() ? "draw"
                    : (hpA / b.hpA0 > hpB / b.hpB0 ? "A(time)" : "B(time)");
            System.out.println(String.format("[AUTOTEST] ARENA %s x%d vs %s x%d trial=%d winner=%s ticks=%d aliveA=%d aliveB=%d hpA=%.0f%% hpB=%.0f%% goneA=%d goneB=%d",
                    b.s.a(), b.s.na(), b.s.b(), b.s.nb(), b.s.trial(), win, now - b.t0, b.A.size(), b.B.size(), 100 * hpA / b.hpA0, 100 * hpB / b.hpB0, b.goneA, b.goneB));
            clear(l, b.at);
            BUSY[b.slot] = false;
            it.remove();
            if (b.s.job() != null) b.s.job().result(win.startsWith("A") ? b.s.a() : win.startsWith("B") ? b.s.b() : null);
        }
        if (QUEUE.isEmpty() && RUN.isEmpty()) {
            done = true;
            System.out.println("[AUTOTEST] ARENA done ticks=" + (now - startTick));
        }
    }

    static final int FLOOR_Y = 80;

    /** 판마다 평평한 빈 투기장 (마을·구조물 속에 끼어 질식하지 않게): 바닥 돌, 위로 30칸 비움 */
    static BlockPos slotPos(ServerLevel l, int slot) {
        return new BlockPos(2000 + slot * GAP, FLOOR_Y, 2000);
    }

    static void flatten(ServerLevel l, BlockPos at) {
        var stone = net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var m = new BlockPos.MutableBlockPos();
        for (int dx = -40; dx <= 40; dx++)
            for (int dz = -40; dz <= 40; dz++) {
                l.setBlock(m.set(at.getX() + dx, FLOOR_Y - 1, at.getZ() + dz), stone, 2);
                for (int dy = 0; dy < 30; dy++) {
                    m.set(at.getX() + dx, FLOOR_Y + dy, at.getZ() + dz);
                    if (!l.getBlockState(m).isAir()) l.setBlock(m, air, 2);
                }
            }
    }

    static void start(ServerLevel l, Spec s, int slot) {
        Battle b = new Battle();
        b.s = s;
        b.slot = slot;
        int x = 2000 + slot * GAP, z = 2000;
        for (int cx = (x - 96) >> 4; cx <= (x + 96) >> 4; cx++)
            for (int cz = (z - 96) >> 4; cz <= (z + 96) >> 4; cz++) {
                l.setChunkForced(cx, cz, true);
                l.getChunk(cx, cz);
            }
        b.at = slotPos(l, slot);
        clear(l, b.at);
        flatten(l, b.at);
        spawn(l, s.a(), s.na(), b.at.offset(0, 0, -12), b.A, "arena_a");
        spawn(l, s.b(), s.nb(), b.at.offset(0, 0, 12), b.B, "arena_b");
        for (Mob m : b.A) b.hpA0 += m.getMaxHealth();
        for (Mob m : b.B) b.hpB0 += m.getMaxHealth();
        b.t0 = l.getServer().getTickCount();
        BUSY[slot] = true;
        RUN.add(b);
    }

    static void spawn(ServerLevel l, String id, int n, BlockPos c, List<Mob> out, String tag) {
        int cols = Math.min(n, 8);
        double sp = id.equals("gang_truck") || id.equals("destroyer") || id.equals("cartel_boss") || id.equals("aerial") ? 4.5 : 2.2;
        for (int i = 0; i < n; i++) {
            Mob m = type(id).get().create(l);
            if (m == null) continue;
            double ox = (i % cols - (cols - 1) / 2.0) * sp;
            double oz = (i / cols) * sp * (c.getZ() < 2000 ? -1 : 1);
            m.moveTo(c.getX() + 0.5 + ox, c.getY() + (id.equals("aerial") ? 14 : 0), c.getZ() + 0.5 + oz, c.getZ() < 2000 ? 0f : 180f, 0);
            m.addTag(tag);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(c), MobSpawnType.EVENT, null);
            m.setPersistenceRequired();
            l.addFreshEntityWithPassengers(m);
            out.add(m);
            for (Entity p : m.getPassengers()) if (p instanceof Mob pm) { pm.addTag(tag); out.add(pm); }   // 트럭 승무원도 그 편
        }
    }

    /** 싸우는 도중 소환된 부하(보스 부하·공중 디스트로이어의 정찰기)를 소환자 편에 넣음 */
    static void adopt(ServerLevel l, Battle b) {
        for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(b.at).inflate(60, 40, 60))) {
            if (!m.isAlive() || m instanceof com.tycooncraft.mob.carrier.MiniDrone) continue;
            int sd = side(m);
            List<Mob> to = sd == 1 ? b.A : sd == 2 ? b.B : null;
            if (to == null || to.contains(m)) continue;
            to.add(m);
            if (sd == 1) b.hpA0 += m.getMaxHealth(); else b.hpB0 += m.getMaxHealth();
        }
    }

    static void retarget(List<Mob> mine, List<Mob> foes) {
        for (Mob m : mine) {
            LivingEntity t = m.getTarget();
            if (t != null && t.isAlive() && foes.contains(t)) continue;
            Mob best = null;
            double bd = Double.MAX_VALUE;
            for (Mob f : foes) {
                double d = f.distanceToSqr(m);
                if (d < bd) { bd = d; best = f; }
            }
            if (best != null) m.setTarget(best);
        }
    }

    static void clear(ServerLevel l, BlockPos at) {
        for (Entity e : l.getEntities((Entity) null, new AABB(at).inflate(90, 60, 90), e -> !(e instanceof Player))) e.discard();
    }

    private ArenaSim() {}
}
