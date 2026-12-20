package com.tycooncraft.block;

import com.tycooncraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v0.43.38 검문대 (금속 탐지 문). v0.43.86: 3칸 너비 × 3칸 높이로 커져 가운데 통로를 사람·몹이 그대로 걸어서 지나감.
 * 가운데 바닥 칸을 지나가는 사람·몹의 인벤토리에서 총·탄약·폭발물(아이템 태그 tycooncraft:checkpoint_contraband 또는 총기)을
 * 찾으면 경보 + 빨간 불 + 레드스톤 신호. 셜커 상자 안은 들여다보지 않음 (상자째로는 위험물이 아님). 꾸러미(bundle) 안은 봄.
 * 칸: COL 0/2 = 양쪽 기둥, 1 = 통로 · ROW 0 = 바닥 칸. 아이템은 가운데 바닥 칸(1,0)에서만 떨어짐.
 */
public class CheckpointBlock extends HorizontalDirectionalBlock {
    public static final com.mojang.serialization.MapCodec<CheckpointBlock> CODEC = simpleCodec(CheckpointBlock::new);
    public static final IntegerProperty COL = IntegerProperty.create("col", 0, 2);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 2);
    public static final BooleanProperty ALARM = BooleanProperty.create("alarm");
    public static final TagKey<Item> CONTRABAND = TagKey.create(net.minecraft.core.registries.Registries.ITEM, com.tycooncraft.TycoonCraft.id("checkpoint_contraband"));
    /** [방향 0..3 (북동남서)][col][row] */
    private static final VoxelShape[][][] SHAPES = new VoxelShape[4][3][3];
    private static final Map<UUID, Long> LAST = new HashMap<>();
    public static int alarms, clears;
    public static String lastReport = "";

    static {
        for (int f = 0; f < 4; f++)
            for (int c = 0; c < 3; c++)
                for (int r = 0; r < 3; r++) {
                    VoxelShape s = Shapes.empty();
                    for (double[] b : boxes(c, r)) s = Shapes.or(s, rotated(b, f));
                    SHAPES[f][c][r] = s;
                }
    }

    /** 북쪽을 볼 때 칸 모양 (tools/checkpoint_gen.py 와 같음) */
    private static double[][] boxes(int col, int row) {
        if (col == 1) {
            if (row == 0) return new double[][]{{0, 0, 0, 16, 0.5, 16}};
            if (row == 2) return new double[][]{{0, 5, 1, 16, 16, 15}};
            return new double[0][];        // 통로: 아무것도 없음
        }
        double[][] b = switch (row) {
            case 0 -> new double[][]{{5, 0, 0, 16, 1.5, 16}, {9, 1.5, 2, 16, 16, 14}};
            case 1 -> new double[][]{{9, 0, 2, 16, 16, 14}};
            default -> new double[][]{{9, 0, 2, 16, 5, 14}, {9, 5, 1, 16, 16, 15}};
        };
        if (col == 2) for (double[] a : b) { double x0 = a[0]; a[0] = 16 - a[3]; a[3] = 16 - x0; }
        return b;
    }

    /** 위에서 볼 때 시계 방향으로 f × 90° (블록 상태 모델 y 회전과 같음): (x, z) → (16 - z, x) */
    private static VoxelShape rotated(double[] b, int f) {
        double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
        for (int i = 0; i < f; i++) {
            double nx0 = 16 - z1, nx1 = 16 - z0, nz0 = x0, nz1 = x1;
            x0 = nx0; x1 = nx1; z0 = nz0; z1 = nz1;
        }
        return box(x0, b[1], z0, x1, b[4], z1);
    }

    public CheckpointBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COL, 1).setValue(ROW, 0).setValue(ALARM, false));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, COL, ROW, ALARM);
    }

    /** 가운데 바닥 칸 기준 (col, row) 칸의 위치 */
    public static BlockPos partPos(BlockPos center, Direction facing, int col, int row) {
        return center.relative(facing.getClockWise(), col - 1).above(row);
    }

    /** 이 칸에서 가운데 바닥 칸으로 */
    public static BlockPos centerOf(BlockPos p, BlockState s) {
        return p.relative(s.getValue(FACING).getClockWise(), 1 - s.getValue(COL)).below(s.getValue(ROW));
    }

    public static boolean isMaster(BlockState s) {
        return s.getValue(COL) == 1 && s.getValue(ROW) == 0;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        Direction f = ctx.getHorizontalDirection();   // 지나가는 방향 = 바라본 방향
        Level l = ctx.getLevel();
        if (p.getY() + 2 >= l.getMaxBuildHeight()) return null;
        for (int c = 0; c < 3; c++)
            for (int r = 0; r < 3; r++) {
                BlockPos q = partPos(p, f, c, r);
                if (!l.getBlockState(q).canBeReplaced(ctx) || !l.getWorldBorder().isWithinBounds(q)) return null;
            }
        return defaultBlockState().setValue(FACING, f);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
        placeParts(l, p, s);
    }

    /** 가운데 바닥 칸 (이미 놓인) 둘레 8칸을 채움 */
    public static void placeParts(Level l, BlockPos center, BlockState master) {
        Direction f = master.getValue(FACING);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                if (c != 1 || r != 0) l.setBlock(partPos(center, f, c, r), master.setValue(COL, c).setValue(ROW, r), 3);
    }

    /** 시험용: 9칸 한꺼번에 놓기 */
    public static void placeAll(Level l, BlockPos center, Direction f) {
        BlockState m = com.tycooncraft.registry.ModBlocks.CHECKPOINT.get().defaultBlockState().setValue(FACING, f);
        l.setBlock(center, m, 3);
        placeParts(l, center, m);
    }

    /** 이웃 칸이 바뀌었을 때: 그 쪽에 있어야 할 짝 칸이 없어졌으면 이 칸도 사라짐 (부서지면 전체가 함께 없어짐) */
    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        Direction f = s.getValue(FACING);
        int c = s.getValue(COL), r = s.getValue(ROW), ec = c, er = r;
        if (d == Direction.UP) er = r + 1;
        else if (d == Direction.DOWN) er = r - 1;
        else if (d == f.getClockWise()) ec = c + 1;
        else if (d == f.getCounterClockWise()) ec = c - 1;
        else return s;
        if (ec < 0 || ec > 2 || er < 0 || er > 2) return s;
        boolean ok = n.is(this) && n.getValue(FACING) == f && n.getValue(COL) == ec && n.getValue(ROW) == er;
        return ok ? s : Blocks.AIR.defaultBlockState();
    }

    @Override
    public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && pl.isCreative() && !isMaster(s)) {   // 창작 모드로 다른 칸을 부숴도 가운데 칸이 아이템을 떨어뜨리지 않게
            BlockPos c = centerOf(p, s);
            if (l.getBlockState(c).is(this)) l.setBlock(c, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        int f = switch (s.getValue(FACING)) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        return SHAPES[f][s.getValue(COL)][s.getValue(ROW)];
    }

    /** 통로 바닥 매트는 고를 수만 있고 걸리지 않음 (얇은 턱에 막히지 않게) */
    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(COL) == 1 && s.getValue(ROW) == 0 ? Shapes.empty() : getShape(s, l, p, c);
    }

    @Override
    protected boolean isSignalSource(BlockState s) {
        return true;
    }

    @Override
    protected int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) {
        return s.getValue(ALARM) ? 15 : 0;
    }

    /** 위험물 개수 (셜커 상자 안은 안 봄, 꾸러미 안은 봄) */
    public static int contraband(LivingEntity e, Map<String, Integer> found) {
        int n = 0;
        if (e instanceof Player p) {
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) n += count(inv.getItem(i), found);
        } else {
            for (EquipmentSlot sl : EquipmentSlot.values()) n += count(e.getItemBySlot(sl), found);
        }
        return n;
    }

    static int count(ItemStack st, Map<String, Integer> found) {
        if (st.isEmpty()) return 0;
        int n = 0;
        if (st.getItem() instanceof com.tycooncraft.gun.GunItem || st.is(CONTRABAND)) {
            n = st.getCount();
            found.merge(st.getHoverName().getString(), st.getCount(), Integer::sum);
        }
        var bundle = st.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) for (ItemStack in : bundle.items()) n += count(in, found);
        return n;   // 셜커 상자(CONTAINER 구성요소)는 일부러 안 열어 봄
    }

    @Override
    protected void entityInside(BlockState s, Level l, BlockPos p, Entity e) {
        if (l.isClientSide || !(e instanceof LivingEntity le) || e.isSpectator() || !isMaster(s)) return;   // 가운데 통로 바닥 칸을 지날 때만
        long now = l.getGameTime();
        Long last = LAST.get(e.getUUID());
        if (last != null && now - last < 40) return;
        LAST.put(e.getUUID(), now);
        if (LAST.size() > 512) LAST.clear();
        Map<String, Integer> found = new java.util.LinkedHashMap<>();
        int n = contraband(le, found);
        ServerLevel sl = (ServerLevel) l;
        if (n > 0) {
            alarms++;
            setAlarm(sl, p, s, true);
            sl.scheduleTick(p, this, 60);
            sl.playSound(null, p, ModSounds.CHECKPOINT_ALARM.get(), SoundSource.BLOCKS, 2.0f, 1f);
            StringBuilder sb = new StringBuilder();
            found.forEach((k, v) -> { if (sb.length() < 80) sb.append(sb.isEmpty() ? "" : ", ").append(k).append(" ×").append(v); });
            lastReport = sb.toString();
            Component msg = Component.translatable("message.tycooncraft.checkpoint.alarm", e.getDisplayName(), sb.toString()).withStyle(ChatFormatting.RED);
            for (ServerPlayer sp : sl.players())
                if (sp.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) < 24 * 24) sp.displayClientMessage(msg, true);
        } else if (!s.getValue(ALARM)) {
            clears++;
            sl.playSound(null, p, ModSounds.CHECKPOINT_CLEAR.get(), SoundSource.BLOCKS, 0.8f, 1f);
            if (e instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("message.tycooncraft.checkpoint.clear").withStyle(ChatFormatting.GREEN), true);
        }
    }

    static void setAlarm(ServerLevel l, BlockPos center, BlockState s, boolean on) {
        Direction f = s.getValue(FACING);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) {
                BlockPos q = partPos(center, f, c, r);
                BlockState st = l.getBlockState(q);
                if (st.getBlock() instanceof CheckpointBlock && st.getValue(ALARM) != on) l.setBlock(q, st.setValue(ALARM, on), 3);
                l.updateNeighborsAt(q, s.getBlock());
            }
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (s.getValue(ALARM) && isMaster(s)) setAlarm(l, p, s, false);
    }

    /** 경보 중: 머리 경광등에서 빨간 빛이 번쩍 */
    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (!s.getValue(ALARM) || s.getValue(COL) != 1 || s.getValue(ROW) != 2 || (l.getGameTime() / 4) % 2 == 0) return;
        for (int i = 0; i < 4; i++)
            l.addParticle(new DustParticleOptions(new Vector3f(1f, 0.1f, 0.05f), 1.2f), p.getX() + 0.3 + r.nextDouble() * 0.4, p.getY() + 1.1, p.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.03, 0);
    }
}
