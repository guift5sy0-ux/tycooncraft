package com.tycooncraft.vehicle;

import com.tycooncraft.TycoonCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * v0.37: 모든 탈것·디스트로이어가 움직이면서 나뭇잎·풀·꽃·유리·눈처럼 무른 블록(경도 0.35 이하)을 부수며 지나감.
 * 운전자 클라이언트는 같은 블록을 미리 지워 멈칫하지 않게 하고(서버가 곧 확정), 서버가 실제로 부숨(아이템 드롭).
 * 블록 엔티티·레일·레드스톤 부품은 건드리지 않음. 적 디스트로이어는 mobGriefing 규칙을 따름.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class Trample {
    public static final float MAX_HARDNESS = 0.35f;
    private static final Map<Entity, Vec3> LAST = new WeakHashMap<>();
    private static final Map<Entity, Integer> MOVED_AT = new WeakHashMap<>();
    public static int broken;

    static boolean applies(Entity e) {
        return e instanceof VehicleEntity || e instanceof LocomotiveEntity || e instanceof com.tycooncraft.ship.ShipEntity
                || e instanceof com.tycooncraft.mech.ProtoDestroyer || e instanceof com.tycooncraft.mech.ProtoScout
                || e instanceof com.tycooncraft.mob.DestroyerGolem || e instanceof com.tycooncraft.mob.carrier.ScoutDestroyer
                || e instanceof com.tycooncraft.mob.carrier.AerialDestroyer;
    }

    public static boolean weak(Level level, BlockPos pos, BlockState st) {
        if (st.isAir() || st.hasBlockEntity() || st.is(BlockTags.RAILS)) return false;
        if (!st.getFluidState().isEmpty() && st.getFluidState().isSource() && st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return false;
        var b = st.getBlock();
        if (b instanceof RedStoneWireBlock || b instanceof DiodeBlock || b instanceof RedstoneTorchBlock || b instanceof TripWireBlock || b instanceof TripWireHookBlock) return false;
        float h = st.getDestroySpeed(level, pos);
        return h >= 0 && h <= MAX_HARDNESS;
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post ev) {
        Entity e = ev.getEntity();
        if (!applies(e) || !e.isAlive()) return;
        Level level = e.level();
        Vec3 now = e.position();
        Vec3 last = LAST.put(e, now);
        Vec3 moved = last == null ? Vec3.ZERO : now.subtract(last);
        if (moved.horizontalDistanceSqr() > 1.0E-4 || e.horizontalCollision) MOVED_AT.put(e, e.tickCount);
        Integer at = MOVED_AT.get(e);
        if (at == null || e.tickCount - at > 10) return;
        if (moved.lengthSqr() > 64) moved = Vec3.ZERO;   // 순간이동
        boolean client = level.isClientSide;
        if (client) {
            if (!e.isControlledByLocalInstance() || e.getControllingPassenger() == null) return;
        } else if ((e instanceof Enemy || e instanceof HellBikeEntity hb && hb.isWild()) && !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        AABB bb = e.getBoundingBox();
        for (Entity p : e.getPassengers()) bb = bb.minmax(p.getBoundingBox());   // 탄 사람 머리도 길을 틈
        double pad = Math.min(0.6, 0.3 + bb.getXsize() * 0.04);
        AABB box = new AABB(bb.minX, bb.minY + 0.05, bb.minZ, bb.maxX, bb.maxY, bb.maxZ)
                .expandTowards(-moved.x, 0, -moved.z).inflate(pad, 0, pad);
        if (box.getXsize() * box.getYsize() * box.getZsize() > 30000) return;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX - 1e-4, box.maxY - 1e-4, box.maxZ - 1e-4))) {
            BlockState st = level.getBlockState(p);
            if (!weak(level, p, st)) continue;
            if (client) level.setBlock(p, st.getFluidState().createLegacyBlock(), 11);   // 미리 지움 (효과는 서버가)
            else {
                level.destroyBlock(p, true, e);
                broken++;
            }
            if (++n >= 32) break;
        }
    }

    private Trample() {}
}
