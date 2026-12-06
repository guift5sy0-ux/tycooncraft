package com.tycooncraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * v0.43.31 경사 컨베이어: 45° 비탈로 한 칸 가는 동안 한 칸 오르거나 내림 (리프트 대신 사선 운반).
 * 화살표(FACING) = 나아가는 방향. 오르막: 나아갈수록 올라감, 내리막(DOWN): 나아갈수록 내려감.
 * 벨트 면 높이는 낮은 쪽 0.5, 높은 쪽 1.5 → 평평한 컨베이어(윗면 0.5)와 위아래 층이 그대로 이어짐.
 * 웅크리고 설치하면 내리막, 웅크리고 빈손 우클릭으로 오르막↔내리막. 미는 일은 {@link SlopeConveyors} 가 함.
 */
public class SlopeConveyorBlock extends ConveyorBlock {
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    private static final Map<Direction, VoxelShape> UP_SHAPES = new EnumMap<>(Direction.class), DOWN_SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction f : Direction.Plane.HORIZONTAL) {
            UP_SHAPES.put(f, steps(f, false));
            DOWN_SHAPES.put(f, steps(f, true));
        }
    }

    /** 비탈 아래에 깔린 계단 4단 (벨트 면보다 항상 낮게) */
    private static VoxelShape steps(Direction f, boolean down) {
        VoxelShape s = Shapes.empty();
        for (int i = 0; i < 4; i++) {
            int k = down ? 3 - i : i;   // 이 1/4 칸에서 벨트 면이 가장 낮은 곳
            double h = Math.min(16, 8 + k * 4);
            double a = i * 4, b = a + 4;   // 나아가는 방향으로 a~b
            VoxelShape box = switch (f) {
                case SOUTH -> Block.box(0, 0, a, 16, h, b);
                case NORTH -> Block.box(0, 0, 16 - b, 16, h, 16 - a);
                case EAST -> Block.box(a, 0, 0, b, h, 16);
                default -> Block.box(16 - b, 0, 0, 16 - a, h, 16);
            };
            s = Shapes.or(s, box);
        }
        return s.optimize();
    }

    public SlopeConveyorBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(DOWN, ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown());
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return (s.getValue(DOWN) ? DOWN_SHAPES : UP_SHAPES).get(s.getValue(FACING));
    }

    @Override
    protected void entityInside(BlockState s, Level l, BlockPos p, Entity e) {
        // 평평한 컨베이어처럼 밀지 않음 — SlopeConveyors 가 비탈을 따라 옮김
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!pl.isShiftKeyDown()) return super.useWithoutItem(s, l, p, pl, hit);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        boolean down = !s.getValue(DOWN);
        l.setBlock(p, s.setValue(DOWN, down), 3);
        pl.displayClientMessage(net.minecraft.network.chat.Component.translatable(down ? "message.tycooncraft.slope.down" : "message.tycooncraft.slope.up")
                .withStyle(net.minecraft.ChatFormatting.AQUA), true);
        return InteractionResult.CONSUME;
    }

    /** 칸 안에서 나아간 정도 0(들어온 쪽) ~ 1(나가는 쪽) */
    public static double progress(BlockState s, double cx, double cz, double x, double z) {
        Direction f = s.getValue(FACING);
        return (x - cx) * f.getStepX() + (z - cz) * f.getStepZ() + 0.5;
    }

    /** 나아간 정도 t 에서 벨트 면 높이 (칸 바닥 기준) */
    public static double surface(BlockState s, double t) {
        t = Math.max(0, Math.min(1, t));
        return s.getValue(DOWN) ? 1.5 - t : 0.5 + t;
    }
}
