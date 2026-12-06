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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v0.43.38 검문대 (금속 탐지 문): 두 칸 높이의 문틀. 가운데를 지나가는 사람·몹의 인벤토리에서
 * 총·탄약·폭발물(아이템 태그 tycooncraft:checkpoint_contraband 또는 총기)을 찾으면 경보 + 빨간 불 + 레드스톤 신호.
 * 셜커 상자 안은 들여다보지 않음 (상자째로는 위험물이 아님). 꾸러미(bundle) 안은 봄.
 */
public class CheckpointBlock extends HorizontalDirectionalBlock {
    public static final com.mojang.serialization.MapCodec<CheckpointBlock> CODEC = simpleCodec(CheckpointBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty ALARM = BooleanProperty.create("alarm");
    public static final TagKey<Item> CONTRABAND = TagKey.create(net.minecraft.core.registries.Registries.ITEM, com.tycooncraft.TycoonCraft.id("checkpoint_contraband"));
    private static final VoxelShape NS = Shapes.or(box(0, 0, 4, 3, 16, 12), box(13, 0, 4, 16, 16, 12));
    private static final VoxelShape EW = Shapes.or(box(4, 0, 0, 12, 16, 3), box(4, 0, 13, 12, 16, 16));
    private static final VoxelShape NS_TOP = Shapes.or(NS, box(0, 12, 4, 16, 16, 12));
    private static final VoxelShape EW_TOP = Shapes.or(EW, box(4, 12, 0, 12, 16, 16));
    private static final Map<UUID, Long> LAST = new HashMap<>();
    public static int alarms, clears;
    public static String lastReport = "";

    public CheckpointBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(ALARM, false));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, HALF, ALARM);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        if (p.getY() >= ctx.getLevel().getMaxBuildHeight() - 1 || !ctx.getLevel().getBlockState(p.above()).canBeReplaced(ctx)) return null;
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());   // 지나가는 방향 = 바라본 방향
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
        l.setBlock(p.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        DoubleBlockHalf h = s.getValue(HALF);
        if (d.getAxis() == Direction.Axis.Y && (h == DoubleBlockHalf.LOWER) == (d == Direction.UP))
            return n.is(this) && n.getValue(HALF) != h ? s.setValue(ALARM, n.getValue(ALARM)) : Blocks.AIR.defaultBlockState();
        return super.updateShape(s, d, n, l, p, np);
    }

    @Override
    public BlockState playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && pl.isCreative() && s.getValue(HALF) == DoubleBlockHalf.UPPER) {   // 창작 모드로 윗칸을 부숴도 아랫칸이 떨어뜨리지 않게
            BlockPos lo = p.below();
            if (l.getBlockState(lo).is(this)) l.setBlock(lo, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        if (s.getValue(HALF) == DoubleBlockHalf.UPPER) return l.getBlockState(p.below()).is(this);
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        boolean ns = s.getValue(FACING).getAxis() == Direction.Axis.Z;
        boolean top = s.getValue(HALF) == DoubleBlockHalf.UPPER;
        return ns ? (top ? NS_TOP : NS) : (top ? EW_TOP : EW);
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
        if (l.isClientSide || !(e instanceof LivingEntity le) || e.isSpectator() || s.getValue(HALF) != DoubleBlockHalf.LOWER) return;
        // 가운데(통로)를 지날 때만
        double side = s.getValue(FACING).getAxis() == Direction.Axis.Z ? e.getX() - (p.getX() + 0.5) : e.getZ() - (p.getZ() + 0.5);
        if (Math.abs(side) > 0.35) return;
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

    static void setAlarm(ServerLevel l, BlockPos lower, BlockState s, boolean on) {
        l.setBlock(lower, s.setValue(ALARM, on), 3);
        BlockState up = l.getBlockState(lower.above());
        if (up.getBlock() instanceof CheckpointBlock) l.setBlock(lower.above(), up.setValue(ALARM, on), 3);
        l.updateNeighborsAt(lower, s.getBlock());
        l.updateNeighborsAt(lower.above(), s.getBlock());
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (s.getValue(ALARM) && s.getValue(HALF) == DoubleBlockHalf.LOWER) setAlarm(l, p, s, false);
    }

    /** 경보 중: 윗칸 표시등에서 빨간 빛이 번쩍 */
    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (!s.getValue(ALARM) || s.getValue(HALF) != DoubleBlockHalf.UPPER || (l.getGameTime() / 4) % 2 == 0) return;
        for (int i = 0; i < 3; i++)
            l.addParticle(new DustParticleOptions(new Vector3f(1f, 0.1f, 0.05f), 1.2f), p.getX() + 0.2 + r.nextDouble() * 0.6, p.getY() + 0.9, p.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.02, 0);
    }
}
