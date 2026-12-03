package com.tycooncraft.gun;

import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModParticles;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * v0.43 화염방사기: 누르고 있는 동안 매 틱 불길을 뿜는다 (사거리 9칸, 원뿔 약 22°).
 * 맞은 생물은 6초간 불이 붙고 2틱마다 화염 피해 (화염 저항이면 무시). 닿은 블록 옆에 가끔 불이 붙는다.
 * 연료: 연료통 1개를 넣으면 가득 (200틱 = 10초). 물속에서는 나가지 않는다.
 */
public class FlamethrowerItem extends GunItem {
    public static int FLAME_TICKS, FLAME_HITS, FIRES_LIT;
    private static final Map<UUID, Long> LAST_FLAME = new HashMap<>();

    public FlamethrowerItem(Properties properties, GunStats stats) {
        super(properties, stats);
    }

    @Override
    public int[] modes(ItemStack stack) {
        return new int[]{AUTO};
    }

    /** 사격음은 불길이 막 나올 때 점화음 + 6틱마다 분사음 (매 틱 내면 너무 많음) */
    @Override
    protected boolean shotSound(Player player) {
        long t = player.level().getGameTime();
        return t % 6 == 0;
    }

    @Override
    protected void fire(ServerLevel level, Player player, ItemStack stack, int silencerTier) {
        FLAME_TICKS++;
        Vec3 look = player.getViewVector(1f), eye = player.getEyePosition();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 muzzle = eye.add(look.scale(1.15)).add(right.scale(0.2)).add(0, -0.2, 0);
        long now = level.getGameTime();
        Long last = LAST_FLAME.put(player.getUUID(), now);
        if (last == null || now - last > 4)
            level.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.FLAME_IGNITE.get(), SoundSource.PLAYERS, 1.2f, 0.95f + level.random.nextFloat() * 0.1f);
        if (player.isUnderWater() || level.getFluidState(BlockPos.containing(muzzle)).isSource()) {
            level.sendParticles(ParticleTypes.BUBBLE, muzzle.x, muzzle.y, muzzle.z, 6, 0.1, 0.1, 0.1, 0.05);
            if (now % 6 == 0) level.playSound(null, muzzle.x, muzzle.y, muzzle.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
            return;
        }
        double range = stats().range();
        BlockHitResult bh = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        double reach = bh.getType() == HitResult.Type.MISS ? range : bh.getLocation().distanceTo(eye);
        // 불길: 앞으로 빠르게 뿜어져 퍼지다 연기로 (클라이언트 FlameJet 파티클)
        for (int i = 0; i < 7; i++) {
            double sp = 1.0 + level.random.nextDouble() * 0.2;
            Vec3 d = look.add(level.random.nextGaussian() * 0.05, level.random.nextGaussian() * 0.05, level.random.nextGaussian() * 0.05).normalize().scale(sp);
            Vec3 at = muzzle.add(look.scale(level.random.nextDouble() * 0.3));
            level.sendParticles(ModParticles.FLAME_JET.get(), at.x, at.y, at.z, 0, d.x, d.y, d.z, 1.0);
        }
        if (bh.getType() == HitResult.Type.BLOCK && now % 2 == 0) {
            Vec3 h = bh.getLocation();
            level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 3, 0.25, 0.25, 0.25, 0.02);
            if (level.random.nextFloat() < 0.07f) {
                BlockPos p = bh.getBlockPos().relative(bh.getDirection());
                if (level.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(level, p, bh.getDirection())) {
                    level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                    FIRES_LIT++;
                }
            }
        }
        // 맞은 생물: 원뿔 안 + 시야에 보이는 것
        DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE), player);
        AABB box = new AABB(eye, eye.add(look.scale(reach))).inflate(1.6);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator()
                && !player.isPassengerOfSameVehicle(e) && e != player.getVehicle())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > reach + 0.9) continue;
            double cos = to.scale(1 / Math.max(dist, 1e-4)).dot(look);
            if (cos < (dist < 2.2 ? 0.55 : 0.925)) continue;
            if (!player.hasLineOfSight(e)) continue;
            if (e.isInWaterRainOrBubble() && level.random.nextFloat() < 0.5f) continue;
            e.igniteForSeconds(6);
            if ((now + e.getId()) % 2 == 0) {
                e.invulnerableTime = 0;
                if (e.hurt(src, damage(stack))) FLAME_HITS++;
            }
        }
    }

    /** 연료통 1개를 넣으면 가득 찬다 */
    @Override
    protected void reload(Level level, Player player, ItemStack stack) {
        int current = ammo(stack);
        int mag = magazine(stack);
        if (current >= mag) return;
        boolean creative = player.getAbilities().instabuild;
        if (level.isClientSide) {
            if (creative || countAmmo(player.getInventory(), ModItems.FUEL_CANISTER.get()) > 0) CLIENT_RELOAD.start(stack, reloadTicks(stack), 1, current == 0);
            return;
        }
        if (!creative) {
            var inv = player.getInventory();
            boolean took = false;
            for (int i = 0; i < inv.getContainerSize() && !took; i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(ModItems.FUEL_CANISTER.get())) {
                    s.shrink(1);
                    took = true;
                }
            }
            if (!took) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DRY_FIRE.get(), SoundSource.PLAYERS, 0.8f, 0.9f);
                return;
            }
        }
        setAmmo(stack, mag);
        int rt = com.tycooncraft.blackmarket.BlackMarket.reloadTicks(player, reloadTicks(stack));
        player.getCooldowns().addCooldown(this, rt);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new com.tycooncraft.network.ReloadAnimPayload(player.getId(), rt, 1, current == 0));
    }
}
