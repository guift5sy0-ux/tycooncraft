package com.tycooncraft.blackmarket;

import com.tycooncraft.mob.GunnerEntity;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.29 언더시티: 맨홀 아래 지하 도시. 블랙마켓 골목은 그 한가운데.
 * v0.43.4 대규모 확장 + 미로: 약 500×500. 천장까지 닿는 건물 벽이 미로를 이루고(위로 넘어갈 수 없음),
 * 맨홀로 내려오면 골목이 아니라 가장자리 근처 낙하 지점 8곳 중 하나로 떨어진다. 암시장까지는 미로를 헤쳐 가야 함.
 * - 미로: 16칸 격자, 길 폭 7, 벽 9 (무작위 깊이 우선 탐색 → 길고 구불구불, 일부만 고리)
 * - 폐허 광장 10곳(무너진 건물), 갱단 은신처 18곳(그중 6곳 변종) — 잠긴 금고 상자
 * - 낙하 지점마다 건초 더미 + 지상으로 나가는 맨홀
 * - 갱단 거주·보충은 예전과 같음. 블랙마켓 골목(+광장)은 중립 지대
 */
public final class Undercity {
    public static final int FLOOR = 63, CEIL = 100;
    /** 미로 격자: 마디 간격 P, 길 폭 C, 마디 번호 -N..N */
    public static final int P = 16, C = 7, N = 12, HALF = N * P + 8;   // v0.43.5: 400×400
    /** 골목·카지노 + 둘레 광장 (건물 없음, 갱단 출입 금지) */
    public static final int PX0 = -22, PX1 = 41, PZ0 = -13, PZ1 = 13;
    public static int kills, spawned, built;
    public static long buildMs;
    public static final List<BlockPos> HIDEOUTS = new ArrayList<>(), CHESTS = new ArrayList<>(), DROPS = new ArrayList<>();
    /** v0.43.5 갱단 기지: {중심 x, z, 방 x0, z0, x1, z1, 변종 여부} — 갱단은 기지 둘레에서만 생기고 멀리 벗어나지 않음 */
    public static final List<int[]> BASES = new ArrayList<>();
    /** 기지 중심에서 이 거리(칸) 밖으로는 쫓아가지 않고 돌아감 */
    public static final int LEASH = 26;
    /** 기지 하나에 사는 최대 인원 (변종 기지는 +1) */
    public static final int BASE_CAP = 4;

    static boolean plaza(int x, int z) {
        return x >= PX0 && x <= PX1 && z >= PZ0 && z <= PZ1;
    }

    public static boolean inHub(double x, double z) {
        return x >= -17 && x <= 37 && z >= -8.5 && z <= 8.5;
    }

    // ── 미로 설계 (같은 씨앗이면 항상 같은 모양: 짓기·다시 불러오기 둘 다 씀) ──
    static final class Plan {
        final int S = 2 * N + 1;
        final boolean[][] east = new boolean[S][S], south = new boolean[S][S], excluded = new boolean[S][S];
        /** 통째로 뚫린 방 {x0,z0,x1,z1, 종류(0 폐허 광장 / 1 은신처 / 2 변종 은신처)} */
        final List<int[]> rooms = new ArrayList<>();
        final List<int[]> dropNodes = new ArrayList<>();

        boolean ex(int i, int j) {
            return i < -N || i > N || j < -N || j > N || excluded[i + N][j + N];
        }
    }

    static int nv(int i) {
        return i * P;
    }

    static boolean band(int v) {
        return Math.floorMod(v + 3, P) < C;
    }

    static int idx(int v) {
        return Math.floorDiv(v + 3, P);
    }

    private static Plan PLAN;

    static Plan plan() {
        if (PLAN != null) return PLAN;
        Plan p = new Plan();
        java.util.Random r = new java.util.Random(43_2029L);
        // 골목 광장과 겹치는 마디는 미로에서 뺌
        for (int i = -N; i <= N; i++)
            for (int j = -N; j <= N; j++) {
                int x0 = nv(i) - 3, x1 = nv(i) + 3, z0 = nv(j) - 3, z1 = nv(j) + 3;
                if (x1 >= PX0 - 1 && x0 <= PX1 + 1 && z1 >= PZ0 - 1 && z0 <= PZ1 + 1) p.excluded[i + N][j + N] = true;
            }
        // 깊이 우선 미로 (반복형)
        boolean[][] seen = new boolean[p.S][p.S];
        java.util.ArrayDeque<int[]> st = new java.util.ArrayDeque<>();
        st.push(new int[]{-3, 0});
        seen[-3 + N][N] = true;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!st.isEmpty()) {
            int[] c = st.peek();
            List<int[]> opts = new ArrayList<>();
            for (int[] d : dirs) {
                int ni = c[0] + d[0], nj = c[1] + d[1];
                if (!p.ex(ni, nj) && !seen[ni + N][nj + N]) opts.add(new int[]{ni, nj});
            }
            if (opts.isEmpty()) {
                st.pop();
                continue;
            }
            int[] n = opts.get(r.nextInt(opts.size()));
            link(p, c[0], c[1], n[0], n[1]);
            seen[n[0] + N][n[1] + N] = true;
            st.push(n);
        }
        // 고리 조금 (막다른 길만 있으면 너무 가혹)
        for (int i = -N; i < N; i++)
            for (int j = -N; j <= N; j++) {
                if (!p.ex(i, j) && !p.ex(i + 1, j) && r.nextInt(100) < 5) link(p, i, j, i + 1, j);
                if (j < N && !p.ex(i, j) && !p.ex(i, j + 1) && r.nextInt(100) < 5) link(p, i, j, i, j + 1);
            }
        // 골목 서쪽 문 앞 짧은 길 (테스트 위치·입구 분위기)
        for (int i = -5; i <= -3; i++) link(p, i, 0, i + 1, 0);
        // 방: 은신처 18곳(2×2 마디, 변종 6) · 폐허 광장 10곳(3×3 마디)
        List<int[]> used = new ArrayList<>();
        int made = 0, guard = 0;
        while (made < 22 && guard++ < 5000) {
            boolean ruin = made >= 14;
            int sz = ruin ? 3 : 2;
            int i = -N + r.nextInt(2 * N + 2 - sz), j = -N + r.nextInt(2 * N + 2 - sz);
            if (Math.abs(i) + Math.abs(j) < 5) continue;
            boolean ok = true;
            for (int a = i; a < i + sz && ok; a++) for (int b = j; b < j + sz && ok; b++) if (p.ex(a, b)) ok = false;
            for (int[] u : used) if (ok && i <= u[2] + 1 && i + sz - 1 >= u[0] - 1 && j <= u[3] + 1 && j + sz - 1 >= u[1] - 1) ok = false;
            if (!ok) continue;
            used.add(new int[]{i, j, i + sz - 1, j + sz - 1});
            p.rooms.add(new int[]{nv(i) - 3, nv(j) - 3, nv(i + sz - 1) + 3, nv(j + sz - 1) + 3, ruin ? 0 : made < 5 ? 2 : 1});
            made++;
        }
        // 낙하 지점 8곳: 가장자리 둘레, 방과 겹치지 않는 마디
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + 0.3;
            int bi = 0, bj = 0;
            double best = 1e9;
            for (int i = -N; i <= N; i++)
                for (int j = -N; j <= N; j++) {
                    if (p.ex(i, j) || inRoomNode(p, i, j)) continue;
                    double ti = Math.cos(a) * (N - 1), tj = Math.sin(a) * (N - 1);
                    double d = (i - ti) * (i - ti) + (j - tj) * (j - tj);
                    if (d < best) {
                        best = d;
                        bi = i;
                        bj = j;
                    }
                }
            p.dropNodes.add(new int[]{bi, bj});
        }
        PLAN = p;
        return p;
    }

    static boolean inRoomNode(Plan p, int i, int j) {
        int x = nv(i), z = nv(j);
        for (int[] rm : p.rooms) if (x >= rm[0] - P && x <= rm[2] + P && z >= rm[1] - P && z <= rm[3] + P) return true;
        return false;
    }

    static void link(Plan p, int i, int j, int ni, int nj) {
        if (ni < i || nj < j) {
            link(p, ni, nj, i, j);
            return;
        }
        if (ni > i) p.east[i + N][j + N] = true;
        else p.south[i + N][j + N] = true;
    }

    /** 이 칸이 걸어다닐 수 있는 빈 곳인지 (아니면 천장까지 닿는 벽) */
    static boolean open(Plan p, int x, int z) {
        if (x <= -HALF || x >= HALF - 1 || z <= -HALF || z >= HALF - 1) return false;
        if (plaza(x, z)) return true;
        // 광장 서쪽·동쪽 출입구
        if (z >= -3 && z <= 3 && ((x >= PX0 - 7 && x < PX0) || (x > PX1 && x <= PX1 + 4))) return true;
        for (int[] rm : p.rooms) if (x >= rm[0] && x <= rm[2] && z >= rm[1] && z <= rm[3]) return true;
        boolean bx = band(x), bz = band(z);
        int i = idx(x), j = idx(z);
        if (bx && bz) return !p.ex(i, j);
        if (bx) {   // 남북 사이 벽 띠: (i, j) ↔ (i, j+1)
            return !p.ex(i, j) && !p.ex(i, j + 1) && p.south[i + N][j + N];
        }
        if (bz) return !p.ex(i, j) && !p.ex(i + 1, j) && p.east[i + N][j + N];
        return false;
    }

    static final Block[] FACADE = {Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.TUFF_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_TUFF};

    static Block cracked(Block w) {
        return w == Blocks.STONE_BRICKS ? Blocks.CRACKED_STONE_BRICKS : w == Blocks.DEEPSLATE_BRICKS ? Blocks.CRACKED_DEEPSLATE_BRICKS
                : w == Blocks.POLISHED_BLACKSTONE_BRICKS ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : w == Blocks.DEEPSLATE_TILES ? Blocks.CRACKED_DEEPSLATE_TILES : w;
    }

    static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return h ^ (h >>> 15);
    }

    private static void set(ServerLevel l, int x, int y, int z, BlockState s) {
        l.setBlock(new BlockPos(x, y, z), s, 2 | 16);
    }

    private static void set(ServerLevel l, int x, int y, int z, Block b) {
        set(l, x, y, z, b.defaultBlockState());
    }

    private static void fill(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(l, x, y, z, s);
    }

    private static void fill(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        fill(l, x0, y0, z0, x1, y1, z1, b.defaultBlockState());
    }

    /** 허브(골목)는 그대로 두고 그 둘레에 미로 도시를 지음 */
    public static void build(ServerLevel l) {
        long t0 = System.currentTimeMillis();
        Plan p = plan();
        RandomSource r = RandomSource.create(2029);
        HIDEOUTS.clear();
        CHESTS.clear();
        DROPS.clear();
        bases(p);
        for (int cx = -HALF >> 4; cx <= HALF >> 4; cx++) for (int cz = -HALF >> 4; cz <= HALF >> 4; cz++) l.getChunk(cx, cz);
        Block[] ground = {Blocks.BLACKSTONE, Blocks.DEEPSLATE, Blocks.TUFF, Blocks.COBBLED_DEEPSLATE};
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -HALF; x < HALF; x++)
            for (int z = -HALF; z < HALF; z++) {
                boolean hubFloor = x >= -17 && x <= 36 && z >= -8 && z <= 8;
                set(l, x, CEIL, z, (x * 7 + z * 13) % 11 == 0 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE);
                set(l, x, CEIL + 1, z, Blocks.DEEPSLATE);
                set(l, x, CEIL + 2, z, Blocks.BARRIER);
                if (hubFloor) continue;   // 골목·카지노는 허브가 깜
                set(l, x, FLOOR - 1, z, Blocks.DEEPSLATE);
                boolean op = open(p, x, z);
                if (op) {
                    Block b = r.nextInt(9) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : r.nextInt(5) == 0 ? ground[r.nextInt(ground.length)] : Blocks.POLISHED_BLACKSTONE_BRICKS;
                    if (r.nextInt(60) == 0) b = Blocks.LIGHT_BLUE_STAINED_GLASS;   // 물웅덩이
                    set(l, x, FLOOR, z, b);
                    if (!plaza(x, z))   // 예전 언더시티의 건물이 남아 있으면 치움
                        for (int y = FLOOR + 1; y < CEIL; y++)
                            if (!l.getBlockState(new BlockPos(x, y, z)).isAir()) l.setBlock(new BlockPos(x, y, z), air, 2 | 16);
                    continue;
                }
                set(l, x, FLOOR, z, Blocks.DEEPSLATE);
                boolean face = open(p, x + 1, z) || open(p, x - 1, z) || open(p, x, z + 1) || open(p, x, z - 1);
                if (face) facade(l, x, z, open(p, x + 1, z) && open(p, x, z + 1) || open(p, x - 1, z) && open(p, x, z - 1)
                        || open(p, x + 1, z) && open(p, x, z - 1) || open(p, x - 1, z) && open(p, x, z + 1));
            }
        // 길 조명: 마디 가운데 (일부는 고장나 어두움) + 길 중간
        for (int i = -N; i <= N; i++)
            for (int j = -N; j <= N; j++) {
                if (p.ex(i, j)) continue;
                int x = nv(i), z = nv(j);
                if (Math.floorMod(hash(i, j), 100) < 82) {
                    set(l, x, FLOOR + 5, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12));
                    if (Math.floorMod(hash(j, i), 3) == 0) lamp(l, x + 3, z + 3);
                }
                if (p.east[i + N][j + N]) set(l, x + P / 2, FLOOR + 5, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9));
                if (p.south[i + N][j + N]) set(l, x, FLOOR + 5, z + P / 2, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 9));
                // 잔해·드럼통
                if (Math.floorMod(hash(i * 3, j * 5), 4) == 0) set(l, x - 2, FLOOR + 1, z + 2, Math.floorMod(hash(i, j * 7), 2) == 0 ? Blocks.BARREL : Blocks.COBBLED_DEEPSLATE_SLAB);
            }
        // 천장 종유석 (길 위에만)
        for (int k = 0; k < 900; k++) {
            int x = -HALF + 2 + r.nextInt(HALF * 2 - 4), z = -HALF + 2 + r.nextInt(HALF * 2 - 4), len = 2 + r.nextInt(7);
            if (!open(p, x, z) || plaza(x, z)) continue;
            fill(l, x, CEIL - len, z, x, CEIL - 1, z, r.nextBoolean() ? Blocks.POINTED_DRIPSTONE : Blocks.DEEPSLATE);
            if (r.nextInt(5) == 0) set(l, x, CEIL - len - 1, z, Blocks.SHROOMLIGHT);
        }
        // 방: 은신처 · 폐허 광장
        for (int[] rm : p.rooms) {
            int[] c = {rm[0] + 1, rm[1] + 1, rm[2] - 1, rm[3] - 1};
            if (rm[4] == 0) {
                block(l, r, c);
                for (int x = rm[0] + 2; x < rm[2]; x += 9) for (int z = rm[1] + 2; z < rm[3]; z += 9) set(l, x, FLOOR + 6, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 11));
            } else hideout(l, r, c, rm[4] == 2 ? 1 : 0);
        }
        // 낙하 지점: 천장의 뚫린 구멍 + 건초 더미 + 지상으로 나가는 맨홀
        for (int[] d : p.dropNodes) {
            int x = nv(d[0]), z = nv(d[1]);
            fill(l, x - 1, CEIL, z - 1, x + 1, CEIL + 1, z + 1, Blocks.AIR);
            fill(l, x - 1, FLOOR + 1, z - 1, x + 1, FLOOR + 1, z + 1, Blocks.HAY_BLOCK);
            set(l, x + 3, FLOOR, z - 3, ModBlocks.MANHOLE.get());
            set(l, x + 3, FLOOR + 3, z - 3, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14));
            set(l, x, CEIL - 2, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15));
            DROPS.add(new BlockPos(x, FLOOR + 1, z));
        }
        // ── 허브 서쪽 벽에 언더시티로 나가는 문 ──
        fill(l, -17, 64, -1, -17, 66, 1, Blocks.AIR);
        fill(l, -17, 67, -2, -17, 67, 2, Blocks.CHISELED_POLISHED_BLACKSTONE);
        set(l, -17, 64, -2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        set(l, -17, 64, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        set(l, -18, 67, 0, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true));
        set(l, -19, 66, 0, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 14));
        // 광장 조명
        for (int x = PX0 + 1; x < PX1; x += 7) {
            set(l, x, 68, PZ0 + 1, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12));
            set(l, x, 68, PZ1 - 1, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12));
        }
        for (int z = PZ0 + 1; z < PZ1; z += 6) set(l, PX0 + 1, 68, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12));
        built++;
        buildMs = System.currentTimeMillis() - t0;
    }

    /** 미로 벽의 길 쪽 면: 천장까지 닿는 건물 정면 (창문·불 켜진 창·벽등·금 간 벽돌) */
    static void facade(ServerLevel l, int x, int z, boolean corner) {
        int h = hash(Math.floorDiv(x + 3, P) * 2 + (band(x) ? 1 : 0), Math.floorDiv(z + 3, P) * 2 + (band(z) ? 1 : 0));
        Block wall = FACADE[Math.floorMod(h, FACADE.length)], crack = cracked(wall);
        int cut = 16 + Math.floorMod(h >> 5, 8);   // 이 높이 위로는 어두운 암반 (천장까지 막힘)
        for (int y = FLOOR + 1; y < CEIL; y++) {
            int dy = y - FLOOR;
            int hh = hash(x * 31 + y, z * 17 - y);
            Block b;
            if (dy > cut) b = Math.floorMod(hh, 7) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
            else if (corner) b = Blocks.POLISHED_DEEPSLATE;
            else if (dy <= 2) b = Math.floorMod(hh, 13) == 0 ? Blocks.MOSSY_STONE_BRICKS : dy == 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : wall;
            else if (dy % 4 == 2 && Math.floorMod(x + z, 3) == 0) {
                int k = Math.floorMod(hh, 9);
                b = k == 0 ? Blocks.ORANGE_STAINED_GLASS : k == 1 ? Blocks.YELLOW_STAINED_GLASS : k < 5 ? Blocks.IRON_BARS : Blocks.TINTED_GLASS;
            } else if (dy == 4 && Math.floorMod(hh, 17) == 0) b = Blocks.SEA_LANTERN;
            else if (dy % 4 == 0) b = Blocks.POLISHED_DEEPSLATE;   // 층 띠
            else b = Math.floorMod(hh, 8) == 0 ? crack : wall;
            set(l, x, y, z, b);
        }
    }

    static boolean overlapsPlaza(int x0, int z0, int x1, int z1) {
        return x1 >= PX0 - 2 && x0 <= PX1 + 2 && z1 >= PZ0 - 2 && z0 <= PZ1 + 2;
    }

    static void lamp(ServerLevel l, int x, int z) {
        fill(l, x, FLOOR + 1, z, x, FLOOR + 4, z, Blocks.IRON_BARS);
        set(l, x, FLOOR + 5, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
        set(l, x, FLOOR + 6, z, Blocks.POLISHED_BLACKSTONE_SLAB);
        set(l, x, FLOOR + 4, z, Blocks.LANTERN);
        set(l, x, FLOOR + 7, z, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13));
    }

    /** 보통 칸: 무너진 건물 1~2채 + 잔해 */
    static void block(ServerLevel l, RandomSource r, int[] c) {
        int w = c[2] - c[0], d = c[3] - c[1];
        if (w < 10 || d < 10) return;
        int n = 1 + r.nextInt(2);
        for (int i = 0; i < n; i++) {
            int bw = 8 + r.nextInt(Math.max(1, Math.min(8, w - 8))), bd = 8 + r.nextInt(Math.max(1, Math.min(8, d - 8)));
            int x0 = c[0] + (i == 0 ? 0 : w - bw), z0 = c[1] + (i == 0 ? 0 : d - bd);
            building(l, r, x0, z0, x0 + bw, z0 + bd, 8 + r.nextInt(5) * 4, false);
        }
        // 잔해·드럼통
        for (int k = 0; k < 4; k++) {
            int x = c[0] + r.nextInt(w + 1), z = c[1] + r.nextInt(d + 1);
            if (l.getBlockState(new BlockPos(x, FLOOR + 1, z)).isAir())
                set(l, x, FLOOR + 1, z, r.nextBoolean() ? Blocks.BARREL : Blocks.COBBLED_DEEPSLATE_SLAB);
        }
    }

    static final Block[] WALLS = {Blocks.DEEPSLATE_BRICKS, Blocks.STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.TUFF_BRICKS};

    /** 속 빈 다층 건물: 층마다 바닥, 창문(일부 불 켜짐), 거리 쪽 출입구, 무너진 모서리 */
    static void building(ServerLevel l, RandomSource r, int x0, int z0, int x1, int z1, int h, boolean gang) {
        Block wall = gang ? Blocks.POLISHED_BLACKSTONE_BRICKS : WALLS[r.nextInt(WALLS.length)];
        Block cracked = wall == Blocks.STONE_BRICKS ? Blocks.CRACKED_STONE_BRICKS : wall == Blocks.DEEPSLATE_BRICKS ? Blocks.CRACKED_DEEPSLATE_BRICKS
                : wall == Blocks.POLISHED_BLACKSTONE_BRICKS ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : wall;
        int top = Math.min(CEIL - 4, FLOOR + h);
        boolean ruined = !gang && r.nextInt(3) == 0;
        for (int y = FLOOR + 1; y <= top; y++) {
            int fl = (y - FLOOR - 1) % 4;
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    boolean side = x == x0 || x == x1 || z == z0 || z == z1;
                    // 무너진 모서리: 위층일수록 사라짐
                    if (ruined && x > (x0 + x1) / 2 && z > (z0 + z1) / 2 && y > FLOOR + h / 2 + (x - x0 + z - z0) % 4) continue;
                    if (side) {
                        boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                        boolean window = !corner && fl == 2 && ((x + z) % 3 == 0);
                        if (window) {
                            int k = r.nextInt(5);
                            set(l, x, y, z, k == 0 ? Blocks.ORANGE_STAINED_GLASS : k == 1 ? (gang ? Blocks.RED_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS) : k == 2 ? Blocks.IRON_BARS : Blocks.TINTED_GLASS);
                        } else set(l, x, y, z, corner ? Blocks.POLISHED_DEEPSLATE : r.nextInt(8) == 0 ? cracked : wall);
                    } else if (fl == 0 && y > FLOOR + 1) set(l, x, y, z, Blocks.SPRUCE_PLANKS);
                }
        }
        // 지붕 + 난간
        if (!ruined) {
            fill(l, x0, top + 1, z0, x1, top + 1, z1, Blocks.POLISHED_DEEPSLATE_SLAB);
            for (int x = x0; x <= x1; x += 2) {
                set(l, x, top + 2, z0, Blocks.DEEPSLATE_BRICK_WALL);
                set(l, x, top + 2, z1, Blocks.DEEPSLATE_BRICK_WALL);
            }
        }
        // 출입구 (네 면 중 가운데)
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        fill(l, mx, FLOOR + 1, z0, mx + 1, FLOOR + 2, z0, Blocks.AIR);
        fill(l, mx, FLOOR + 1, z1, mx + 1, FLOOR + 2, z1, Blocks.AIR);
        fill(l, x0, FLOOR + 1, mz, x0, FLOOR + 2, mz + 1, Blocks.AIR);
        // 층마다 계단 구멍 + 사다리 · 실내 조명
        for (int y = FLOOR + 5; y <= top; y += 4) {
            set(l, x0 + 1, y, z0 + 1, Blocks.AIR);
            for (int yy = y - 3; yy <= y; yy++) set(l, x0 + 1, yy, z0 + 1, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
            set(l, mx, y + 2, mz, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10));
        }
        set(l, mx, FLOOR + 3, mz, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10));
    }

    /** 갱단 은신처: 검은 벽 + 붉은 띠 + 그래피티, 안에 잠긴 금고 상자(보통 2개, 변종 은신처 4개) */
    static void hideout(ServerLevel l, RandomSource r, int[] c, int tier) {
        int x0 = c[0] + 2, z0 = c[1] + 2, x1 = c[2] - 2, z1 = c[3] - 2;
        building(l, r, x0, z0, x1, z1, tier == 1 ? 16 : 12, true);
        // 붉은 띠 + 그래피티
        for (int x = x0; x <= x1; x++) {
            set(l, x, FLOOR + 4, z0, Blocks.RED_CONCRETE);
            set(l, x, FLOOR + 4, z1, Blocks.RED_CONCRETE);
        }
        for (int z = z0; z <= z1; z++) {
            set(l, x0, FLOOR + 4, z, Blocks.RED_CONCRETE);
            set(l, x1, FLOOR + 4, z, Blocks.RED_CONCRETE);
        }
        Block[] paint = {Blocks.MAGENTA_CONCRETE, Blocks.LIME_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.WHITE_CONCRETE};
        for (int k = 0; k < 14; k++) set(l, x0 + 1 + r.nextInt(Math.max(1, x1 - x0 - 1)), FLOOR + 1 + r.nextInt(3), z0, paint[r.nextInt(paint.length)]);
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        // 입구 바리케이드 + 붉은 등
        set(l, mx - 1, FLOOR + 1, z0 - 1, Blocks.BARREL);
        set(l, mx + 2, FLOOR + 1, z0 - 1, Blocks.BARREL);
        set(l, mx, FLOOR + 3, z0 - 1, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, true));
        // 실내: 붉은 카펫, 테이블, 금고 상자
        fill(l, x0 + 2, FLOOR + 1, z0 + 2, x1 - 2, FLOOR + 1, z1 - 2, Blocks.RED_CARPET);
        set(l, mx, FLOOR + 1, mz, Blocks.CRAFTING_TABLE);
        set(l, mx + 1, FLOOR + 1, mz, Blocks.SMOKER);
        int n = tier == 1 ? 4 : 2;
        int[][] spots = {{x0 + 1, z1 - 1, 0}, {x1 - 1, z1 - 1, 0}, {x1 - 1, z0 + 2, 1}, {x0 + 2, z1 - 1, 0}};
        for (int i = 0; i < n; i++) {
            BlockPos p = new BlockPos(spots[i][0], FLOOR + 1, spots[i][1]);
            if (i == 3) p = new BlockPos(mx, FLOOR + 5, mz);   // 2층
            l.setBlock(p, ModBlocks.LOCKED_CHEST.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 2);
            if (l.getBlockEntity(p) instanceof LockedChestBlockEntity be) be.restock(r, tier);
            CHESTS.add(p);
        }
        HIDEOUTS.add(new BlockPos(mx, FLOOR + 1, z0 - 2).immutable());
        if (tier == 1) HIDEOUTS.add(new BlockPos(mx + 2, FLOOR + 1, z0 - 2).immutable());   // 변종 은신처는 표시를 두 번 (더 자주 뽑힘)
    }

    // ── 갱단 거주 ──
    static final EntityType<?>[] NORMAL = new EntityType<?>[3], VARIANT = new EntityType<?>[3];

    @SuppressWarnings("unchecked")
    static EntityType<GunnerEntity> pick(RandomSource r, boolean nearVariantHideout) {
        float v = nearVariantHideout ? 0.40f : 0.15f;
        if (r.nextFloat() < v) {
            int k = r.nextInt(10);
            return k < 4 ? ModEntities.ENFORCER.get() : k < 7 ? ModEntities.BRUTE.get() : ModEntities.MARKSMAN.get();
        }
        int k = r.nextInt(10);
        return k < 5 ? ModEntities.GANGSTER.get() : k < 8 ? ModEntities.OUTLAW.get() : ModEntities.MERCENARY.get();
    }

    public static boolean resident(GunnerEntity g) {
        return g.getPersistentData().getBoolean("tycooncraft_undercity");
    }

    /** 플레이어 한 명 주변(72칸) 최대 거주 갱단 수 */
    public static final int LOCAL_CAP = 7;   // v0.43.25: 10 → 7
    /** 골목 서쪽 문 앞: 이 반경 안에는 갱단이 새로 생기지 않음 */
    public static final BlockPos GATE = new BlockPos(-18, 64, 0);
    public static final int GATE_SAFE = 40;

    /**
     * 5초마다 (v0.43.5): 갱단은 기지(은신처) 둘레에서만 생김.
     * 플레이어가 96칸 안에 있는 기지만 채우고, 기지당 최대 4명(변종 기지 5명), 한 번에 1명씩 약 25% 확률 (평균 20초에 1명).
     * 생기는 자리는 기지 방 안의 빈 곳, 플레이어에게서 20칸 이상 떨어진 곳.
     */
    public static void tick(ServerLevel l) {
        if (l.players().isEmpty() || built == 0 && BASES.isEmpty()) return;
        RandomSource r = l.random;
        for (ServerPlayer p : l.players())
            for (GunnerEntity g : l.getEntitiesOfClass(GunnerEntity.class, p.getBoundingBox().inflate(72, 40, 72), Undercity::resident))
                if (inHub(g.getX(), g.getZ()) || plaza(g.getBlockX(), g.getBlockZ())) {
                    g.setTarget(null);
                    BlockPos h = home(g);
                    if (h != null) g.teleportTo(h.getX() + 0.5, FLOOR + 1, h.getZ() + 0.5);
                    else g.teleportTo(-48.5, FLOOR + 1, g.getZ() < 0 ? -1.5 : 2.5);   // 기지 없는 갱단은 광장 밖 서쪽 길로
                } else if (home(g) == null && g.getTarget() == null && p.distanceToSqr(g) > 48 * 48) g.discard();   // 예전 버전의 떠돌이 갱단 정리
        // 길거리 순찰대 (v0.43.6): 플레이어 주변 길가에도 2~3명씩 무리 지어 돌아다님. 멀어지면 정리
        for (GunnerEntity g : l.getEntitiesOfClass(GunnerEntity.class, new net.minecraft.world.phys.AABB(-HALF, FLOOR - 4, -HALF, HALF, CEIL, HALF), Undercity::patrol))
            if (g.getTarget() == null && l.players().stream().noneMatch(p -> p.distanceToSqr(g) < 100 * 100)) g.discard();
        for (ServerPlayer p : l.players()) {
            if (inHub(p.getX(), p.getZ()) || plaza(p.getBlockX(), p.getBlockZ())) continue;
            int near = l.getEntitiesOfClass(GunnerEntity.class, p.getBoundingBox().inflate(72, 40, 72), Undercity::patrol).size();
            if (near >= PATROL_CAP || r.nextFloat() > PATROL_CHANCE) continue;
            BlockPos at = spot(l, r, p);
            if (at == null) continue;
            int n = 2 + (r.nextFloat() < 0.35f ? 1 : 0);
            boolean nearVar = false;
            for (int[] b : BASES) if (b[6] == 1 && new BlockPos(b[0], FLOOR + 1, b[1]).distSqr(at) < 60 * 60) nearVar = true;
            for (int k = 0; k < n; k++) {
                BlockPos q = at.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1);
                if (!l.getBlockState(q).isAir() || !l.getBlockState(q.above()).isAir() || l.getBlockState(q.below()).isAir()) q = at;
                GunnerEntity g = spawnAt(l, pick(r, nearVar), q);
                if (g != null) {
                    g.getPersistentData().putLong("tycooncraft_anchor", at.asLong());
                    g.restrictTo(at, PATROL_LEASH - 8);
                    patrols++;
                }
            }
        }
        for (int bi = 0; bi < BASES.size(); bi++) {
            int[] b = BASES.get(bi);
            BlockPos c = new BlockPos(b[0], FLOOR + 1, b[1]);
            if (l.players().stream().noneMatch(pl -> pl.blockPosition().distSqr(c) < 96 * 96)) continue;
            if (!l.isPositionEntityTicking(c)) {
                baseNotTicking++;
                continue;
            }
            final int baseId = bi;
            int living = l.getEntitiesOfClass(GunnerEntity.class, new net.minecraft.world.phys.AABB(c).inflate(LEASH + 24, 30, LEASH + 24),
                    g -> resident(g) && g.getPersistentData().getInt("tycooncraft_base") == baseId + 1).size();
            if (living >= BASE_CAP + b[6] || r.nextFloat() > SPAWN_CHANCE) continue;
            BlockPos at = baseSpot(l, r, b);
            if (at == null) {
                baseNoSpot++;
                continue;
            }
            GunnerEntity g = spawnAt(l, pick(r, b[6] == 1), at);
            if (g != null) {
                g.getPersistentData().putInt("tycooncraft_base", baseId + 1);
                g.restrictTo(c, LEASH - 6);
            }
        }
    }

    /** 5초마다 보충 확률 (v0.43.6: 25% → 31.25%, 빈도 1.25배) */
    public static final float SPAWN_CHANCE = 0.3125f;
    /** 플레이어 한 명 주변(72칸) 길거리 순찰 갱단 최대 수, 순찰 범위 */
    public static final int PATROL_CAP = 7, PATROL_LEASH = 44;   // v0.43.25: 11 → 7 (무리 너프)
    /** v0.43.15: 미로(기지 밖) 길거리 갱단 생성률 1.8배 — 보충 확률 0.3125 → 0.5625, 최대 인원 6 → 11 */
    public static final float PATROL_CHANCE = SPAWN_CHANCE * 1.8f;
    public static int patrols, baseNotTicking, baseNoSpot;

    public static boolean patrol(GunnerEntity g) {
        return resident(g) && g.getPersistentData().contains("tycooncraft_anchor");
    }

    /** 이 갱단원의 기지 중심 / 순찰 기준점 (없으면 null) */
    public static BlockPos home(GunnerEntity g) {
        if (g.getPersistentData().contains("tycooncraft_anchor")) return BlockPos.of(g.getPersistentData().getLong("tycooncraft_anchor"));
        int id = g.getPersistentData().getInt("tycooncraft_base") - 1;
        if (id < 0 || id >= BASES.size()) return null;
        int[] b = BASES.get(id);
        return new BlockPos(b[0], FLOOR + 1, b[1]);
    }

    /**
     * 갱단원 매 초: 기지에서 LEASH 칸 넘게 벗어나면 쫓던 상대를 놓고 돌아감.
     * 너무 멀리(LEASH+16) 끌려갔거나 길을 못 찾으면, 보는 사람이 없을 때 기지로 되돌려 놓음.
     */
    public static void leash(GunnerEntity g) {
        BlockPos h = home(g);
        if (h == null) return;
        final int LEASH = patrol(g) ? PATROL_LEASH : Undercity.LEASH;   // 순찰대는 더 넓게
        if (!g.hasRestriction()) g.restrictTo(h, LEASH - 6);
        double dx = g.getX() - h.getX() - 0.5, dz = g.getZ() - h.getZ() - 0.5, d = Math.sqrt(dx * dx + dz * dz);
        var t = g.getTarget();
        if (t != null) {
            double tx = t.getX() - h.getX(), tz = t.getZ() - h.getZ();
            if (Math.sqrt(tx * tx + tz * tz) > LEASH + 14) g.setTarget(null);   // 기지에서 너무 먼 상대는 쫓지 않음
        }
        if (d > LEASH) {
            if (g.getTarget() != null && d < LEASH + 6) return;   // 싸우는 중 조금 넘친 건 봐줌
            g.setTarget(null);
            g.getNavigation().moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, 1.1);
            leashed++;
            if (d > LEASH + 16 && g.level().players().stream().noneMatch(p -> p.distanceToSqr(g) < 24 * 24)) {
                g.teleportTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5);
                leashTeleports++;
            }
        }
    }

    public static int leashed, leashTeleports;

    /** 기지 방 안의 빈 곳 (건물 밖 마당), 플레이어에게서 20칸 이상 */
    static BlockPos baseSpot(ServerLevel l, RandomSource r, int[] b) {
        for (int tries = 0; tries < 20; tries++) {
            int x = b[2] + 1 + r.nextInt(Math.max(1, b[4] - b[2] - 1)), z = b[3] + 1 + r.nextInt(Math.max(1, b[5] - b[3] - 1));
            BlockPos p = new BlockPos(x, FLOOR + 1, z);
            if (!l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir() || l.getBlockState(p.below()).isAir()) continue;
            if (l.players().stream().anyMatch(o -> o.blockPosition().distSqr(p) < 20 * 20)) continue;
            return p;
        }
        return null;
    }

    public static GunnerEntity spawnAt(ServerLevel l, EntityType<GunnerEntity> type, BlockPos at) {
        GunnerEntity g = type.create(l);
        if (g == null) return null;
        g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
        g.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        g.getPersistentData().putBoolean("tycooncraft_undercity", true);
        g.setPersistenceRequired();
        if (l.addFreshEntity(g)) spawned++;
        return g;
    }

    /** 플레이어에게서 24~64칸: 근처 은신처 앞 또는 거리 위 · 광장 밖 · 엔티티가 돌아가는 청크 · 다른 플레이어와도 24칸 이상 */
    static BlockPos spot(ServerLevel l, RandomSource r, ServerPlayer pl) {
        List<BlockPos> hs = new ArrayList<>();
        for (BlockPos h : HIDEOUTS) if (h.distSqr(pl.blockPosition()) < 64 * 64 && h.distSqr(pl.blockPosition()) > 24 * 24) hs.add(h);
        for (int tries = 0; tries < 24; tries++) {
            BlockPos p;
            if (false) {   // v0.43.6: 기지 근처는 기지 갱단이 맡음 — 순찰대는 길에서만
                BlockPos h = hs.get(r.nextInt(hs.size()));
                p = h.offset(r.nextInt(7) - 3, 0, r.nextInt(5) - 4);
            } else {
                double a = r.nextDouble() * Math.PI * 2, d = 24 + r.nextDouble() * 40;
                int x = (int) Math.floor(pl.getX() + Math.cos(a) * d), z = (int) Math.floor(pl.getZ() + Math.sin(a) * d);
                if (Math.abs(x) >= HALF - 2 || Math.abs(z) >= HALF - 2) continue;
                p = new BlockPos(x, FLOOR + 1, z);
            }
            if (plaza(p.getX(), p.getZ()) || p.distSqr(GATE) < GATE_SAFE * GATE_SAFE || !l.isPositionEntityTicking(p)) continue;
            final BlockPos fp0 = p;
            if (DROPS.stream().anyMatch(d -> d.distSqr(fp0) < 18 * 18)) continue;   // 막 떨어진 사람 바로 앞엔 안 생김
            if (!l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir() || l.getBlockState(p.below()).isAir()) continue;
            final BlockPos fp = p;
            if (l.players().stream().anyMatch(o -> o.blockPosition().distSqr(fp) < 24 * 24)) continue;
            return p;
        }
        return null;
    }

    /** 다시 들어왔을 때 은신처·낙하 지점 목록을 되살림 (같은 설계에서 위치만 다시 계산) */
    public static void recall(ServerLevel l) {
        if (!HIDEOUTS.isEmpty() && !DROPS.isEmpty() && !BASES.isEmpty()) return;
        Plan p = plan();
        HIDEOUTS.clear();
        DROPS.clear();
        bases(p);
        for (int[] rm : p.rooms) {
            if (rm[4] == 0) continue;
            int x0 = rm[0] + 3, z0 = rm[1] + 3, x1 = rm[2] - 3;
            int mx = (x0 + x1) / 2;
            HIDEOUTS.add(new BlockPos(mx, FLOOR + 1, z0 - 2));
            if (rm[4] == 2) HIDEOUTS.add(new BlockPos(mx + 2, FLOOR + 1, z0 - 2));
        }
        for (int[] d : p.dropNodes) DROPS.add(new BlockPos(nv(d[0]), FLOOR + 1, nv(d[1])));
        built = Math.max(built, 1);
    }

    static void bases(Plan p) {
        BASES.clear();
        for (int[] rm : p.rooms)
            if (rm[4] != 0) BASES.add(new int[]{(rm[0] + rm[2]) / 2, (rm[1] + rm[3]) / 2, rm[0], rm[1], rm[2], rm[3], rm[4] == 2 ? 1 : 0});
    }

    /** 맨홀로 내려올 때 떨어질 곳 (가장자리 낙하 지점 중 하나) */
    public static BlockPos dropPoint(RandomSource r) {
        if (DROPS.isEmpty()) for (int[] d : plan().dropNodes) DROPS.add(new BlockPos(nv(d[0]), FLOOR + 1, nv(d[1])));
        return DROPS.get(r.nextInt(DROPS.size()));
    }

    private Undercity() {}
}
