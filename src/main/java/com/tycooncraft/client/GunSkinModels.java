package com.tycooncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * v0.43.50 총 도색: 모델 사각형의 텍스처 좌표를 item/gun/&lt;총&gt; → item/gun_skin/&lt;총&gt;_&lt;도색&gt; 스프라이트로 옮겨 그린다.
 * 같은 크기·같은 배치의 텍스처라 좌표 비율만 그대로 옮기면 됨. 파츠(조준경 등)는 원래 색 그대로.
 */
public final class GunSkinModels {
    private static final Map<BakedModel, Map<String, BakedModel>> MODELS = new IdentityHashMap<>();
    private static final Map<String, Map<BakedQuad, BakedQuad>> QUADS = new HashMap<>();
    private static final Map<String, TextureAtlasSprite> SPRITES = new HashMap<>();
    public static int remapped;

    public static void clear() {
        MODELS.clear();
        QUADS.clear();
        SPRITES.clear();
    }

    public static BakedModel apply(BakedModel m, String skin) {
        if (skin == null || skin.isEmpty() || m instanceof Skinned) return m;
        return MODELS.computeIfAbsent(m, k -> new HashMap<>()).computeIfAbsent(skin, s -> new Skinned(m, s));
    }

    private static @Nullable TextureAtlasSprite sprite(TextureAtlasSprite from, String skin) {
        ResourceLocation n = from.contents().name();
        String p = n.getPath();
        if (!n.getNamespace().equals(TycoonCraft.MODID) || !p.startsWith("item/gun/")) return null;
        String key = p.substring("item/gun/".length()) + "_" + skin;
        if (SPRITES.containsKey(key)) return SPRITES.get(key);
        ResourceLocation to = TycoonCraft.id("item/gun_skin/" + key);
        TextureAtlasSprite s = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS).getSprite(to);
        if (!s.contents().name().equals(to)) s = null;
        SPRITES.put(key, s);
        return s;
    }

    static List<BakedQuad> remap(List<BakedQuad> in, String skin) {
        if (in.isEmpty()) return in;
        Map<BakedQuad, BakedQuad> cache = QUADS.computeIfAbsent(skin, k -> new IdentityHashMap<>());
        List<BakedQuad> out = new ArrayList<>(in.size());
        for (BakedQuad q : in) out.add(cache.computeIfAbsent(q, k -> remapOne(k, skin)));
        return out;
    }

    private static BakedQuad remapOne(BakedQuad q, String skin) {
        TextureAtlasSprite from = q.getSprite();
        TextureAtlasSprite to = sprite(from, skin);
        if (to == null) return q;
        int[] v = q.getVertices().clone();
        int stride = v.length / 4;
        float du = from.getU1() - from.getU0(), dv = from.getV1() - from.getV0();
        for (int i = 0; i < 4; i++) {
            int o = i * stride + 4;   // 위치 xyz, 색, uv
            float u = Float.intBitsToFloat(v[o]), w = Float.intBitsToFloat(v[o + 1]);
            v[o] = Float.floatToRawIntBits(to.getU((u - from.getU0()) / du));
            v[o + 1] = Float.floatToRawIntBits(to.getV((w - from.getV0()) / dv));
        }
        remapped++;
        return new BakedQuad(v, q.getTintIndex(), q.getDirection(), to, q.isShade(), q.hasAmbientOcclusion());
    }

    static final class Skinned extends BakedModelWrapper<BakedModel> {
        final String skin;

        Skinned(BakedModel original, String skin) {
            super(original);
            this.skin = skin;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return remap(originalModel.getQuads(state, side, rand), skin);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
            return remap(originalModel.getQuads(state, side, rand, data, type), skin);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext ctx, PoseStack ps, boolean leftHand) {
            BakedModel r = originalModel.applyTransform(ctx, ps, leftHand);
            return r == originalModel ? this : apply(r, skin);
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            TextureAtlasSprite p = originalModel.getParticleIcon();
            TextureAtlasSprite s = sprite(p, skin);
            return s == null ? p : s;
        }
    }

    private GunSkinModels() {}
}
