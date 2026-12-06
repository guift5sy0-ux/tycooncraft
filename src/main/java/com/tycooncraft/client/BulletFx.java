package com.tycooncraft.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tycooncraft.network.TracerPayload;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 눈에 보이는 총알: 빛나는 탄 줄기가 총구에서 탄착점까지 날아가고, 총구 화염 · 스치는 소리 · 탄착 파편 */
public final class BulletFx {
    public static int spawned, flashRenders, smokeRenders, mechShots, tpShots;
    public static boolean lastDualLeft;
    private static final java.util.Map<Integer, Boolean> LAST_LEFT = new java.util.HashMap<>();

    /** 쌍권총: 이 사람이 마지막으로 쏜 게 왼손 총인가 (3인칭 슬라이드 움직임용) */
    public static boolean lastLeftOf(int id) {
        return LAST_LEFT.getOrDefault(id, false);
    }

    public static void spawn(TracerPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        // v0.43.21: 프로토 디스트로이어 개틀링 — 섬광·총알은 지금 화면의 팔 총구 끝에서 (서버 틱 위치 대신)
        var mechRider = p.shooter() >= 0 ? mc.level.getEntity(p.shooter()) : null;
        if (mechRider != null && mechRider.getVehicle() instanceof com.tycooncraft.mech.ProtoDestroyer mech) {
            float ptk = mc.getTimer().getGameTimeDeltaPartialTick(false);
            Vec3 r = mech.muzzle(true, ptk), l = mech.muzzle(false, ptk);
            Vec3 from = r.distanceToSqr(p.from()) <= l.distanceToSqr(p.from()) ? r : l;
            p = new TracerPayload(from, p.to(), p.kind(), p.impact(), p.shooter(), p.speed(), p.flash());
            mechShots++;
        } else if (p.shooter() >= 0) GunAnim.shot(p.shooter());
        boolean mine = mc.player != null && mc.player.getId() == p.shooter();
        boolean fp = mine && mc.options.getCameraType().isFirstPerson() && mc.player.getVehicle() == null;
        if (fp) {
            // 1인칭: 손에 든 총 모델은 파티클 위에 덧그려지므로, 화면상 총구 끝 바로 앞(총에 가리지 않는 곳)에서 섬광·연기·총알이 나오게
            var cam = mc.gameRenderer.getMainCamera();
            Vec3 look = new Vec3(cam.getLookVector()), up = new Vec3(cam.getUpVector()), right = look.cross(up).normalize();
            boolean left = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
            // v0.43.40 쌍권총: 서버가 왼쪽 총 쪽으로 옮겨 보낸 총구 위치로 판단 (예전엔 클라이언트에 없는 서버 값을 읽어 늘 오른쪽)
            if (mc.player.getMainHandItem().getItem() instanceof com.tycooncraft.gun.GunItem g && g.isDual()) {
                Vec3 rgt = mc.player.getViewVector(1f).cross(new Vec3(0, 1, 0));
                boolean leftGun = rgt.lengthSqr() > 1e-6 && p.from().subtract(mc.player.getEyePosition()).dot(rgt.normalize()) < 0;
                lastDualLeft = leftGun;
                if (leftGun) left = !left;
            }
            boolean scoped = com.tycooncraft.client.GunClient.isScoping();
            Vec3 fpm = scoped ? cam.getPosition().add(look.scale(1.6)).subtract(up.scale(0.12))
                    : cam.getPosition().add(look.scale(1.9)).add(right.scale(left ? -0.27 : 0.27)).subtract(up.scale(0.19));
            // v0.43: 총마다 실제 총구 끝에서 (손에 든 모델의 위치를 그대로 씀)
            Vec3 real = scoped ? null : com.tycooncraft.client.gun.GunViewModel.fpMuzzle(left);
            if (real != null) fpm = real;
            p = new TracerPayload(fpm, p.to(), p.kind(), p.impact(), p.shooter(), p.speed(), p.flash());
        }
        // v0.43.39 3인칭(다른 사람·몹, F5 의 나): 실제로 그려진 총의 총구 끝에서 섬광·연기·총알
        boolean dualLeftShot = false;
        if (mechRider instanceof net.minecraft.world.entity.LivingEntity sh && sh.getMainHandItem().getItem() instanceof com.tycooncraft.gun.GunItem dg && dg.isDual()) {
            Vec3 rgt = sh.getViewVector(1f).cross(new Vec3(0, 1, 0));   // 서버가 보낸 총구가 눈보다 왼쪽이면 왼손 총
            dualLeftShot = rgt.lengthSqr() > 1e-6 && p.from().subtract(sh.getEyePosition()).dot(rgt.normalize()) < 0;
            LAST_LEFT.put(p.shooter(), dualLeftShot);
        }
        com.tycooncraft.client.GunTpPose.Muzzle tpm = !fp && p.shooter() >= 0 && !(mechRider != null && mechRider.getVehicle() instanceof com.tycooncraft.mech.ProtoDestroyer) ? com.tycooncraft.client.GunTpPose.muzzle(p.shooter(), dualLeftShot) : null;
        if (tpm != null && tpm.muzzle().distanceToSqr(p.from()) < 9) {
            p = new TracerPayload(tpm.muzzle().add(tpm.fwd().scale(0.04)), p.to(), p.kind(), p.impact(), p.shooter(), p.speed(), p.flash());
            tpShots++;
        }
        mc.particleEngine.add(new Bullet(mc.level, p));
        Vec3 d = p.to().subtract(p.from());
        Vec3 dir = d.lengthSqr() > 1e-6 ? d.normalize() : new Vec3(0, 0, 1);
        // 총기 크기 대략: 탄속(저격 30 > 소총 22 > 권총·기관단총 16), 기관포(kind 3)는 크게
        float size = p.kind() == 3 ? 1.6f : 0.75f + (p.speed() - 16f) * 0.04f;
        if (p.flash()) {
            mc.particleEngine.add(new Flash(mc.level, p.from(), dir, p.kind(), size * (fp ? 0.85f : 1f)));
            // v0.43.35 총구에서 앞으로 튀는 불티 몇 개
            int sparks = mc.level.random.nextInt(2 + (int) (size * 2));
            for (int i = 0; i < sparks; i++)
                mc.particleEngine.add(new Spark(mc.level, p.from().add(dir.scale(0.1)), dir.scale(0.45 + 0.35 * mc.level.random.nextFloat()).add(gauss(mc.level, 0.07))));
            // 총구 연기: 앞으로 세게 뿜어진 뒤 공기에 막혀 멈추며 둥글게 퍼짐 (가까울수록 진하고 작게)
            int puffs = 3 + (int) (size * 2.5f);
            for (int i = 0; i < puffs; i++) {
                float k = i / (float) puffs;
                mc.particleEngine.add(new Smoke(mc.level, p.from().add(dir.scale(0.05 + k * 0.25 * size)), dir.scale((0.08 + 0.2 * (1 - k)) * size * (0.7 + 0.6 * mc.level.random.nextFloat()))
                        .add(gauss(mc.level, 0.015)), 0.05f * size, (0.3f + 0.35f * k) * (0.6f + 0.5f * size), 0.38f - 0.12f * k, 14 + mc.level.random.nextInt(16), 0.78f));
            }
            // 옆으로 새는 얇은 연기 (총구 제퇴기 쪽)
            Vec3 side = dir.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() > 1e-6) {
                side = side.normalize();
                for (int sgn = -1; sgn <= 1; sgn += 2)
                    mc.particleEngine.add(new Smoke(mc.level, p.from(), side.scale(0.06 * sgn * size).add(dir.scale(0.03)).add(0, 0.01, 0), 0.04f * size, 0.22f * size + 0.1f, 0.22f, 10 + mc.level.random.nextInt(8), 0.8f));
            }
            // 연사로 총열이 달아오르면 총구에서 가는 연기가 피어오름
            int heat = HEAT.merge(p.shooter(), 6, Integer::sum);
            if (heat > 24) {
                Vec3 at0 = p.from();
                for (int i = 0; i < 2; i++) {
                    double when = com.tycooncraft.client.gun.GunCues.now() + 0.12 + i * 0.22 + mc.level.random.nextFloat() * 0.1;
                    DELAYED.add(new Object[]{when, (Runnable) () -> {
                        if (mc.level == null) return;
                        mc.particleEngine.add(new Smoke(mc.level, at0.add(gauss(mc.level, 0.02)), new Vec3(0, 0.025, 0).add(gauss(mc.level, 0.004)), 0.03f, 0.22f, 0.16f, 30 + mc.level.random.nextInt(20), 0.85f));
                    }});
                }
            }
            // 큰 총(저격·대물·기관포)은 땅 가까이서 쏘면 바닥 흙먼지가 둥글게 일어남
            if (p.speed() >= 28 || p.kind() == 3) {
                var gh = mc.level.clip(new net.minecraft.world.level.ClipContext(p.from(), p.from().add(0, -1.9, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                if (gh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                    BlockState gs = mc.level.getBlockState(gh.getBlockPos());
                    int col = gs.getMapColor(mc.level, gh.getBlockPos()).col;
                    float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
                    Vec3 g0 = gh.getLocation().add(0, 0.1, 0);
                    for (int i = 0; i < 10; i++) {
                        double a = i * Math.PI * 2 / 10 + mc.level.random.nextFloat() * 0.4;
                        Vec3 v = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.12 + 0.08 * mc.level.random.nextFloat()).add(dir.x * 0.08, 0.01, dir.z * 0.08);
                        mc.particleEngine.add(new Smoke(mc.level, g0, v, 0.12f, 0.7f, 0.35f, 24 + mc.level.random.nextInt(16), 1f).color(0.55f + cr * 0.45f, 0.55f + cg * 0.45f, 0.55f + cb * 0.45f));
                    }
                }
            }
        } else {   // 소음기: 옅은 김만
            mc.particleEngine.add(new Smoke(mc.level, p.from(), dir.scale(0.03), 0.04f, 0.2f, 0.12f, 12, 0.8f));
        }
        // 탄피 배출: 사람이 든 총만 (포탑·차량·전투기 제외). v0.32: 입체 탄피, 펌프·노리쇠 총은 손으로 당길 때
        var shooter = mc.level.getEntity(p.shooter());
        if (shooter instanceof net.minecraft.world.entity.LivingEntity le && !(shooter.getVehicle() != null && !(shooter.getVehicle() instanceof net.minecraft.world.entity.LivingEntity))
                && p.kind() != 3 && !(shooter instanceof com.tycooncraft.mech.ProtoDestroyer) && !(shooter.getVehicle() instanceof com.tycooncraft.mech.ProtoDestroyer) && !(shooter instanceof com.tycooncraft.mob.DestroyerGolem)
                && mc.level.getGameTime() != lastShellTick.getOrDefault(p.shooter(), -1L)) {
            lastShellTick.put(p.shooter(), mc.level.getGameTime());
            var kind = com.tycooncraft.client.gun.GunKind.of(le.getMainHandItem());
            if (!mine) {
                // 다른 사람: 펌프·노리쇠 소리를 그 사람 손동작 시각에 맞춰
                if (kind != null) com.tycooncraft.client.gun.GunCues.schedule(p.shooter(), com.tycooncraft.client.gun.GunCues.now(), com.tycooncraft.client.gun.GunCues.afterShot(kind));
            }
            if (!fp) {   // 1인칭 내 총은 GunViewModel 이 배출구에서 직접 뱉음
                var casing = kind != null ? kind.casing : com.tycooncraft.client.gun.GunKind.Casing.PISTOL;
                float delay = kind != null ? kind.ejectDelay() : 0.02f;
                if (casing != null && delay >= 0) {
                    Vec3 right = dir.cross(new Vec3(0, 1, 0));
                    right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
                    Vec3 at = p.from().subtract(dir.scale(0.6)).add(right.scale(0.05));
                    if (tpm != null && tpm.port() != null) {   // 3인칭 총의 배출구에서 오른쪽 위로
                        at = tpm.port();
                        right = tpm.right();
                    }
                    Vec3 v = right.scale(0.1 + 0.04 * mc.level.random.nextFloat()).add(0, 0.1, 0).add(dir.scale(-0.02)).add(shooter.getDeltaMovement());
                    org.joml.Vector3f vel = new org.joml.Vector3f((float) v.x, (float) v.y, (float) v.z);
                    org.joml.Vector3f bore = new org.joml.Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
                    var ent = shooter;
                    Vec3 offset = at.subtract(shooter.position());
                    Runnable spawn = () -> {
                        if (mc.level == null) return;
                        mc.particleEngine.add(new com.tycooncraft.client.gun.CasingParticle(mc.level, ent.position().add(offset), vel, casing, bore, new org.joml.Vector3f(0, 1, 0)));
                    };
                    if (delay < 0.05f) spawn.run();
                    else DELAYED.add(new Object[]{com.tycooncraft.client.gun.GunCues.now() + delay, spawn});
                }
            }
        }
        spawned++;
    }

    private static final java.util.Map<Integer, Long> lastShellTick = new java.util.HashMap<>();
    /** 쏜 사람별 총열 열 (쏠 때마다 +6, 틱마다 -1) */
    private static final java.util.Map<Integer, Integer> HEAT = new java.util.HashMap<>();
    public static int holes, bloodDrops;
    private static final java.util.List<Object[]> DELAYED = new java.util.ArrayList<>();

    /** 늦게 나오는 탄피 (펌프·노리쇠) */
    public static void tickDelayed() {
        if (DELAYED.isEmpty()) return;
        double t = com.tycooncraft.client.gun.GunCues.now();
        for (var it = DELAYED.iterator(); it.hasNext(); ) {
            Object[] o = it.next();
            if ((double) o[0] <= t) {
                it.remove();
                ((Runnable) o[1]).run();
            }
        }
        if (lastShellTick.size() > 256) lastShellTick.clear();
    }

    /** 틱마다: 총열 식히기 */
    public static void coolBarrels() {
        if (HEAT.isEmpty()) return;
        HEAT.replaceAll((k, v) -> v - 1);
        HEAT.values().removeIf(v -> v <= 0);
    }

    static Vec3 gauss(ClientLevel l, double s) {
        return new Vec3(l.random.nextGaussian() * s, l.random.nextGaussian() * s, l.random.nextGaussian() * s);
    }

    private static final java.util.Map<String, TextureAtlasSprite> SPRITES = new java.util.HashMap<>();

    static TextureAtlasSprite fx(String name) {
        return SPRITES.computeIfAbsent(name, n -> Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas
                ? atlas.getSprite(com.tycooncraft.TycoonCraft.id(n)) : sprite());
    }

    /** 카메라를 향한 사각형 (회전·크기·색·빛) */
    static void billboard(VertexConsumer vc, Camera cam, Vec3 c, float size, float rot, TextureAtlasSprite sp, float r, float g, float b, float a, int light) {
        org.joml.Quaternionf q = new org.joml.Quaternionf(cam.rotation()).rotateZ(rot);
        Vec3 o = c.subtract(cam.getPosition());
        // 바닐라와 같은 감기 순서 (반대로 감으면 뒷면이라 잘려서 안 보임)
        org.joml.Vector3f[] v = {new org.joml.Vector3f(1, -1, 0), new org.joml.Vector3f(1, 1, 0), new org.joml.Vector3f(-1, 1, 0), new org.joml.Vector3f(-1, -1, 0)};
        float[][] uv = {{sp.getU1(), sp.getV1()}, {sp.getU1(), sp.getV0()}, {sp.getU0(), sp.getV0()}, {sp.getU0(), sp.getV1()}};
        for (int i = 0; i < 4; i++) {
            v[i].rotate(q).mul(size).add((float) o.x, (float) o.y, (float) o.z);
            vc.addVertex(v[i].x(), v[i].y(), v[i].z()).setUv(uv[i][0], uv[i][1]).setColor(r, g, b, a).setLight(light);
        }
    }

    /** 총구·탄착 연기: 처음엔 빠르게 퍼지고 점점 느려지며 커지고, 살짝 떠오르며 사라짐 (조명 영향 받음) */
    static final class Smoke extends Particle {
        final TextureAtlasSprite sp;
        final float s0, s1, a0, spin, rot0, tint;
        float r = 1, g = 1, b = 1;
        /** 연막: 밤에도 하얗게 보이도록 최소 밝기 */
        boolean bright;

        Smoke(ClientLevel level, Vec3 at, Vec3 vel, float s0, float s1, float a0, int life, float tint) {
            super(level, at.x, at.y, at.z);
            this.sp = fx("tc_smoke_" + random.nextInt(4));
            this.s0 = s0;
            this.s1 = s1;
            this.a0 = a0;
            this.tint = tint * (0.92f + random.nextFloat() * 0.16f);
            lifetime = life;
            hasPhysics = false;
            gravity = 0;
            xd = vel.x;
            yd = vel.y;
            zd = vel.z;
            spin = (random.nextFloat() - 0.5f) * 0.06f;
            rot0 = random.nextFloat() * Mth.TWO_PI;
        }

        Smoke color(float r, float g, float b) {
            this.r = r;
            this.g = g;
            this.b = b;
            return this;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            setPos(x + xd, y + yd, z + zd);   // 위치와 함께 상자도 옮겨야 화면 밖 판정(컬링)에 안 걸림
            xd *= 0.82;
            yd = yd * 0.82 + 0.0025;
            zd *= 0.82;
        }

        @Override
        public void render(VertexConsumer vc, Camera cam, float pt) {
            smokeRenders++;
            float t = Mth.clamp((age + pt) / lifetime, 0, 1);
            float size = Mth.lerp(1 - (1 - t) * (1 - t), s0, s1);
            float alpha = a0 * (t < 0.1f ? t / 0.1f : (1 - t) * (1 - t) / 0.81f);
            Vec3 c = new Vec3(Mth.lerp(pt, xo, x), Mth.lerp(pt, yo, y), Mth.lerp(pt, zo, z));
            int light = getLightColor(pt);
            if (bright) light = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;   // 연막은 언제나 하얗게
            billboard(vc, cam, c, size, rot0 + spin * (age + pt), sp, tint * r, tint * g, tint * b, alpha, light);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** 불꽃: 짧고 가는 빛줄기로 튀었다가 중력으로 떨어지며 식음 */
    static final class Spark extends Particle {
        final TextureAtlasSprite sp = fx("tc_glow");

        Spark(ClientLevel level, Vec3 at, Vec3 vel) {
            super(level, at.x, at.y, at.z);
            xd = vel.x;
            yd = vel.y;
            zd = vel.z;
            lifetime = 5 + random.nextInt(7);
            gravity = 0;
            hasPhysics = true;
        }

        @Override
        public void tick() {
            super.tick();
            yd -= 0.05;
            xd *= 0.9;
            zd *= 0.9;
            if (onGround) {   // 바닥에 닿으면 꺼짐 (속도가 계속 쌓여 긴 줄로 늘어나지 않게)
                yd = 0;
                xd *= 0.4;
                zd *= 0.4;
                if (age < lifetime - 2) age = lifetime - 2;
            }
        }

        @Override
        public void render(VertexConsumer vc, Camera cam, float pt) {
            Vec3 p = new Vec3(Mth.lerp(pt, xo, x), Mth.lerp(pt, yo, y), Mth.lerp(pt, zo, z));
            Vec3 tail = p.subtract(xd * 1.4, yd * 1.4, zd * 1.4);
            float t = Mth.clamp((age + pt) / lifetime, 0f, 1f);
            quad(vc, tail, p, cam.getPosition(), 0.018f, 1f, 0.85f - 0.4f * t, Math.max(0f, 0.45f - 0.4f * t), Math.max(0f, 1f - t * t), sp, 0.3f, 0.7f);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /**
     * v0.43 화염방사기 불길 한 덩이: 빠르게 날아가며 커지고, 색이 하얀 심 → 노랑 → 주황 → 붉은색으로 식은 뒤
     * 검은 연기가 되어 위로 오른다. 벽·바닥에 닿으면 옆으로 퍼진다. 불 단계는 항상 밝게 (스스로 빛남).
     */
    static final class FlameJet extends Particle {
        final TextureAtlasSprite fire, core = fx("tc_glow");
        final float rot0, spin, s1;
        int burn;
        float ageOff;   // v0.43.41 틱 사이에 나온 것처럼 미리 나아간 만큼 (줄기가 끊기지 않게)
        public static int made;

        FlameJet(ClientLevel level, Vec3 at, Vec3 vel) {
            super(level, at.x, at.y, at.z);
            fire = fx("tc_smoke_" + random.nextInt(4));
            xd = vel.x;
            yd = vel.y;
            zd = vel.z;
            burn = 10 + random.nextInt(4);
            lifetime = burn + 14 + random.nextInt(12);
            hasPhysics = true;
            gravity = 0;
            rot0 = random.nextFloat() * Mth.TWO_PI;
            spin = (random.nextFloat() - 0.5f) * 0.25f;
            s1 = 0.85f + random.nextFloat() * 0.45f;
            setSize(0.12f, 0.12f);
            made++;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            double vx = xd, vy = yd, vz = zd;
            move(xd, yd, zd);
            // 벽에 막히면 옆으로 번짐
            if (Math.abs(xd - vx) > 1e-4 || Math.abs(zd - vz) > 1e-4 || Math.abs(yd - vy) > 1e-4) {
                double sp = Math.sqrt(vx * vx + vy * vy + vz * vz) * 0.35;
                xd = (random.nextDouble() - 0.5) * sp + (Math.abs(xd - vx) > 1e-4 ? 0 : vx * 0.5);
                zd = (random.nextDouble() - 0.5) * sp + (Math.abs(zd - vz) > 1e-4 ? 0 : vz * 0.5);
                yd = Math.abs(yd - vy) > 1e-4 ? 0.04 : vy * 0.5;
            }
            boolean hot = age + ageOff < burn;
            double drag = hot ? 0.885 : 0.8;
            xd *= drag;
            zd *= drag;
            yd = yd * drag + (hot ? 0.006 : 0.012);
            if (hot && level.getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).is(net.minecraft.tags.FluidTags.WATER)) age = burn;
        }

        @Override
        public void render(VertexConsumer vc, Camera cam, float pt) {
            float a = age + pt + ageOff;
            Vec3 c = new Vec3(Mth.lerp(pt, xo, x), Mth.lerp(pt, yo, y), Mth.lerp(pt, zo, z));
            float rot = rot0 + spin * a;
            if (a < burn) {
                float t = a / burn;
                float size = 0.1f + (s1 - 0.1f) * (float) Math.pow(t, 0.85);   // 노즐 근처는 가늘게, 멀어질수록 퍼짐
                // 색: 하얀 노랑(0) → 주황(0.5) → 붉은(1)
                float r = 1f, g = t < 0.5f ? 0.95f - 0.5f * t / 0.5f : 0.45f - 0.3f * (t - 0.5f) / 0.5f, b = t < 0.25f ? 0.7f - 2.4f * t : 0.08f;
                float alpha = t < 0.03f ? 0.6f + 0.4f * t / 0.03f : 1f - 0.35f * t;
                // v0.43.41 날아온 길에도 한 장 더 (구슬처럼 끊겨 보이지 않고 줄기로 이어지게)
                Vec3 v = new Vec3(x - xo, y - yo, z - zo);
                if (v.lengthSqr() > 1e-4) {
                    Vec3 back = c.subtract(v.scale(0.5));
                    billboard(vc, cam, back, size * 0.8f, -rot, fire, r, g, Math.max(0f, b), 0.85f * alpha, 0xF000F0);
                }
                billboard(vc, cam, c, size * 1.3f, rot, core, r, g * 0.85f, b * 0.6f, 0.22f * alpha, 0xF000F0);   // 번짐
                billboard(vc, cam, c, size, rot, fire, r, g, Math.max(0f, b), 0.95f * alpha, 0xF000F0);
                if (t < 0.45f) billboard(vc, cam, c, size * 0.45f, -rot, core, 1f, 1f, 0.85f, (1 - t / 0.45f) * 0.9f, 0xF000F0);   // 하얀 심
            } else {
                float t = (a - burn) / (lifetime - burn);
                float size = s1 + 0.9f * t;
                float alpha = 0.55f * (1 - t) * (1 - t);
                float k = 0.16f + 0.1f * t;
                billboard(vc, cam, c, size, rot, fire, k * 1.2f, k, k, alpha, getLightColor(pt));
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    private static TextureAtlasSprite cached;

    static TextureAtlasSprite sprite() {
        // 파티클 아틀라스는 모델 아틀라스 목록(getTextureAtlas)에 없다 → 텍스처 매니저에서 직접
        if (cached == null && Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)
            cached = atlas.getSprite(ResourceLocation.withDefaultNamespace("flash"));
        return cached;
    }

    /** kind 별 색: {심 r,g,b, 테두리 r,g,b} */
    static final float[][] COLORS = {
            {1f, 0.95f, 0.75f, 1f, 0.7f, 0.25f},
            {1f, 0.85f, 0.5f, 1f, 0.4f, 0.1f},
            {0.95f, 0.8f, 1f, 0.6f, 0.2f, 1f},
            {1f, 0.8f, 0.6f, 1f, 0.25f, 0.15f},
    };

    static void quad(VertexConsumer vc, Vec3 a, Vec3 b, Vec3 cam, float w, float r, float g, float bl, float al, TextureAtlasSprite s) {
        quad(vc, a, b, cam, w, r, g, bl, al, s, 0.4f, 0.6f);
    }

    /** uvLo~uvHi: 스프라이트에서 쓸 구간 (0.4~0.6 = 가운데만, 0~1 = 전체) */
    static void quad(VertexConsumer vc, Vec3 a, Vec3 b, Vec3 cam, float w, float r, float g, float bl, float al, TextureAtlasSprite s, float uvLo, float uvHi) {
        Vec3 dir = b.subtract(a);
        Vec3 view = a.add(b).scale(0.5).subtract(cam);
        Vec3 side = dir.cross(view);
        if (side.lengthSqr() < 1e-8) side = new Vec3(0, 1, 0);
        side = side.normalize().scale(w);
        float u0 = Mth.lerp(uvLo, s.getU0(), s.getU1()), u1 = Mth.lerp(uvHi, s.getU0(), s.getU1());
        float v0 = Mth.lerp(uvLo, s.getV0(), s.getV1()), v1 = Mth.lerp(uvHi, s.getV0(), s.getV1());
        int light = 0xF000F0;
        Vec3 p1 = a.add(side).subtract(cam), p2 = a.subtract(side).subtract(cam), p3 = b.subtract(side).subtract(cam), p4 = b.add(side).subtract(cam);
        // 양면
        vc.addVertex((float) p1.x, (float) p1.y, (float) p1.z).setUv(u0, v0).setColor(r, g, bl, al * 0.6f).setLight(light);
        vc.addVertex((float) p2.x, (float) p2.y, (float) p2.z).setUv(u0, v1).setColor(r, g, bl, al * 0.6f).setLight(light);
        vc.addVertex((float) p3.x, (float) p3.y, (float) p3.z).setUv(u1, v1).setColor(r, g, bl, al).setLight(light);
        vc.addVertex((float) p4.x, (float) p4.y, (float) p4.z).setUv(u1, v0).setColor(r, g, bl, al).setLight(light);
        vc.addVertex((float) p4.x, (float) p4.y, (float) p4.z).setUv(u1, v0).setColor(r, g, bl, al).setLight(light);
        vc.addVertex((float) p3.x, (float) p3.y, (float) p3.z).setUv(u1, v1).setColor(r, g, bl, al).setLight(light);
        vc.addVertex((float) p2.x, (float) p2.y, (float) p2.z).setUv(u0, v1).setColor(r, g, bl, al * 0.6f).setLight(light);
        vc.addVertex((float) p1.x, (float) p1.y, (float) p1.z).setUv(u0, v0).setColor(r, g, bl, al * 0.6f).setLight(light);
    }

    static final class Bullet extends Particle {
        final Vec3 from, to, dir;
        final double dist, len, speed;
        final int kind, impact, shooter;
        final TextureAtlasSprite sprite = sprite();
        boolean whizzed, landed;

        Bullet(ClientLevel level, TracerPayload p) {
            super(level, p.from().x, p.from().y, p.from().z);
            from = p.from();
            to = p.to();
            Vec3 d = to.subtract(from);
            dist = d.length();
            dir = dist > 1e-6 ? d.scale(1 / dist) : new Vec3(0, 0, 1);
            speed = p.speed();
            len = p.kind() == 0 ? Math.min(1.6, speed * 0.1) : Math.min(3.2, speed * 0.22);
            kind = Mth.clamp(p.kind(), 0, 3);
            impact = p.impact();
            shooter = p.shooter();
            hasPhysics = false;
            gravity = 0;
            lifetime = (int) Math.ceil((dist + len) / speed) + 1;
            setBoundingBox(new AABB(from, to).inflate(0.5));
            Minecraft mc = Minecraft.getInstance();
            whizzed = mc.player != null && mc.player.getId() == shooter;
        }

        @Override
        public void tick() {
            xo = x;
            yo = y;
            zo = z;
            double prevH = Math.min(dist, age * speed);
            if (age++ >= lifetime) {
                remove();
                return;
            }
            double h = Math.min(dist, age * speed);
            Vec3 head = from.add(dir.scale(h));
            setPos(head.x, head.y, head.z);
            setBoundingBox(new AABB(from, to).inflate(0.5));
            // 내 머리 근처를 스치면 '휙' (쏜 사람 본인은 제외)
            if (!whizzed) {
                Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                Vec3 a = from.add(dir.scale(prevH));
                double tt = Mth.clamp(cam.subtract(a).dot(dir), 0, h - prevH);
                Vec3 close = a.add(dir.scale(tt));
                if (close.distanceTo(cam) < 3.0 && to.distanceTo(cam) > 1.5) {
                    whizzed = true;
                    level.playLocalSound(close.x, close.y, close.z, ModSounds.BULLET_WHIZ.get(), SoundSource.PLAYERS, 0.9f, 0.9f + random.nextFloat() * 0.25f, false);
                }
            }
            if (!landed && h >= dist) {
                landed = true;
                land();
            }
        }

        private void land() {
            if (impact == 2) {
                Vec3 back = dir.scale(-1);
                var hit = level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(to, to).inflate(0.8), e -> e.isPickable());
                boolean machine = hit.stream().anyMatch(e -> !(e instanceof net.minecraft.world.entity.LivingEntity) || e instanceof com.tycooncraft.mob.DestroyerGolem
                        || e instanceof com.tycooncraft.mech.ProtoDestroyer || e instanceof net.minecraft.world.entity.animal.IronGolem);
                if (machine) {
                    for (int i = 0; i < 6; i++) Minecraft.getInstance().particleEngine.add(new Spark(level, to, back.scale(0.2).add(gauss(level, 0.12)).add(0, 0.08, 0)));
                    level.playLocalSound(to.x, to.y, to.z, ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.PLAYERS, 0.6f, 1.0f + random.nextFloat() * 0.2f, false);
                } else {
                    // v0.43.35 피: 맞은 쪽으로 옅은 안개 + 총알 방향으로 뿜어져 떨어지는 핏방울
                    for (int i = 0; i < 3; i++)
                        Minecraft.getInstance().particleEngine.add(new Smoke(level, to, back.scale(0.04).add(gauss(level, 0.02)), 0.05f, 0.3f, 0.36f, 10 + random.nextInt(6), 1f)
                                .color(0.5f, 0.05f, 0.05f));
                    for (int i = 0; i < 3; i++)
                        Minecraft.getInstance().particleEngine.add(new Smoke(level, to, dir.scale(0.08 + 0.06 * i).add(gauss(level, 0.02)), 0.04f, 0.22f, 0.3f, 8 + random.nextInt(5), 1f)
                                .color(0.45f, 0.04f, 0.04f));
                    for (int i = 0; i < 6 + random.nextInt(5); i++)
                        Minecraft.getInstance().particleEngine.add(new Blood(level, to, dir.scale(0.12 + 0.12 * random.nextFloat()).add(gauss(level, 0.07)).add(0, 0.05, 0)));
                }
                return;
            }
            if (impact != 1) return;
            BlockPos bp = BlockPos.containing(to.add(dir.scale(0.05)));
            BlockState st = level.getBlockState(bp);
            if (st.isAir()) return;
            Vec3 back = dir.scale(-1);
            // v0.43.35 탄흔: 맞은 면에 구멍 자국 (20초 뒤 사라짐)
            var face = level.clip(new net.minecraft.world.level.ClipContext(to.subtract(dir.scale(0.3)), to.add(dir.scale(0.3)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (face.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && !st.is(BlockTags.LEAVES) && !st.canBeReplaced())
                Minecraft.getInstance().particleEngine.add(new Hole(level, face.getLocation(), face.getDirection(), face.getBlockPos()));
            // 파편이 튀어나오고 블록 색 흙먼지가 맞은 면에서 원뿔처럼 퍼짐
            for (int i = 0; i < 7; i++)
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, st), to.x, to.y, to.z,
                        back.x * 0.18 + random.nextGaussian() * 0.08, back.y * 0.18 + 0.12 + random.nextGaussian() * 0.06, back.z * 0.18 + random.nextGaussian() * 0.08);
            int col = st.getMapColor(level, bp).col;
            float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
            for (int i = 0; i < 4; i++)
                Minecraft.getInstance().particleEngine.add(new Smoke(level, to.add(back.scale(0.05)), back.scale(0.05 + 0.05 * i).add(gauss(level, 0.02)), 0.06f, 0.35f + 0.08f * i,
                        0.45f, 14 + random.nextInt(14), 1f).color(0.5f + cr * 0.5f, 0.5f + cg * 0.5f, 0.5f + cb * 0.5f));
            boolean metal = st.getSoundType() == SoundType.METAL || st.getSoundType() == SoundType.ANVIL || st.getSoundType() == SoundType.NETHERITE_BLOCK
                    || st.getSoundType() == SoundType.COPPER || st.getSoundType() == SoundType.CHAIN;
            boolean soft = st.is(BlockTags.DIRT) || st.is(BlockTags.SAND) || st.is(BlockTags.LEAVES) || st.is(BlockTags.WOOL) || st.is(BlockTags.LOGS) || st.is(BlockTags.PLANKS);
            if (metal || !soft)
                for (int i = 0; i < (metal ? 6 : 2); i++)
                    Minecraft.getInstance().particleEngine.add(new Spark(level, to, back.scale(0.18).add(gauss(level, 0.1)).add(0, 0.06, 0)));
            SoundEvent s = metal ? ModSounds.BULLET_IMPACT_METAL.get() : soft ? ModSounds.BULLET_IMPACT_DIRT.get() : ModSounds.BULLET_IMPACT_STONE.get();
            level.playLocalSound(to.x, to.y, to.z, s, SoundSource.PLAYERS, 0.7f, 0.9f + random.nextFloat() * 0.2f, false);
        }

        @Override
        public void render(VertexConsumer vc, Camera camera, float pt) {
            double trav = (age + pt) * speed;
            double h = Math.min(trav, dist), tl = Math.max(0, trav - len);
            if (tl >= h - 1e-3) return;
            Vec3 head = from.add(dir.scale(h)), tail = from.add(dir.scale(tl));
            Vec3 cam = camera.getPosition();
            float[] c = COLORS[kind];
            float fade = trav > dist ? (float) Math.max(0, 1 - (trav - dist) / len) : 1f;
            if (kind == 0) {   // 일반탄: 실제 총알처럼 거의 안 보이게, 옅고 가는 줄만
                quad(vc, tail, head, cam, 0.012f, 1f, 0.95f, 0.85f, 0.28f * fade, sprite);
                return;
            }
            float w = kind == 3 ? 0.05f : kind == 2 ? 0.045f : 0.03f;
            quad(vc, tail, head, cam, w * 2.2f, c[3], c[4], c[5], 0.22f * fade, sprite);   // 바깥 빛
            quad(vc, tail, head, cam, w, c[0], c[1], c[2], 0.85f * fade, sprite);          // 밝은 심
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** v0.43.35 탄흔: 맞은 면에 붙는 구멍 자국. 20초 뒤 서서히 사라지고, 너무 많으면 오래된 것부터 지움 */
    static final java.util.ArrayDeque<Hole> HOLES = new java.util.ArrayDeque<>();

    static final class Hole extends Particle {
        final TextureAtlasSprite sp = fx("tc_hole_" + random.nextInt(2));
        final Direction n;
        final BlockPos lightAt;
        final float size = 0.07f + random.nextFloat() * 0.04f, rot = random.nextFloat() * Mth.TWO_PI;
        final double off = 0.0015 + random.nextInt(4) * 0.0004;

        Hole(ClientLevel level, Vec3 at, Direction n, BlockPos bp) {
            super(level, at.x, at.y, at.z);
            this.n = n;
            this.lightAt = bp.relative(n);
            lifetime = 400;
            hasPhysics = false;
            gravity = 0;
            setBoundingBox(new AABB(at, at).inflate(0.2));
            HOLES.addLast(this);
            while (HOLES.size() > 160) HOLES.pollFirst().remove();
            holes++;
        }

        @Override
        public void tick() {
            if (age++ >= lifetime || level.getBlockState(lightAt.relative(n.getOpposite())).isAir()) {   // 블록이 부서지면 같이 사라짐
                remove();
                HOLES.remove(this);
            }
        }

        @Override
        public void render(VertexConsumer vc, Camera cam, float pt) {
            float t = (age + pt) / lifetime;
            float a = t > 0.85f ? (1 - t) / 0.15f : 1f;
            Vec3 nv = new Vec3(n.getStepX(), n.getStepY(), n.getStepZ());
            Vec3 u = Math.abs(nv.y) > 0.5 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 v = nv.cross(u).normalize();
            u = v.cross(nv).normalize();
            double cs = Math.cos(rot) * size, sn = Math.sin(rot) * size;
            Vec3 du = u.scale(cs).add(v.scale(sn)), dv = v.scale(cs).subtract(u.scale(sn));
            Vec3 c = new Vec3(x, y, z).add(nv.scale(off)).subtract(cam.getPosition());
            int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, lightAt);
            Vec3[] q = {c.subtract(du).subtract(dv), c.subtract(du).add(dv), c.add(du).add(dv), c.add(du).subtract(dv)};
            float[][] uv = {{sp.getU0(), sp.getV1()}, {sp.getU0(), sp.getV0()}, {sp.getU1(), sp.getV0()}, {sp.getU1(), sp.getV1()}};
            // 앞뒤 모두 보이게 두 번 (감기 순서 반대)
            for (int i = 0; i < 4; i++) vc.addVertex((float) q[i].x, (float) q[i].y, (float) q[i].z).setUv(uv[i][0], uv[i][1]).setColor(1f, 1f, 1f, 0.9f * a).setLight(light);
            for (int i = 3; i >= 0; i--) vc.addVertex((float) q[i].x, (float) q[i].y, (float) q[i].z).setUv(uv[i][0], uv[i][1]).setColor(1f, 1f, 1f, 0.9f * a).setLight(light);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** v0.43.35 핏방울: 뿜어져 나가 중력으로 떨어지고 바닥에 닿으면 멈췄다 사라짐 */
    static final class Blood extends Particle {
        final TextureAtlasSprite sp = fx("tc_blood");
        final float size = 0.025f + random.nextFloat() * 0.03f;

        Blood(ClientLevel level, Vec3 at, Vec3 vel) {
            super(level, at.x, at.y, at.z);
            xd = vel.x;
            yd = vel.y;
            zd = vel.z;
            lifetime = 18 + random.nextInt(14);
            gravity = 0;
            hasPhysics = true;
            bloodDrops++;
        }

        @Override
        public void tick() {
            super.tick();
            yd -= 0.035;
            xd *= 0.94;
            zd *= 0.94;
            if (onGround) {
                xd = zd = yd = 0;
            }
        }

        @Override
        public void render(VertexConsumer vc, Camera cam, float pt) {
            Vec3 p = new Vec3(Mth.lerp(pt, xo, x), Mth.lerp(pt, yo, y), Mth.lerp(pt, zo, z));
            float t = Mth.clamp((age + pt) / lifetime, 0, 1);
            billboard(vc, cam, p, size, 0, sp, 0.75f, 0.06f, 0.05f, 1f - t * t, getLightColor(pt));
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** 총구 화염: 아주 짧게(1~2틱) 번쩍 — 정면에선 갈래진 별 모양 섬광, 옆에선 충격파 마디가 있는 화염 혀 */
    static final class Flash extends Particle {
        final TextureAtlasSprite front = fx("tc_flash_" + random.nextInt(3)), side = fx("tc_flash_side_" + random.nextInt(2)), glow = fx("tc_glow"), soft = fx("tc_glow_soft");
        final Vec3 dir;
        final float size;
        final int kind;

        Flash(ClientLevel level, Vec3 at, Vec3 dir, int kind, float size) {
            super(level, at.x, at.y, at.z);
            this.dir = dir;
            this.kind = Mth.clamp(kind, 0, 3);
            this.size = size * (0.8f + random.nextFloat() * 0.4f);
            lifetime = 1 + random.nextInt(2);
            hasPhysics = false;
            gravity = 0;
            roll = random.nextFloat() * Mth.TWO_PI;
        }

        @Override
        public void tick() {
            if (age++ >= lifetime) remove();
        }

        @Override
        public void render(VertexConsumer vc, Camera camera, float pt) {
            flashRenders++;
            Vec3 c = new Vec3(x, y, z);
            float k = 1 - (age + pt) / (lifetime + 1);
            float s = size * (0.6f + 0.4f * k);
            boolean fire = kind == 1;
            float g = fire ? 0.6f : 0.85f, b = fire ? 0.35f : 0.6f;
            // 보는 각도: 정면에서 보면 별 모양이 크게, 옆에서 보면 앞으로 뻗는 화염 혀가 길게
            Vec3 toCam = camera.getPosition().subtract(c);
            float facing = toCam.lengthSqr() > 1e-6 ? (float) Math.abs(toCam.normalize().dot(dir)) : 1f;
            billboard(vc, camera, c.add(dir.scale(0.12 * s)), 0.6f * s, roll, soft, 1f, g * 0.9f, b * 0.7f, 0.28f * k, 0xF000F0);   // 주변 공기까지 번지는 빛 (가장자리 없이 부드럽게)
            billboard(vc, camera, c.add(dir.scale(0.1 * s)), (0.24f + 0.16f * facing) * s, roll, front, 1f, 1f, 1f, k, 0xF000F0);   // 갈래진 섬광
            billboard(vc, camera, c.add(dir.scale(0.06 * s)), 0.1f * s, -roll, glow, 1f, 1f, 0.95f, k, 0xF000F0);                 // 하얗게 타는 심
            float len = (0.45f + 0.35f * (1 - facing)) * s * (kind == 3 ? 1.3f : 1f);
            quad(vc, c, c.add(dir.scale(len)), camera.getPosition(), 0.13f * s, 1f, g, b, 0.95f * k, side, 0.25f, 0.75f);   // 충격파 마디가 있는 화염 혀
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** 서버에서 sendParticles 로 보내는 부드러운 연기·불꽃 (마크 기본 연기 대체) */
    public static void registerProviders(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent e) {
        e.registerSpecial(com.tycooncraft.registry.ModParticles.SMOKE.get(), (t, level, x, y, z, dx, dy, dz) ->
                new Smoke(level, new Vec3(x, y, z), new Vec3(dx, dy, dz), 0.12f, 0.55f, 0.32f, 18 + level.random.nextInt(14), 0.8f));
        e.registerSpecial(com.tycooncraft.registry.ModParticles.SMOKE_LARGE.get(), (t, level, x, y, z, dx, dy, dz) ->
                new Smoke(level, new Vec3(x, y, z), new Vec3(dx, dy, dz), 0.3f, 1.4f, 0.5f, 30 + level.random.nextInt(25), 0.35f));
        e.registerSpecial(com.tycooncraft.registry.ModParticles.SMOKE_SCREEN.get(), (t, level, x, y, z, dx, dy, dz) -> {
            Smoke s = new Smoke(level, new Vec3(x, y, z), new Vec3(dx, dy, dz), 1.3f + level.random.nextFloat() * 0.6f, 3.2f + level.random.nextFloat() * 1.2f, 0.82f, 70 + level.random.nextInt(40), 1.0f);
            s.bright = true;
            return s;
        });
        e.registerSpecial(com.tycooncraft.registry.ModParticles.SPARK.get(), (t, level, x, y, z, dx, dy, dz) ->
                new Spark(level, new Vec3(x, y, z), new Vec3(dx, dy, dz)));
        e.registerSpecial(com.tycooncraft.registry.ModParticles.FLAME_JET.get(), (t, level, x, y, z, dx, dy, dz) ->
                new FlameJet(level, new Vec3(x, y, z), new Vec3(dx, dy, dz)));
    }

    public static String debug() {
        TextureAtlasSprite a = fx("tc_smoke_0"), b = fx("tc_flash_0");
        return "spawned=" + spawned + " flashRenders=" + flashRenders + " smokeRenders=" + smokeRenders + " smokeSprite=" + a.contents().name() + " " + a.contents().width()
                + " uv=" + a.getU0() + "," + a.getV0() + "-" + a.getU1() + "," + a.getV1() + " flashSprite=" + b.contents().name() + " particles=" + Minecraft.getInstance().particleEngine.countParticles();
    }

    private BulletFx() {}
}
