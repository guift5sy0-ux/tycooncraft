package com.tycooncraft.world;

import com.tycooncraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * v0.43.40 이미 지어진 마을 공방의 운송기 부품·기계 전시(조종간·부스터·엔진·부유체·세터·리프트·포탑·CCTV)를
 * 제작대·화로·용광로로 바꿈. 마을마다 한 번만 (본거지 저장 데이터에 표시).
 */
public final class VillageRefit {
    public static int refitted;

    private VillageRefit() {}

    static boolean exhibit(BlockState st) {
        Block b = st.getBlock();
        return b == ModBlocks.SHIP_MOTOR.get() || b == ModBlocks.SHIP_FLOAT.get() || b == ModBlocks.SHIP_BOOSTER.get() || b == ModBlocks.SHIP_HELM.get()
                || b == ModBlocks.SETTER.get() || b == ModBlocks.LIFT_UP.get() || b == ModBlocks.TURRET.get() || b == ModBlocks.CCTV_SCREEN.get();
    }

    /** 플레이어가 있는 마을을 찾아 아직 안 바꿨으면 바꿈 */
    static void check(ServerLevel l, ServerPlayer p) {
        StructureStart st = l.structureManager().getStructureWithPieceAt(p.blockPosition(), WorldGen.structureTag("village"));
        if (st != null && st.isValid() && !st.getPieces().isEmpty() && st.getPieces().get(0) instanceof com.tycooncraft.world.gen.TycoonPiece tp) {
            BlockPos o = tp.origin();
            refit(l, o.getX(), o.getY(), o.getY(), o.getZ());
            return;
        }
        for (WorldGen.Data.Entry e : WorldGen.Data.get(l).structures) {   // 예전 방식(플레이어 주변에 지은) 마을: 높이를 모름 → 플레이어 높이 근처를 훑음
            if (!e.type().equals("village") || Math.abs(p.getX() - e.x()) > 40 || Math.abs(p.getZ() - e.z()) > 40) continue;
            int ox = e.x() - StructureBuilder.VILLAGE_SIZE / 2, oz = e.z() - StructureBuilder.VILLAGE_SIZE / 2;
            refit(l, ox, p.getBlockY() - 24, p.getBlockY() + 24, oz);
        }
    }

    /** 공방 바닥 줄(원점 y0~y1 사이)에서 전시물을 바꿈. 바꾼 개수 */
    public static int refit(ServerLevel l, int ox, int y0, int y1, int oz) {
        int hx = ox + StructureBuilder.VILLAGE_HALL[0], hz = oz + StructureBuilder.VILLAGE_HALL[1];
        GangHQ.Data d = GangHQ.Data.get(l);
        long flag = BlockPos.asLong(ox, 0, oz) ^ 0x7A11A6E5L;
        if (d.next(flag) != 0) return 0;
        if (!l.isLoaded(new BlockPos(hx, y0, hz)) || !l.isLoaded(new BlockPos(hx + 15, y0, hz + 13))) return 0;
        int n = 0;
        for (int y = y0; y <= y1; y++)
            for (Object[] w : StructureBuilder.VILLAGE_HALL_ROW) {
                BlockPos at = new BlockPos(hx + (int) w[0], y, hz + 10);
                if (!exhibit(l.getBlockState(at))) continue;
                l.removeBlockEntity(at);
                l.setBlock(at, (BlockState) w[1], 3);
                n++;
            }
        if (n > 0 || y0 == y1) d.set(flag, 1);
        refitted += n;
        return n;
    }
}
