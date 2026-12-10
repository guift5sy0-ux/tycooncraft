package com.tycooncraft.client.vehicle;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/**
 * v0.43.76 차 반사 셰이더 (tycooncraft:car_paint): 보는 각도에 따라 하늘 · 지평선 · 땅 · 구름 · 해가 실제로 비쳐 움직인다.
 * 재질은 텍스처 알파 코드 (tools/meshbody.py CODE). 셰이더팩(Iris/Oculus)이 있거나 셰이더를 못 읽으면 바닐라 렌더 타입으로 그린다.
 */
public final class CarShaders {
    private static ShaderInstance paint;
    private static boolean failed;
    public static int frames;            // 자동 검사: 셰이더로 그린 횟수
    private static final boolean SHADERPACK_MOD = net.neoforged.fml.ModList.get() != null
            && (net.neoforged.fml.ModList.get().isLoaded("oculus") || net.neoforged.fml.ModList.get().isLoaded("iris"));

    public static void register(RegisterShadersEvent e) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), TycoonCraft.id("car_paint"), DefaultVertexFormat.NEW_ENTITY), s -> paint = s);
        } catch (IOException ex) {
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("car_paint shader failed to load, cars use vanilla rendering", ex);
        }
    }

    public static boolean active() {
        return paint != null && !failed && !SHADERPACK_MOD;
    }

    /** 차체 · 바퀴 버퍼: 반사 셰이더가 되면 그것, 아니면 바닐라 반투명 */
    public static VertexConsumer buffer(MultiBufferSource buffers) {
        return active() ? buffers.getBuffer(Types.PAINT) : VehicleModels.buffer(buffers);
    }

    /** 그릴 때마다 (렌더 타입이 셰이더를 꺼낼 때) 하늘 · 해 · 땅 색을 지금 상태로 맞춤 */
    private static ShaderInstance shader() {
        ShaderInstance s = paint;
        if (s == null) return null;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level != null) {
            float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
            Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 zen = level.getSkyColor(cam, pt);
            float[] fog = RenderSystem.getShaderFogColor();
            float rain = level.getRainLevel(pt);
            float th = level.getTimeOfDay(pt) * Mth.TWO_PI;
            float sx = -Mth.sin(th), sy = Mth.cos(th);
            float dark = level.getSkyDarken(pt);                 // 0.2 (밤) .. 1 (낮)
            float power;
            if (sy >= 0) {
                power = (1 - rain * 0.85f) * Mth.clamp((sy + 0.05f) / 0.2f, 0f, 1f);
            } else {                                              // 밤: 달 (해 반대편), 약하게
                sx = -sx;
                sy = -sy;
                power = 0.12f * (1 - rain);
            }
            // 땅 색: 차 아래 블록 지도색 × 밝기
            int mapCol = 0x5A6B3C;
            try {
                BlockPos below = BlockPos.containing(cam.x, cam.y - 2, cam.z);
                for (int i = 0; i < 4 && level.getBlockState(below).isAir(); i++) below = below.below();
                mapCol = level.getBlockState(below).getMapColor(level, below).col;
            } catch (Exception ignored) {
            }
            float gr = ((mapCol >> 16) & 255) / 255f, gg = ((mapCol >> 8) & 255) / 255f, gb = (mapCol & 255) / 255f;
            float gl = dark * 0.55f;
            set(s, "SkyZenith", (float) zen.x, (float) zen.y, (float) zen.z);
            set(s, "SkyHorizon", fog[0], fog[1], fog[2]);
            set(s, "GroundColor", (gr * 0.5f + 0.12f) * gl, (gg * 0.5f + 0.12f) * gl, (gb * 0.5f + 0.12f) * gl);
            set(s, "SunDir", sx, sy, 0f);
            s.safeGetUniform("SunPower").set(power);
            float t = (level.getGameTime() % 240000L + pt) / 2400f;
            s.safeGetUniform("CloudShift").set(t * 0.9f, t * 0.35f);
        }
        frames++;
        return s;
    }

    private static void set(ShaderInstance s, String n, float x, float y, float z) {
        s.safeGetUniform(n).set(x, y, z);
    }

    /** RenderType 의 보호된 상태 조각을 쓰려고 상속만 함 */
    private static final class Types extends RenderType {
        static final RenderType PAINT = create("tycooncraft_car_paint", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true,
                CompositeState.builder()
                        .setShaderState(new ShaderStateShard(CarShaders::shader))
                        .setTextureState(new TextureStateShard(TextureAtlas.LOCATION_BLOCKS, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(true));

        private Types(String n, VertexFormat f, VertexFormat.Mode m, int b, boolean c, boolean s, Runnable a, Runnable z) {
            super(n, f, m, b, c, s, a, z);
        }
    }

    private CarShaders() {}
}
