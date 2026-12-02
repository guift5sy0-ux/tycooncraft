package com.tycooncraft.missile;

import com.tycooncraft.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/**
 * v0.42 TC-600 탄도 미사일 (비행 중).
 * 1) 발사대에서 수직으로 솟구침 (2.5초)  2) 3차 베지어 곡선으로 높이 올랐다가 목표 위로  3) 거의 수직으로 내리꽂힘.
 * 날아가는 동안 지나가는 청크·목표 청크를 잠깐 로드해 둠. 방공 포대(CIWS)에 4발 맞으면 공중에서 터짐.
 */
public class BallisticMissile extends Projectile {
    public static final int BOOST = 50, HP = 4;
    public static int IMPACTS, DUD_LANDINGS, INTERCEPTS, CIWS_HITS;
    public static final TicketType<ChunkPos> TICKET = TicketType.create("tycooncraft_missile", Comparator.comparingLong(ChunkPos::toLong), 60);

    private int t, arcT, arcDur, hp = HP;
    private double tx, ty, tz;
    private boolean dud, arcSet;
    private Vec3 p0 = Vec3.ZERO, c1 = Vec3.ZERO, c2 = Vec3.ZERO, p3 = Vec3.ZERO;
    /** 마지막 실제 이동 (렌더·요격 판단용) */
    public Vec3 lastMove = new Vec3(0, 1, 0);

    public BallisticMissile(EntityType<? extends BallisticMissile> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public void setup(Entity owner, Vec3 pad, int x, int z, boolean dud) {
        setOwner(owner);
        setPos(pad.x, pad.y, pad.z);
        tx = x + 0.5;
        tz = z + 0.5;
        this.dud = dud;
        setXRot(-90);
        xRotO = -90;
        if (level() instanceof ServerLevel sl) {
            ChunkPos cp = new ChunkPos(BlockPos.containing(tx, 0, tz));
            sl.getChunkSource().addRegionTicket(TICKET, cp, 3, cp);
            sl.getChunk(cp.x, cp.z);   // 목표 지형 높이를 알기 위해 (필요하면 생성)
            ty = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
        }
    }

    public boolean isDud() {
        return dud;
    }

    public double targetX() {
        return tx;
    }

    public double targetZ() {
        return tz;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    private static Vec3 cubic(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double s) {
        double u = 1 - s;
        return a.scale(u * u * u).add(b.scale(3 * u * u * s)).add(c.scale(3 * u * s * s)).add(d.scale(s * s * s));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            Vec3 mv = position().subtract(xo, yo, zo);
            if (mv.lengthSqr() > 1e-4) lastMove = mv;
            Vec3 back = position().subtract(lastMove.normalize().scale(2.6));
            var r = random;
            for (int i = 0; i < 6; i++) {   // 배기 불꽃 + 굵은 연기 띠
                Vec3 q = back.subtract(lastMove.scale(i / 6.0));
                level().addParticle(ParticleTypes.FLAME, q.x, q.y, q.z, (r.nextDouble() - 0.5) * 0.1, (r.nextDouble() - 0.5) * 0.1, (r.nextDouble() - 0.5) * 0.1);
                level().addParticle(ModParticles.SMOKE_LARGE.get(), q.x + (r.nextDouble() - 0.5) * 0.6, q.y + (r.nextDouble() - 0.5) * 0.6, q.z + (r.nextDouble() - 0.5) * 0.6,
                        (r.nextDouble() - 0.5) * 0.05, 0.01, (r.nextDouble() - 0.5) * 0.05);
                if (i % 2 == 0) level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, q.x, q.y, q.z, (r.nextDouble() - 0.5) * 0.02, 0.01, (r.nextDouble() - 0.5) * 0.02);
            }
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        t++;
        if (t > 2400) {
            discard();
            return;
        }
        Vec3 pos = position();
        Vec3 next;
        if (t <= BOOST) {
            double v = Math.min(1.4, 0.06 + t * 0.03);
            next = pos.add(0, v, 0);
        } else {
            if (!arcSet) setupArc(pos);
            arcT++;
            double s = Math.min(1.0, arcT / (double) arcDur);
            next = cubic(p0, c1, c2, p3, s);
            // 목표 근처: 경보
            if (s > 0.55 && t % 10 == 0) warn(sl);
        }
        Vec3 mv = next.subtract(pos);
        // 지형·엔티티 충돌 (발사 직후 발사대는 무시)
        if (t > 12) {
            var bh = sl.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 end = bh.getType() != HitResult.Type.MISS ? bh.getLocation() : next;
            var eh = ProjectileUtil.getEntityHitResult(sl, this, pos, end, getBoundingBox().expandTowards(mv).inflate(1.0),
                    e -> e.isPickable() && !e.isSpectator() && (t > 60 || e != getOwner()) && !(e instanceof BallisticMissile));
            if (eh != null) {
                impact(sl, eh.getLocation());
                return;
            }
            if (bh.getType() != HitResult.Type.MISS) {
                impact(sl, bh.getLocation());
                return;
            }
        }
        setDeltaMovement(mv);
        lastMove = mv;
        setPos(next.x, next.y, next.z);
        if (mv.lengthSqr() > 1e-6) {
            setYRot((float) (Mth.atan2(mv.x, mv.z) * Mth.RAD_TO_DEG));
            setXRot((float) (Mth.atan2(mv.y, mv.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        if (arcSet && arcT >= arcDur) {
            impact(sl, next);
            return;
        }
        if (t % 5 == 0) keepLoaded(sl, next, mv);
        if (t % 8 == 0) sl.playSound(null, next.x, next.y, next.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 3f, 0.4f);
    }

    private void setupArc(Vec3 pos) {
        arcSet = true;
        p0 = pos;
        p3 = new Vec3(tx, ty, tz);
        double dist = Math.hypot(p3.x - p0.x, p3.z - p0.z);
        double h = Mth.clamp(dist * 0.35, 50, 170);
        double top = level().getMaxBuildHeight() + 60;
        double apexBase = Math.max(p0.y, p3.y);
        if (apexBase + h > top) h = Math.max(20, top - apexBase);
        c1 = p0.add(0, h * 0.9, 0);                     // 수직 상승을 이어서
        c2 = p3.add(0, h * 1.1 + (p0.y - p3.y) * 0.2, 0); // 위에서 내리꽂힘
        double len = dist + h * 2.2;
        arcDur = (int) Math.max(80, len / 2.4);
    }

    private void keepLoaded(ServerLevel sl, Vec3 at, Vec3 mv) {
        var cs = sl.getChunkSource();
        for (double k : new double[]{0, 8, 16}) {
            Vec3 q = at.add(mv.scale(k));
            ChunkPos cp = new ChunkPos(BlockPos.containing(q));
            cs.addRegionTicket(TICKET, cp, 2, cp);
        }
        ChunkPos tc = new ChunkPos(BlockPos.containing(tx, 0, tz));
        cs.addRegionTicket(TICKET, tc, 3, tc);
    }

    private void warn(ServerLevel sl) {
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(tx, p.getY(), tz) > 90 * 90) continue;
            p.displayClientMessage(Component.translatable("msg.tycooncraft.missile.incoming").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 1f, 2f);
        }
    }

    private void impact(ServerLevel sl, Vec3 at) {
        if (isRemoved()) return;
        if (dud) {
            DUD_LANDINGS++;
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 4f, 0.5f);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5f, 1.6f);
            sl.sendParticles(ModParticles.SMOKE_LARGE.get(), at.x, at.y + 0.5, at.z, 40, 1.0, 0.6, 1.0, 0.03);
            sl.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.5, at.z, 20, 0.8, 0.3, 0.8, 0.05);
            if (getOwner() instanceof ServerPlayer o)
                o.displayClientMessage(Component.translatable("msg.tycooncraft.missile.dud_landed").withStyle(ChatFormatting.GRAY), false);
        } else {
            IMPACTS++;
            MegaBlast.start(sl, at, getOwner() instanceof LivingEntity le ? le : null);
        }
        discard();
    }

    /** 방공 포대에 한 발 맞음 */
    public void hitByCiws() {
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        CIWS_HITS++;
        Vec3 p = position();
        sl.sendParticles(ModParticles.SPARK.get(), p.x, p.y, p.z, 10, 0.3, 0.3, 0.3, 0.2);
        if (--hp > 0) return;
        INTERCEPTS++;
        // 공중 폭발: 탄두 일부만 터지고 블록은 안 부숨
        sl.explode(this, damageSources().explosion(this, getOwner()), null, p.x, p.y, p.z, 6f, false, Level.ExplosionInteraction.NONE);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 2, 1, 1, 1, 0);
        sl.sendParticles(ModParticles.SMOKE_LARGE.get(), p.x, p.y, p.z, 60, 2, 2, 2, 0.05);
        sl.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 10f, 0.7f);
        if (getOwner() instanceof ServerPlayer o)
            o.displayClientMessage(Component.translatable("msg.tycooncraft.missile.intercepted").withStyle(ChatFormatting.GRAY), false);
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 512 * 512;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("T", t);
        tag.putInt("ArcT", arcT);
        tag.putInt("ArcDur", arcDur);
        tag.putInt("Hp", hp);
        tag.putDouble("TX", tx);
        tag.putDouble("TY", ty);
        tag.putDouble("TZ", tz);
        tag.putBoolean("Dud", dud);
        tag.putBoolean("ArcSet", arcSet);
        for (var e : new Object[][]{{"P0", p0}, {"C1", c1}, {"C2", c2}, {"P3", p3}}) {
            Vec3 v = (Vec3) e[1];
            tag.putDouble(e[0] + "x", v.x);
            tag.putDouble(e[0] + "y", v.y);
            tag.putDouble(e[0] + "z", v.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        t = tag.getInt("T");
        arcT = tag.getInt("ArcT");
        arcDur = tag.getInt("ArcDur");
        hp = tag.contains("Hp") ? tag.getInt("Hp") : HP;
        tx = tag.getDouble("TX");
        ty = tag.getDouble("TY");
        tz = tag.getDouble("TZ");
        dud = tag.getBoolean("Dud");
        arcSet = tag.getBoolean("ArcSet");
        p0 = new Vec3(tag.getDouble("P0x"), tag.getDouble("P0y"), tag.getDouble("P0z"));
        c1 = new Vec3(tag.getDouble("C1x"), tag.getDouble("C1y"), tag.getDouble("C1z"));
        c2 = new Vec3(tag.getDouble("C2x"), tag.getDouble("C2y"), tag.getDouble("C2z"));
        p3 = new Vec3(tag.getDouble("P3x"), tag.getDouble("P3y"), tag.getDouble("P3z"));
    }
}
