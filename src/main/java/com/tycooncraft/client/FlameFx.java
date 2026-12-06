package com.tycooncraft.client;

import com.tycooncraft.network.FlamePayload;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.43.41 화염방사기 불길·소리 (클라이언트).
 * 불길은 실제로 그려진 총구 끝(1인칭 손 모델 / 3인칭 든 총)에서, 틱 사이에도 이어지게 뿜고,
 * 소리는 점화 → 끊기지 않는 분사음(따라다님) → 밸브 잠김으로 이어진다.
 */
public final class FlameFx {
    public static int emitted, fromFp, fromTp, fromServer, loopsStarted, loopsEnded;
    public static Vec3 lastOrigin;
    private static final Map<Integer, Loop> LOOPS = new HashMap<>();
    private static final Map<Integer, Long> LAST_LOCAL = new HashMap<>();

    private FlameFx() {}

    public static void onPayload(FlamePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.player != null && mc.player.getId() == p.shooter()) {
            Long t = LAST_LOCAL.get(p.shooter());   // 내가 이미 바로 그렸으면 건너뜀
            if (t != null && mc.level.getGameTime() - t <= 2) return;
        }
        Entity e = mc.level.getEntity(p.shooter());
        emit(e, p.from(), p.dir(), p.reach());
    }

    public static void local(LivingEntity p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        LAST_LOCAL.put(p.getId(), mc.level.getGameTime());
        emit(p, null, null, 9);
    }

    static void emit(Entity e, Vec3 serverFrom, Vec3 serverDir, double reach) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 look = e != null ? e.getViewVector(1f) : serverDir;
        if (look == null) return;
        Vec3 origin = null;
        boolean mine = e != null && mc.player != null && e.getId() == mc.player.getId();
        if (mine && mc.options.getCameraType().isFirstPerson() && mc.player.getVehicle() == null) {
            origin = com.tycooncraft.client.gun.GunViewModel.fpMuzzle(mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT);
            if (origin != null) fromFp++;
        }
        if (origin == null && e != null) {
            GunTpPose.Muzzle m = GunTpPose.muzzle(e.getId());
            if (m != null && m.muzzle().distanceToSqr(e.getEyePosition()) < 9) {
                origin = m.muzzle();
                fromTp++;
            }
        }
        if (origin == null) {
            if (serverFrom != null) origin = serverFrom;
            else {
                Vec3 eye = e.getEyePosition(), right = look.cross(new Vec3(0, 1, 0));
                right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
                origin = eye.add(look.scale(1.15)).add(right.scale(0.2)).add(0, -0.2, 0);
            }
            fromServer++;
        }
        if (mc.level.getFluidState(net.minecraft.core.BlockPos.containing(origin)).is(net.minecraft.tags.FluidTags.WATER)) return;
        // 총구에서 조준점(시선 앞)으로 모이는 방향 — 총구가 옆에 있어도 불길이 화면 가운데로 감
        Vec3 eye = e != null ? e.getEyePosition() : origin;
        Vec3 aim = eye.add(look.scale(Math.max(4, Math.min(reach, 10))));
        Vec3 dir = aim.subtract(origin).normalize();
        Vec3 carry = e != null ? e.getDeltaMovement().multiply(1, 0.3, 1) : Vec3.ZERO;   // 걸으며 쏘면 불길도 같이 따라옴
        var r = mc.level.random;
        int n = 13;
        for (int i = 0; i < n; i++) {
            float f = (i + r.nextFloat()) / n;   // 이번 틱 안 어느 순간에 나왔나 (0~1)
            double sp = 1.0 + r.nextDouble() * 0.2;
            double spread = 0.035 + 0.02 * f;
            Vec3 v = dir.add(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread).normalize().scale(sp).add(carry);
            Vec3 at = origin.add(v.scale(f * 0.92));
            BulletFx.FlameJet j = new BulletFx.FlameJet(mc.level, at, v);
            j.ageOff = f;
            mc.particleEngine.add(j);
        }
        // 노즐 바로 앞 하얗게 빛나는 심 (불길이 총구에 붙어 있게)
        BulletFx.FlameJet core = new BulletFx.FlameJet(mc.level, origin.add(dir.scale(0.05)), dir.scale(0.45).add(carry));
        core.ageOff = 0;
        mc.particleEngine.add(core);
        emitted++;
        lastOrigin = origin;
        if (e != null) sound(e);
    }

    static void sound(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        Loop l = LOOPS.get(e.getId());
        long now = mc.level.getGameTime();
        if (l != null && !l.isStopped() && !l.ended && now - l.ticked <= 5) {   // 소리 엔진이 못 틀었으면(채널 부족 등) 새로
            l.lastEmit = now;
            return;
        }
        Vec3 at = e.getEyePosition();
        float pitch = 0.95f + mc.level.random.nextFloat() * 0.1f;
        mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.FLAME_IGNITE.get(), SoundSource.PLAYERS, 1.3f, pitch, mc.level.random, at.x, at.y, at.z));
        l = new Loop(e, now);
        LOOPS.put(e.getId(), l);
        mc.getSoundManager().play(l);
        loopsStarted++;
    }

    public static boolean looping(int id) {
        Loop l = LOOPS.get(id);
        return l != null && !l.isStopped();
    }

    /** 쏘는 동안 이어지는 분사음: 쏜 사람을 따라다니고, 안 쏘면 0.15초 만에 줄며 잠김 소리 */
    static final class Loop extends AbstractTickableSoundInstance {
        final Entity e;
        long lastEmit, ticked;
        float level;
        boolean ended;

        Loop(Entity e, long now) {
            super(ModSounds.FLAME_LOOP.get(), SoundSource.PLAYERS, net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            this.e = e;
            this.lastEmit = now;
            this.ticked = now;
            looping = true;
            delay = 0;
            volume = 0.01f;
            pitch = 0.97f + random.nextFloat() * 0.06f;
            Vec3 p = e.getEyePosition();
            x = p.x; y = p.y; z = p.z;
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || e.isRemoved()) {
                stop();
                return;
            }
            ticked = mc.level.getGameTime();
            Vec3 p = e.getEyePosition().add(e.getViewVector(1f).scale(1.2));
            x = p.x; y = p.y; z = p.z;
            boolean on = mc.level.getGameTime() - lastEmit <= 2;
            if (on) level = Math.min(1f, level + 0.34f);   // 점화음 위로 0.15초에 걸쳐 차오름
            else {
                if (!ended) {
                    ended = true;
                    loopsEnded++;
                    mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.FLAME_END.get(), SoundSource.PLAYERS, 1.0f, 1f, mc.level.random, x, y, z));
                }
                level -= 0.3f;
                if (level <= 0) {
                    stop();
                    return;
                }
            }
            volume = Mth.clamp(level, 0.01f, 1f) * 1.5f;   // 1.5 = 약 24블록까지 들림
        }
    }
}
