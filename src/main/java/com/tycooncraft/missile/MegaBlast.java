package com.tycooncraft.missile;

import com.tycooncraft.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * v0.42 미사일 탄두 폭발: TNT 300개 동시 폭발 수준 → 반경 약 24칸 크레이터 (아래쪽은 그릇 모양으로 얕게).
 * 한 번에 다 파면 서버가 멈추므로 가까운 곳부터 한 틱에 6000칸씩 나눠 판다 (약 10틱).
 * 흑요석급(폭발 저항 1200 이상)은 중심부 외에는 버팀. 테두리는 그을림(현무암·흑암·거친 흙), 불이 남. 버섯구름 5초.
 */
public final class MegaBlast {
    public static final int R = 24, PER_TICK = 1800;
    public static int STARTED, BLOCKS_REMOVED;
    private static final List<MegaBlast> ACTIVE = new ArrayList<>();
    private static int[][] OFFSETS;

    private final ServerLevel level;
    private final BlockPos c;
    private final Vec3 cv;
    @Nullable
    private final LivingEntity owner;
    private int cursor, age;
    private boolean carved;
    public int removed;

    private MegaBlast(ServerLevel level, Vec3 at, @Nullable LivingEntity owner) {
        this.level = level;
        this.cv = at;
        this.c = BlockPos.containing(at);
        this.owner = owner;
    }

    /** 서버 시작 때 미리 계산 (첫 폭발 때 렉이 튀지 않게) */
    public static void warm() {
        offsets();
    }

    private static int[][] offsets() {
        if (OFFSETS == null) {
            List<int[]> l = new ArrayList<>();
            int m = R + 3;
            for (int x = -m; x <= m; x++)
                for (int y = -m; y <= m; y++)
                    for (int z = -m; z <= m; z++)
                        if (x * x + y * y + z * z <= m * m) l.add(new int[]{x, y, z});
            OFFSETS = l.toArray(new int[0][]);
            Arrays.sort(OFFSETS, (a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1] + a[2] * a[2], b[0] * b[0] + b[1] * b[1] + b[2] * b[2]));
        }
        return OFFSETS;
    }

    public static MegaBlast start(ServerLevel sl, Vec3 at, @Nullable LivingEntity owner) {
        MegaBlast b = new MegaBlast(sl, at, owner);
        ACTIVE.add(b);
        STARTED++;
        b.blastEntities();
        b.effects();
        return b;
    }

    public static double maxTickMs, maxCarveMs, maxCloudMs;

    public static void tickAll(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        long t0 = System.nanoTime();
        for (Iterator<MegaBlast> it = ACTIVE.iterator(); it.hasNext(); ) {
            MegaBlast b = it.next();
            if (b.tick()) it.remove();
        }
        maxTickMs = Math.max(maxTickMs, (System.nanoTime() - t0) / 1e6);
    }

    /** 멀리서도 보이게 (기본은 32칸 안 사람에게만 보냄) */
    static <T extends net.minecraft.core.particles.ParticleOptions> void send(ServerLevel sl, T type, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        for (ServerPlayer p : sl.players())
            if (p.distanceToSqr(x, y, z) < 512 * 512) sl.sendParticles(p, type, true, x, y, z, n, dx, dy, dz, sp);
    }

    public static boolean busy() {
        return !ACTIVE.isEmpty();
    }

    /** 방향에 따라 반경이 조금씩 들쭉날쭉 */
    private static double reach(int x, int y, int z) {
        double n = Math.sin(x * 0.37 + z * 0.11) + Math.sin(z * 0.31 - y * 0.23) + Math.sin(y * 0.41 + x * 0.19);
        return R * (0.9 + 0.035 * n);
    }

    /** @return 끝났으면 true */
    private boolean tick() {
        age++;
        if (age % 10 == 1) {
            ChunkPos cp = new ChunkPos(c);
            level.getChunkSource().addRegionTicket(BallisticMissile.TICKET, cp, 3, cp);
        }
        long a = System.nanoTime();
        if (!carved) carve();
        long b = System.nanoTime();
        cloud();
        long c2 = System.nanoTime();
        maxCarveMs = Math.max(maxCarveMs, (b - a) / 1e6);
        maxCloudMs = Math.max(maxCloudMs, (c2 - b) / 1e6);
        return carved && age > 110;
    }

    private void carve() {
        int[][] off = offsets();
        int end = Math.min(off.length, cursor + PER_TICK);
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        var rnd = level.random;
        for (; cursor < end; cursor++) {
            int[] o = off[cursor];
            // 아래쪽은 얕은 그릇 모양
            double yy = o[1] < 0 ? o[1] * 1.35 : o[1];
            double d = Math.sqrt(o[0] * o[0] + yy * yy + o[2] * o[2]);
            double r = reach(o[0], o[1], o[2]);
            if (d > r + 2.5) continue;
            mp.set(c.getX() + o[0], c.getY() + o[1], c.getZ() + o[2]);
            if (!level.isInWorldBounds(mp)) continue;
            BlockState st = level.getBlockState(mp);
            if (st.isAir()) continue;
            float hard = st.getDestroySpeed(level, mp);
            if (hard < 0) continue;   // 기반암 등
            if (d < r) {
                if (st.getBlock().getExplosionResistance() >= 1200 && d > r * 0.4) continue;
                boolean rim = d > r - 1.6;
                level.setBlock(mp, Blocks.AIR.defaultBlockState(), rim ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                removed++;
                BLOCKS_REMOVED++;
            } else if (rnd.nextFloat() < 0.5f && (st.is(BlockTags.DIRT) || st.is(BlockTags.BASE_STONE_OVERWORLD) || st.is(BlockTags.SAND) || st.is(Blocks.GRAVEL))) {
                // 그을린 테두리
                BlockState s2 = switch (rnd.nextInt(4)) {
                    case 0 -> Blocks.BLACKSTONE.defaultBlockState();
                    case 1 -> Blocks.BASALT.defaultBlockState();
                    case 2 -> Blocks.COARSE_DIRT.defaultBlockState();
                    default -> Blocks.TUFF.defaultBlockState();
                };
                level.setBlock(mp, s2, Block.UPDATE_CLIENTS);
            }
        }
        if (cursor >= off.length) {
            carved = true;
            ignite();
        }
    }

    /** 크레이터 바깥 땅은 그을리고(거친 흙·흙), 군데군데 불 */
    private void ignite() {
        var rnd = level.random;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 900; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, rr = Math.sqrt(rnd.nextDouble()) * R * 1.6;
            int x = c.getX() + Mth.floor(Math.cos(a) * rr), z = c.getZ() + Mth.floor(Math.sin(a) * rr);
            for (int y = c.getY() + R; y > c.getY() - R; y--) {
                mp.set(x, y, z);
                BlockState st = level.getBlockState(mp);
                if (st.isAir() || st.is(Blocks.FIRE)) continue;
                double k = 1 - rr / (R * 1.6);   // 가운데일수록 1
                if (rnd.nextDouble() < 0.35 + 0.6 * k && (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT) || st.is(Blocks.PODZOL) || st.is(Blocks.MYCELIUM)))
                    level.setBlock(mp, (rnd.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
                else if (st.is(BlockTags.LEAVES) || st.is(BlockTags.FLOWERS) || st.canBeReplaced())
                    level.setBlock(mp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                BlockPos up = mp.above();
                if (rnd.nextDouble() < 0.06 + 0.22 * k && level.getBlockState(up).isAir() && level.getBlockState(mp).isFaceSturdy(level, mp, net.minecraft.core.Direction.UP))
                    level.setBlockAndUpdate(up, Blocks.FIRE.defaultBlockState());
                break;
            }
        }
    }

    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> MISSILE_BLAST =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.tycooncraft.TycoonCraft.id("missile_blast"));
    /** 플레이어 즉사 반경 (풀인챈트 갑옷·저항 효과·방패·탈것 무시) */
    public static final double LETHAL = 15;
    public static int KILLED_MOBS, KILLED_PLAYERS;
    public static boolean DEBUG = Boolean.getBoolean("tycooncraft.autotest");

    public static boolean isMissile(net.minecraft.world.damagesource.DamageSource s) {
        return s.is(MISSILE_BLAST);
    }

    /**
     * 폭발 순간 (반경 2.2R ≈ 53칸):
     *  - 몹(플레이어 아닌 생물)은 거리와 상관없이 무조건 즉사
     *  - 플레이어는 15칸 안이면 즉사 (갑옷·인챈트·저항·방패·탈것 무시. 불사의 토템은 발동),
     *    그 밖은 거리에 따라 줄어드는 일반 폭발 피해 (방어구로 줄일 수 있음)
     *  - 반경 R 안 떨어진 아이템 소멸
     */
    private void blastEntities() {
        double reach = R * 2.2;
        var lethalSrc = new net.minecraft.world.damagesource.DamageSource(
                level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(MISSILE_BLAST), null, owner, cv);
        var src = level.damageSources().explosion(null, owner);
        for (Entity e : level.getEntities((Entity) null, new AABB(cv, cv).inflate(reach), Entity::isAlive)) {
            double d = e.position().distanceTo(cv);
            if (d > reach) continue;
            double k = 1 - d / reach;
            if (e instanceof ItemEntity && d < R) {
                e.discard();
                continue;
            }
            e.invulnerableTime = 0;
            if (DEBUG) System.out.println("[AUTOTEST] v421 blast hit " + e.getType().toShortString() + String.format(" d=%.1f", d) + " alive=" + e.isAlive());
            if (e instanceof net.minecraft.world.entity.player.Player pl) {
                if (d <= LETHAL) {
                    if (pl.hurt(lethalSrc, 100000f) && !pl.isAlive()) KILLED_PLAYERS++;
                } else pl.hurt(src, (float) (6 + 110 * Math.pow(k, 1.3)));
            } else if (e instanceof LivingEntity le) {
                le.hurt(lethalSrc, 1.0e7f);
                if (le.isAlive() && !le.isInvulnerable()) {   // 자체 피해 감소가 있는 보스도 확실히
                    le.setHealth(0f);
                    le.die(lethalSrc);
                }
                if (!le.isAlive()) KILLED_MOBS++;
            } else e.hurt(src, (float) (6 + 110 * Math.pow(k, 1.3)));
            Vec3 push = e.position().subtract(cv).normalize().scale(3.2 * k).add(0, 0.9 * k, 0);
            e.push(push.x, push.y, push.z);
            e.hurtMarked = true;
            if (k > 0.35) e.igniteForSeconds(8);
        }
    }

    private void effects() {
        Vec3 p = cv;
        level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 40f, 0.45f);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 30f, 0.55f);
        level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 10f, 0.5f);
        var rnd = level.random;
        for (int i = 0; i < 14; i++) {
            double ox = (rnd.nextDouble() - 0.5) * R * 1.2, oy = rnd.nextDouble() * R * 0.5, oz = (rnd.nextDouble() - 0.5) * R * 1.2;
            send(level, ParticleTypes.EXPLOSION_EMITTER, p.x + ox, p.y + oy, p.z + oz, 1, 0, 0, 0, 0);
        }
        send(level, ParticleTypes.FLASH, p.x, p.y + 4, p.z, 6, 4, 4, 4, 0);
        send(level, ParticleTypes.LAVA, p.x, p.y + 2, p.z, 120, R * 0.4, 4, R * 0.4, 0.3);
        // 멀리 있는 사람에게도 들리는 굉음 (거리 비례 지연 없음)
        for (ServerPlayer pl : level.players()) {
            double d = pl.position().distanceTo(p);
            if (d > 64 && d < 1200)
                pl.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, (float) Mth.clamp(1.5 - d / 1000, 0.3, 1.2), 0.5f);
        }
    }

    /** 불덩이 → 버섯구름: 처음 15틱은 커다란 폭발 덩어리, 이후 기둥과 위쪽 둥근 갓이 5초간 자람 */
    private void cloud() {
        if (age > 120) return;
        var rnd = level.random;
        Vec3 p = cv;
        if (age <= 15) {
            for (int i = 0; i < 4; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, rr = rnd.nextDouble() * R * 0.8, hy = rnd.nextDouble() * (6 + age * 1.5);
                send(level, ParticleTypes.EXPLOSION_EMITTER, p.x + Math.cos(a) * rr, p.y + hy, p.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
            }
            send(level, ParticleTypes.FLAME, p.x, p.y + 4, p.z, 40, R * 0.4, 5, R * 0.4, 0.15);
            send(level, ParticleTypes.LARGE_SMOKE, p.x, p.y + 2, p.z, 40, R * 0.6, 1.5, R * 0.6, 0.2);
        }
        if (age % 2 != 0) return;
        double h = Math.min(70, 10 + age * 0.9);
        // 기둥
        send(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, p.x, p.y + 2, p.z, 18, 3.5, 2, 3.5, 0.09);
        send(level, ParticleTypes.LARGE_SMOKE, p.x, p.y + h * 0.5, p.z, 16, 3, h * 0.3, 3, 0.02);
        // 갓 (위쪽 둥근 덩어리)
        for (int i = 0; i < 14; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, rr = rnd.nextDouble() * (6 + Math.min(age, 80) * 0.22);
            double yy = h + (rnd.nextDouble() - 0.3) * 8;
            send(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, p.x + Math.cos(a) * rr, p.y + yy, p.z + Math.sin(a) * rr, 1, 0.5, 0.5, 0.5, 0.0);
        }
        if (age < 30) send(level, ParticleTypes.FLAME, p.x, p.y + h * 0.6, p.z, 14, 3, h * 0.3, 3, 0.04);
        // 바닥 충격파 고리
        if (age < 40) {
            for (int i = 0; i < 10; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, rr = age * 1.2;
                send(level, ParticleTypes.LARGE_SMOKE, p.x + Math.cos(a) * rr, p.y + 1, p.z + Math.sin(a) * rr, 1, 0.4, 0.3, 0.4, 0.01);
            }
        }
    }
}
