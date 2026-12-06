package com.tycooncraft.block;

import com.tycooncraft.TycoonCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * v0.43.31 경사 컨베이어 운반: 비탈 위의 아이템·몹·플레이어를 벨트 면에 붙여 사선으로 옮김.
 * 비탈 윗부분(칸 높이 1~1.5)은 그 칸 '위' 칸이라 블록의 entityInside 가 못 불리므로 엔티티 틱에서 직접 처리.
 * 플레이어는 자기 클라이언트가, 나머지는 서버가 옮김.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class SlopeConveyors {
    public static int MOVED;

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post ev) {
        Entity e = ev.getEntity();
        if (!(e instanceof ItemEntity) && !(e instanceof LivingEntity)) return;
        if (e.isPassenger() || e.isVehicle() || e.isSpectator() || e.isShiftKeyDown() || e.noPhysics) return;
        Level l = e.level();
        if (e instanceof Player) { if (!e.isControlledByLocalInstance()) return; }
        else if (l.isClientSide) return;
        if (e instanceof Player p && p.getAbilities().flying) return;
        BlockPos b0 = BlockPos.containing(e.getX(), e.getY() + 0.01, e.getZ());
        for (int dy = 0; dy >= -1; dy--) {
            BlockPos b = b0.above(dy);
            BlockState s = l.getBlockState(b);
            if (!(s.getBlock() instanceof SlopeConveyorBlock)) continue;
            if (carry(e, s, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0)) MOVED++;
            return;
        }
    }

    /**
     * 비탈 하나 위에서 한 틱 옮기기. (cx, by, cz) = 칸 중심·바닥, yawDeg = 배 위라면 배가 돈 각도.
     * 엔티티 좌표는 그 칸 좌표계(배라면 로컬)로 넘김 — 여기선 월드 칸만 씀.
     */
    static boolean carry(Entity e, BlockState s, double cx, double by, double cz, float yawDeg) {
        double t = SlopeConveyorBlock.progress(s, cx, cz, e.getX(), e.getZ());
        if (t < -0.05 || t > 1.05) return false;
        double surf = by + SlopeConveyorBlock.surface(s, t);
        if (e.getY() < surf - 0.75 || e.getY() > surf + 0.4) return false;   // 비탈 위에 있지 않음 (점프 중 등)
        Direction f = s.getValue(ConveyorBlock.FACING);
        double sp = ConveyorBlock.pushSpeed(s) * 0.588;   // 비탈은 마찰 보정 없이 그대로 (위치를 직접 붙임)
        double next = by + SlopeConveyorBlock.surface(s, t + sp);
        if (t + sp > 1) next = by + (s.getValue(SlopeConveyorBlock.DOWN) ? 0.5 : 1.5);
        double px = f.getAxis() == Direction.Axis.Z ? (cx - e.getX()) * 0.2 : 0;
        double pz = f.getAxis() == Direction.Axis.X ? (cz - e.getZ()) * 0.2 : 0;
        e.setPos(e.getX(), surf, e.getZ());
        e.setDeltaMovement(f.getStepX() * sp + px, next - surf + (e instanceof ItemEntity ? 0.04 : 0.08), f.getStepZ() * sp + pz);
        e.setOnGround(true);
        e.resetFallDistance();
        return true;
    }

    private SlopeConveyors() {}
}
