package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 헬파이어 바이크 전용 이펙트 (직접 만든 텍스처, 바닐라 불 미사용).
 * 불길 = 검붉은 연기 층(알파) + 핏빛 심지 층(가산, 빛남), 32프레임 애니메이션을 프레임 사이 크로스페이드로 부드럽게.
 */
public final class HellFx {
    /** 검은 불꽃 테두리 → 핏빛 → 진홍 심지 (띠로 나뉜 픽셀 불길, 알파 0/255) */
    static final ResourceLocation FLAME = TycoonCraft.id("textures/entity/hellfire/flame.png");
    /** 뜨거운 부분만 은은히 번지는 가산 광채 */
    static final ResourceLocation FLAME_GLOW = TycoonCraft.id("textures/entity/hellfire/flame_glow.png");
    static final ResourceLocation SCORCH_DARK = TycoonCraft.id("textures/entity/hellfire/scorch_dark.png");
    static final ResourceLocation SCORCH_GLOW = TycoonCraft.id("textures/entity/hellfire/scorch_glow.png");
    static final ResourceLocation RING = TycoonCraft.id("textures/entity/hellfire/ring.png");
    static final ResourceLocation GLOW = TycoonCraft.id("textures/entity/hellfire/glow.png");
    static final int FRAMES = 32;
    public static int flamesDrawn;

    static VertexConsumer additive(MultiBufferSource b, ResourceLocation tex) {
        return b.getBuffer(RenderType.eyes(tex));
    }

    static VertexConsumer alpha(MultiBufferSource b, ResourceLocation tex) {
        return b.getBuffer(RenderType.entityTranslucent(tex));
    }

    /**
     * 불길 하나: base 에서 dir 쪽으로 높이 h, 폭 w. 십자로 교차한 면 2장.
     * glow: 가산 광채 세기 (밤에 번지는 붉은 빛)
     */
    public static void flame(PoseStack ps, MultiBufferSource buf, Vector3f base, Vector3f dir, float w, float h, float time, float seed, float glow, float unused) {
        flamesDrawn++;
        float ft = time * 0.75f + seed * 7.3f;
        int f0 = Math.floorMod((int) Math.floor(ft), FRAMES);
        int f1 = (f0 + 1) % FRAMES;
        float k = ft - (float) Math.floor(ft);
        Vector3f up = new Vector3f(dir).normalize();
        float twist = seed * 2.1f;
        Vector3f s1 = new Vector3f(Mth.cos(twist), 0, Mth.sin(twist));
        s1.sub(new Vector3f(up).mul(s1.dot(up)));
        if (s1.lengthSquared() < 1e-4f) s1.set(1, 0, 0);
        s1.normalize();
        Vector3f s2 = new Vector3f(up).cross(s1).normalize();
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(FLAME));
        for (Vector3f s : new Vector3f[]{s1, s2}) quad(vc, m, base, s, up, w, h, f0, 255, 255, 255, 255, false);
        if (glow > 0.01f) {
            VertexConsumer vg = additive(buf, FLAME_GLOW);
            int c0 = (int) Mth.clamp(glow * (1 - k) * 255, 0, 255), c1 = (int) Mth.clamp(glow * k * 255, 0, 255);
            for (Vector3f s : new Vector3f[]{s1, s2}) {
                quad(vg, m, base, s, up, w * 1.2f, h * 1.08f, f0, c0, c0, c0, 255, true);
                quad(vg, m, base, s, up, w * 1.2f, h * 1.08f, f1, c1, c1, c1, 255, true);
            }
        }
    }

    /** 세로 프레임 띠에서 한 프레임을 붙인 면 (양면) */
    private static void quad(VertexConsumer vc, Matrix4f m, Vector3f base, Vector3f side, Vector3f up, float w, float h, int frame, int r, int g, int b, int a, boolean both) {
        if (a <= 0 || (r | g | b) == 0) return;
        float v0 = (float) frame / FRAMES, v1 = (float) (frame + 1) / FRAMES;
        Vector3f p0 = new Vector3f(base).sub(new Vector3f(side).mul(w / 2));
        Vector3f p1 = new Vector3f(base).add(new Vector3f(side).mul(w / 2));
        Vector3f p2 = new Vector3f(p1).add(new Vector3f(up).mul(h));
        Vector3f p3 = new Vector3f(p0).add(new Vector3f(up).mul(h));
        Vector3f[] q = {p0, p1, p2, p3};
        float[][] uv = {{0, v1}, {1, v1}, {1, v0}, {0, v0}};
        for (int s = 0; s < (both ? 2 : 1); s++)
            for (int j = 0; j < 4; j++) {
                int i = s == 0 ? j : 3 - j;
                vert(vc, m, q[i], uv[i][0], uv[i][1], r, g, b, a);
            }
    }

    static void vert(VertexConsumer vc, Matrix4f m, Vector3f p, float u, float v, int r, int g, int b, int a) {
        vc.addVertex(m, p.x, p.y, p.z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** 바닥에 눕힌 사각형 (중심 c, 반지름 r) — 충격파 고리·붉은 기운 */
    public static void floor(PoseStack ps, VertexConsumer vc, Vector3f c, float r, int rr, int gg, int bb, int a) {
        Matrix4f m = ps.last().pose();
        Vector3f[] q = {new Vector3f(c.x - r, c.y, c.z - r), new Vector3f(c.x - r, c.y, c.z + r), new Vector3f(c.x + r, c.y, c.z + r), new Vector3f(c.x + r, c.y, c.z - r)};
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int s = 0; s < 2; s++)
            for (int j = 0; j < 4; j++) {
                int i = s == 0 ? j : 3 - j;
                vert(vc, m, q[i], uv[i][0], uv[i][1], rr, gg, bb, a);
            }
    }

    /** 바닥에 깔린 띠 한 마디 (a→b, 폭 w): 그을음·빛나는 균열 */
    public static void strip(PoseStack ps, VertexConsumer vc, Vector3f a, Vector3f b, float w, float u0, float u1, int r, int g, int bl, int alpha) {
        Vector3f d = new Vector3f(b).sub(a);
        Vector3f side = new Vector3f(-d.z, 0, d.x);
        if (side.lengthSquared() < 1e-6f) return;
        side.normalize().mul(w / 2);
        Matrix4f m = ps.last().pose();
        Vector3f[] q = {new Vector3f(a).sub(side), new Vector3f(a).add(side), new Vector3f(b).add(side), new Vector3f(b).sub(side)};
        float[][] uv = {{u0, 0}, {u0, 1}, {u1, 1}, {u1, 0}};
        for (int s = 0; s < 2; s++)
            for (int j = 0; j < 4; j++) {
                int i = s == 0 ? j : 3 - j;
                vert(vc, m, q[i], uv[i][0], uv[i][1], r, g, bl, alpha);
            }
    }

    // ── 파티클 ──────────────────────────────────────────────
    static TextureAtlasSprite sprite(String n) {
        return Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas
                ? atlas.getSprite(TycoonCraft.id(n)) : null;
    }

    public static void smoke(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, float size) {
        TextureAtlasSprite sp = sprite("hell_smoke_" + level.random.nextInt(4));
        if (sp != null) Minecraft.getInstance().particleEngine.add(new Smoke(level, x, y, z, dx, dy, dz, size, sp));
    }

    public static void ember(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        TextureAtlasSprite sp = sprite("hell_ember");
        if (sp != null) Minecraft.getInstance().particleEngine.add(new Ember(level, x, y, z, dx, dy, dz, sp));
    }

    /** 검붉은 그을음 연기: 피어오르며 커지고 옅어짐 */
    static final class Smoke extends TextureSheetParticle {
        final float s0, s1, spin;

        Smoke(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, float size, TextureAtlasSprite sp) {
            super(level, x, y, z);
            setSprite(sp);
            xd = dx;
            yd = dy;
            zd = dz;
            s0 = size * (0.8f + random.nextFloat() * 0.4f);
            s1 = s0 * (1.8f + random.nextFloat() * 0.6f);
            lifetime = 16 + random.nextInt(12);
            gravity = 0;
            hasPhysics = false;
            spin = (random.nextFloat() - 0.5f) * 0.08f;
            roll = oRoll = random.nextFloat() * Mth.TWO_PI;
            quadSize = s0;
        }

        @Override
        public void tick() {
            super.tick();
            xd *= 0.9;
            zd *= 0.9;
            yd = yd * 0.9 + 0.006;
            oRoll = roll;
            roll += spin;
            float t = (float) age / lifetime;
            quadSize = Mth.lerp(1 - (1 - t) * (1 - t), s0, s1);
            alpha = 0.5f * (1 - t) * (1 - t) * Math.min(1f, age / 3f);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    /** 핏빛 불씨: 흔들리며 솟아올라 식으며 꺼짐 (항상 빛남) */
    static final class Ember extends TextureSheetParticle {
        final float phase;

        Ember(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, TextureAtlasSprite sp) {
            super(level, x, y, z);
            setSprite(sp);
            xd = dx;
            yd = dy;
            zd = dz;
            lifetime = 14 + random.nextInt(16);
            gravity = -0.01f;
            hasPhysics = false;
            quadSize = 0.035f + random.nextFloat() * 0.03f;
            phase = random.nextFloat() * 6f;
        }

        @Override
        public void tick() {
            super.tick();
            xd += Mth.sin(age * 0.5f + phase) * 0.004;
            zd += Mth.cos(age * 0.45f + phase) * 0.004;
            xd *= 0.93;
            zd *= 0.93;
            float t = (float) age / lifetime;
            gCol = 0.35f * (1 - t);
            bCol = 0.25f * (1 - t);
            alpha = 1 - t * t;
        }

        @Override
        protected int getLightColor(float pt) {
            return LightTexture.FULL_BRIGHT;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    static float rnd(RandomSource r) {
        return r.nextFloat() - 0.5f;
    }

    private HellFx() {}
}
