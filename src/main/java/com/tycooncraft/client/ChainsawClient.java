package com.tycooncraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.gear.ChainsawItem;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.43.48 전기톱: 두 손 자세(오른손 뒤 손잡이·왼손 위 손잡이), 엔진 떨림, 누르면 앞으로 밀어 넣고 크게 떨림,
 * 휘두르면 위에서 아래로 내려 벰. 소리는 시동(줄 당김) → 공회전 반복 → 누르면 회전이 올라감 → 내려놓으면 꺼짐.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ChainsawClient {
    public static final EnumProxy<HumanoidModel.ArmPose> CHAINSAW_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) (m, e, arm) -> pose(m, e, arm));
    public static int poseFrames, fpFrames, loopsStarted, loopsStopped;
    static final Map<Integer, Loop> LOOPS = new HashMap<>();
    /** 꺼낸(시동 건) 게임 시각, 회전 상승 정도 (사람마다) */
    static final Map<Integer, Long> HELD = new HashMap<>();
    static final Map<Integer, float[]> REV = new HashMap<>();
    public static int smokePuffs;

    public static float sinceStart(int id, float pt) {
        var mc = Minecraft.getInstance();
        Long t = HELD.get(id);
        if (t == null || mc.level == null) return 99f;
        return (mc.level.getGameTime() - t + pt) / 20f;
    }

    /** 회전 (0 공회전 ~ 1 최대): 누르면 0.2초에 걸쳐 오르고 떼면 0.35초에 내려감 */
    public static float revOf(LivingEntity e, float pt) {
        float[] r = REV.get(e.getId());
        if (r == null) return e.isUsingItem() ? 1 : 0;
        return Mth.lerp(pt, r[0], r[1]);
    }

    static float jitter(LivingEntity e, float amt) {
        float t = (e.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) * 9.1f;
        return amt * (Mth.sin(t) * 0.6f + Mth.sin(t * 2.37f) * 0.4f);
    }

    static void pose(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        ModelPart g = right ? m.rightArm : m.leftArm, s = right ? m.leftArm : m.rightArm;
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float rev = revOf(e, pt);
        float st = sinceStart(e.getId(), pt);
        float startK = st < 1.25f ? InjuryPose.kf(st, 0f, 1f, 0.95f, 1f, 1.25f, 0f) : 0;
        float pull = st < 1f ? com.tycooncraft.client.gun.ChainsawView.pull(st) : 0;
        float sprint = e.isSprinting() && rev < 0.1f ? 1 : 0;
        float j = jitter(e, 0.012f + 0.04f * rev);
        float look = Mth.clamp(m.head.xRot, -0.6f, 0.8f);
        // 뒤 손잡이(오른손): 허리 옆에서 톱 무게를 받침. 누르면 앞으로 밀고 날을 시선 쪽으로
        g.xRot = -0.42f - 0.42f * rev + look * (0.3f + 0.5f * rev) + j + 0.25f * startK + 0.25f * sprint;
        g.yRot = -0.08f * side + m.head.yRot * 0.6f;
        g.zRot = 0.05f * side;
        // 앞 손잡이(왼손): 몸 앞을 가로질러 위 손잡이를 쥠. 시동 땐 줄을 위·뒤로 홱
        float sx = -0.92f - 0.38f * rev + look * (0.3f + 0.5f * rev) + j * 1.3f + 0.2f * sprint;
        float sy = 0.58f * side + m.head.yRot * 0.6f;
        float cordX = -0.45f - 0.55f * pull, cordY = 0.25f * side, cordZ = -(0.2f + 0.95f * pull) * side;   // 바깥 위로 홱
        s.xRot = Mth.lerp(startK, sx, cordX);
        s.yRot = Mth.lerp(startK, sy, cordY);
        s.zRot = Mth.lerp(startK, 0, cordZ);
        poseFrames++;
    }

    static boolean fp(PoseStack ps, LocalPlayer pl, HumanoidArm arm, ItemStack stack, float pt, float equip, float swing) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        ps.translate(side * 0.5f, -0.55f + equip * -0.6f, -0.75f);
        boolean rev = pl.isUsingItem() && pl.getUseItem() == stack;
        float rt = rev ? Math.min(1f, (pl.getTicksUsingItem() + pt) / 5f) : 0;
        float j = jitter(pl, 0.006f + 0.014f * rt);
        ps.translate(-side * 0.1f * rt + j, 0.05f * rt + j * 0.7f, -0.16f * rt);   // 누르면 앞으로 밀어 넣음
        if (swing > 0) {   // 휘두르기: 위로 들었다가 아래로 내려 벰
            float s = Mth.sin(swing * Mth.PI);
            float chop = Mth.sin(Mth.sqrt(swing) * Mth.PI);
            ps.translate(-side * 0.15f * s, 0.12f * s - 0.1f * chop, -0.2f * chop);
            ps.mulPose(Axis.XP.rotation(0.35f * s - 0.9f * chop));
        }
        ps.mulPose(Axis.ZP.rotation(j * 3));
        fpFrames++;
        return true;
    }

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity e, InteractionHand hand, ItemStack stack) {
                return hand == InteractionHand.MAIN_HAND ? CHAINSAW_PROXY.getValue() : HumanoidModel.ArmPose.ITEM;
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer pl, HumanoidArm arm, ItemStack stack, float pt, float equip, float swing) {
                return fp(ps, pl, arm, stack, pt, equip, swing);
            }
        }, ModItems.CHAINSAW.get());
    }

    /** 매 틱: 근처에서 전기톱을 든 사람마다 엔진 소리 */
    public static void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            LOOPS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        java.util.Set<Integer> holding = new java.util.HashSet<>();
        for (Player p : mc.level.players()) {
            if (!(p.getMainHandItem().getItem() instanceof ChainsawItem) || p.distanceToSqr(mc.player) > 48 * 48) continue;
            holding.add(p.getId());
            HELD.putIfAbsent(p.getId(), now);
            float[] rv = REV.computeIfAbsent(p.getId(), k -> new float[2]);
            rv[0] = rv[1];
            rv[1] = p.isUsingItem() ? Math.min(1f, rv[1] + 0.25f) : Math.max(0f, rv[1] - 0.15f);
            // 머플러(오른쪽 앞) 배기 연기: 공회전 6틱·최대 회전 2틱마다
            boolean fpMe = p == mc.player && mc.options.getCameraType().isFirstPerson();
            if (sinceStart(p.getId(), 0) > 0.8f && now % (rv[1] > 0.5f ? (fpMe ? 6 : 3) : (fpMe ? 16 : 8)) == 0) {
                Vec3 fwd = Vec3.directionFromRotation(0, p.getYRot()), rt = new Vec3(-fwd.z, 0, fwd.x);
                boolean me = p == mc.player && mc.options.getCameraType().isFirstPerson();
                Vec3 at = me ? p.getEyePosition().add(p.getViewVector(1f).scale(1.1)).add(rt.scale(0.5)).add(0, -0.5, 0)   // 1인칭: 화면 오른쪽 아래 톱 옆
                        : p.position().add(0, 0.75, 0).add(fwd.scale(0.55)).add(rt.scale(0.38));
                mc.level.addParticle(me ? net.minecraft.core.particles.ParticleTypes.WHITE_SMOKE : net.minecraft.core.particles.ParticleTypes.SMOKE, at.x, at.y, at.z, rt.x * 0.03, 0.03 + 0.03 * rv[1], rt.z * 0.03);
                smokePuffs++;
            }
            Loop l = LOOPS.get(p.getId());
            if (l == null || l.isStopped() || now - l.lastTick > 10) {   // 소리 엔진이 못 틀었으면 다시
                if (l != null) l.kill();
                if (HELD.get(p.getId()) == now) mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.CHAINSAW_START.get(), SoundSource.PLAYERS, 0.9f, 1f, mc.level.random, p.getX(), p.getY() + 1, p.getZ()));
                l = new Loop(p);
                LOOPS.put(p.getId(), l);
                mc.getSoundManager().play(l);
                loopsStarted++;
            }
        }
        LOOPS.values().removeIf(Loop::isStopped);
        HELD.keySet().retainAll(holding);
        REV.keySet().retainAll(holding);
    }

    public static boolean running(int id) {
        Loop l = LOOPS.get(id);
        return l != null && !l.isStopped();
    }

    static final class Loop extends AbstractTickableSoundInstance {
        final Player p;
        int age;
        float rev;
        long lastTick = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();

        void kill() {
            stop();
        }

        Loop(Player p) {
            super(ModSounds.CHAINSAW_RUN.get(), SoundSource.PLAYERS, net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            this.p = p;
            looping = true;
            delay = 0;
            volume = 0.01f;
            x = p.getX(); y = p.getY() + 1; z = p.getZ();
        }

        @Override
        public void tick() {
            age++;
            if (Minecraft.getInstance().level != null) lastTick = Minecraft.getInstance().level.getGameTime();
            if (p.isRemoved() || !(p.getMainHandItem().getItem() instanceof ChainsawItem)) {
                var mc = Minecraft.getInstance();
                if (mc.level != null) mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.CHAINSAW_STOP.get(), SoundSource.PLAYERS, 0.8f, 1f, mc.level.random, x, y, z));
                loopsStopped++;
                stop();
                return;
            }
            x = p.getX(); y = p.getY() + 1; z = p.getZ();
            rev = Mth.lerp(0.25f, rev, p.isUsingItem() ? 1f : 0f);
            float in = Mth.clamp((age - 14) / 6f, 0, 1);   // 시동음이 끝날 무렵부터
            volume = in * (0.45f + 0.75f * rev);
            pitch = 1f + 0.7f * rev;
        }
    }

    private ChainsawClient() {}
}
