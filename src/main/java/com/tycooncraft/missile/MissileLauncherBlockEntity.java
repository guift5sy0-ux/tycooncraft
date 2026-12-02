package com.tycooncraft.missile;

import com.tycooncraft.registry.ModBlockEntities;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 발사대: 0번 칸 미사일, 1번 칸 레드스톤 블록. 목표 좌표 기억, 발사 후 재정비 시간 */
public class MissileLauncherBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_RANGE = 600, REDSTONE_COST = 16, COOLDOWN = 200;
    public static int LAUNCHES;

    private final SimpleContainer inv = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack s) {
            return slot == 0 ? s.is(ModItems.MISSILE.get()) : s.is(Items.REDSTONE_BLOCK);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            MissileLauncherBlockEntity.this.setChanged();
            if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    };
    private int tx, tz, cooldown;
    private boolean targetSet;
    private UUID owner;
    /** 클라이언트 렌더: 발사대에 미사일이 실려 있나, 발사 직후 연기 */
    public boolean loaded;
    public int smoke;

    public MissileLauncherBlockEntity(BlockPos pos, BlockState s) {
        super(ModBlockEntities.MISSILE_LAUNCHER.get(), pos, s);
    }

    public SimpleContainer inv() {
        return inv;
    }

    public int targetX() {
        return targetSet ? tx : worldPosition.getX();
    }

    public int targetZ() {
        return targetSet ? tz : worldPosition.getZ();
    }

    public int cooldown() {
        return cooldown;
    }

    public void setOwner(UUID id) {
        owner = id;
        setChanged();
    }

    public Vec3 padTop() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, 0.5, 0);
    }

    public enum Result { OK, NO_MISSILE, NO_REDSTONE, TOO_FAR, TOO_CLOSE, COOLING }

    public Result check(int x, int z) {
        double d = Math.hypot(x + 0.5 - (worldPosition.getX() + 0.5), z + 0.5 - (worldPosition.getZ() + 0.5));
        if (cooldown > 0) return Result.COOLING;
        if (!inv.getItem(0).is(ModItems.MISSILE.get())) return Result.NO_MISSILE;
        if (!inv.getItem(1).is(Items.REDSTONE_BLOCK) || inv.getItem(1).getCount() < REDSTONE_COST) return Result.NO_REDSTONE;
        if (d > MAX_RANGE) return Result.TOO_FAR;
        if (d < 40) return Result.TOO_CLOSE;   // 자기 발밑 폭격 방지
        return Result.OK;
    }

    /** 서버: 발사 시도 */
    public Result launch(ServerPlayer p, int x, int z) {
        tx = x;
        tz = z;
        targetSet = true;
        setChanged();
        Result r = check(x, z);
        if (r != Result.OK) return r;
        ServerLevel sl = (ServerLevel) level;
        ItemStack m = inv.getItem(0).split(1);
        inv.getItem(1).shrink(REDSTONE_COST);
        inv.setChanged();
        BallisticMissile bm = new BallisticMissile(ModEntities.BALLISTIC_MISSILE.get(), sl);
        bm.setup(p, padTop(), x, z, MissileItem.isDud(m));
        sl.addFreshEntity(bm);
        cooldown = COOLDOWN;
        LAUNCHES++;
        Vec3 c = padTop();
        sl.playSound(null, c.x, c.y, c.z, com.tycooncraft.registry.ModSounds.RPG_FIRE.get(), SoundSource.BLOCKS, 8f, 0.45f);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 6f, 0.5f);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4f, 0.6f);
        sl.sendParticles(com.tycooncraft.registry.ModParticles.SMOKE_LARGE.get(), c.x, c.y + 0.3, c.z, 80, 1.6, 0.3, 1.6, 0.12);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, c.x, c.y + 0.3, c.z, 40, 0.8, 0.2, 0.8, 0.08);
        sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        p.displayClientMessage(Component.translatable("msg.tycooncraft.missile.launched", x, z,
                (int) Math.hypot(x - worldPosition.getX(), z - worldPosition.getZ())).withStyle(ChatFormatting.GOLD), false);
        return r;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState st, MissileLauncherBlockEntity t) {
        if (t.cooldown > 0 && --t.cooldown % 20 == 0) t.setChanged();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState st, MissileLauncherBlockEntity t) {
        if (t.smoke > 0) {
            t.smoke--;
            var r = level.random;
            Vec3 c = t.padTop();
            for (int i = 0; i < 3; i++)
                level.addParticle(com.tycooncraft.registry.ModParticles.SMOKE_LARGE.get(), c.x + (r.nextDouble() - 0.5) * 3, c.y + 0.2, c.z + (r.nextDouble() - 0.5) * 3,
                        (r.nextDouble() - 0.5) * 0.2, 0.03, (r.nextDouble() - 0.5) * 0.2);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("Inv", inv.createTag(reg));
        tag.putInt("TX", tx);
        tag.putInt("TZ", tz);
        tag.putBoolean("TSet", targetSet);
        tag.putInt("Cool", cooldown);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        inv.fromTag(tag.getList("Inv", 10), reg);
        tx = tag.getInt("TX");
        tz = tag.getInt("TZ");
        targetSet = tag.getBoolean("TSet");
        cooldown = tag.getInt("Cool");
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        if (tag.contains("Loaded")) {
            boolean was = loaded;
            loaded = tag.getBoolean("Loaded");
            if (was && !loaded) smoke = 60;   // 방금 발사됨
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = super.getUpdateTag(reg);
        tag.putBoolean("Loaded", inv.getItem(0).is(ModItems.MISSILE.get()));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.tycooncraft.missile_launcher");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new MissileLauncherMenu(id, inv, this);
    }
}
