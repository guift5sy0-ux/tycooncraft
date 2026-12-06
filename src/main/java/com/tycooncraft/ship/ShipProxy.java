package com.tycooncraft.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.43.32 배 위 블록 상호작용: 배마다 월드 바닥 한참 아래(y -20000 근처)에 '가상 칸'을 하나씩 잡아 두고,
 * 그 좌표의 getBlockState / getBlockEntity / setBlock 을 배의 셀로 돌려 준다 (mixin.LevelProxyMixin).
 * 덕분에 문·레버·화로·작업대 같은 바닐라·모드 블록의 우클릭 코드가 그대로 배의 셀에 대해 동작한다.
 * 소리·사거리 검사는 실제 배 위치로 옮겨 계산.
 */
public final class ShipProxy {
    public static final int BASE_X = 28_000_000, BASE_Z = 28_000_000, BASE_Y = -20_000, SLOT_W = 2048, OFF = 512;
    private static final Map<Integer, WeakReference<ShipEntity>> SLOTS = new HashMap<>();
    private static int next;

    /** 가상 칸 좌표인가 (빠른 검사: 대부분의 호출은 y 비교 한 번에 끝남) */
    public static boolean is(BlockPos p) {
        return p.getY() < -10_000 && p.getY() > -30_000 && p.getX() >= BASE_X - OFF;
    }

    public static boolean is(double x, double y, double z) {
        return y < -10_000 && y > -30_000 && x >= BASE_X - OFF;
    }

    static synchronized int claim(ShipEntity s) {
        for (var it = SLOTS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next().getValue().get();
            if (e == null || e.isRemoved()) it.remove();
        }
        while (SLOTS.containsKey(next)) next = (next + 1) % 4096;
        int slot = next;
        SLOTS.put(slot, new WeakReference<>(s));
        next = (next + 1) % 4096;
        return slot;
    }

    static synchronized void release(int slot, ShipEntity s) {
        var r = SLOTS.get(slot);
        if (r != null && r.get() == s) SLOTS.remove(slot);
    }

    /** 이 가상 좌표를 맡은 배 (서버 쪽만; 클라이언트·없는 칸은 null → 원래 동작) */
    public static ShipEntity ship(Level level, BlockPos p) {
        if (level.isClientSide) return null;
        int slot = Math.floorDiv(p.getX() - BASE_X, SLOT_W);
        var r = SLOTS.get(slot);
        ShipEntity s = r == null ? null : r.get();
        return s == null || s.isRemoved() || s.level() != level ? null : s;
    }

    static ShipEntity ship(Level level, double x) {
        return ship(level, new BlockPos((int) Math.floor(x), BASE_Y, 0));
    }

    public static BlockPos pos(int slot, int lx, int ly, int lz) {
        return new BlockPos(BASE_X + slot * SLOT_W + OFF + lx, BASE_Y + OFF + ly, BASE_Z + OFF + lz);
    }

    public static int lx(BlockPos p) { return Math.floorMod(p.getX() - BASE_X, SLOT_W) - OFF; }
    public static int ly(BlockPos p) { return p.getY() - BASE_Y - OFF; }
    public static int lz(BlockPos p) { return p.getZ() - BASE_Z - OFF; }

    /** 가상 좌표(실수) → 실제 월드 좌표. 배가 없으면 null */
    public static Vec3 toWorld(Level level, double x, double y, double z) {
        ShipEntity s = ship(level, x);
        if (s == null) return null;
        double lx = Math.floorMod((long) Math.floor(x) - BASE_X, SLOT_W) - OFF + (x - Math.floor(x));
        double ly = y - BASE_Y - OFF, lz = z - BASE_Z - OFF;
        return s.rot(lx, lz, s.yawNow()).add(s.position()).add(0, ly, 0);
    }

    // ── 예약 틱 (버튼이 다시 튀어나오기, 레드스톤 램프 꺼지기 등) ──
    record Pending(BlockPos pos, long due) {}
    static final List<Pending> TICKS = new ArrayList<>();
    public static int scheduled;

    public static void schedule(BlockPos pos, long due) {
        synchronized (TICKS) { TICKS.add(new Pending(pos.immutable(), due)); }
        scheduled++;
    }

    /** 이 배 몫의 기한 지난 틱을 꺼냄 */
    static List<BlockPos> due(int slot, long now) {
        List<BlockPos> out = new ArrayList<>();
        synchronized (TICKS) {
            for (var it = TICKS.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (Math.floorDiv(p.pos.getX() - BASE_X, SLOT_W) != slot) continue;
                if (p.due <= now) { out.add(p.pos); it.remove(); }
            }
        }
        return out;
    }

    private ShipProxy() {}
}
