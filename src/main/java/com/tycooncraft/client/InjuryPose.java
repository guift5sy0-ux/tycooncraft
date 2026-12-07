package com.tycooncraft.client;

import com.tycooncraft.gear.MedicalItem;
import com.tycooncraft.network.InjuryPayload;
import com.tycooncraft.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;

/**
 * v0.43.48 몸 전체 동작 (HumanoidModel.setupAnim 끝에서):
 * - 다리 부상 절뚝거림: 다친 오른다리는 무릎을 못 굽혀 뻣뻣하게 바깥으로 돌려 내딛고, 그 다리에 체중이 실리는 순간
 *   몸이 그쪽으로 기울며 왼팔을 벌려 균형을 잡음. 성한 다리는 짧고 빠르게.
 * - 부목 대기: 쪼그려 앉아 다친 다리를 앞으로 뻗고 고개를 숙여 정강이를 봄 (팔은 MedicalClient 가 움직임)
 */
public final class InjuryPose {
    static final Set<Integer> LIMPING = new HashSet<>();
    public static int limpFrames, splintFrames;

    public static void onPayload(InjuryPayload p) {
        if (p.limping()) LIMPING.add(p.entity());
        else LIMPING.remove(p.entity());
    }

    public static boolean limping(LivingEntity e) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && e.getId() == mc.player.getId()) return mc.player.hasEffect(ModEffects.LEG_INJURY);
        return LIMPING.contains(e.getId());
    }

    /** 키프레임: {시각, 값, 시각, 값, ...} 사이를 부드럽게 */
    public static float kf(float t, float... tv) {
        if (t <= tv[0]) return tv[1];
        for (int i = 2; i < tv.length; i += 2) {
            if (t <= tv[i]) {
                float u = (t - tv[i - 2]) / Math.max(1e-4f, tv[i] - tv[i - 2]);
                u = u * u * (3 - 2 * u);
                return Mth.lerp(u, tv[i - 1], tv[i + 1]);
            }
        }
        return tv[tv.length - 1];
    }

    public static void apply(HumanoidModel<?> m, LivingEntity e, float limbSwing, float limbAmount) {
        if (!(e instanceof Player)) return;
        if (e.isUsingItem() && e.getUseItem().getItem() instanceof MedicalItem mi && mi.kind == MedicalItem.Kind.SPLINT) {
            splint(m, e);
            return;
        }
        if (!limping(e) || e.isPassenger() || e.isFallFlying() || e.isSwimming()) return;
        float a = Mth.clamp(limbAmount * 1.8f, 0, 1);
        if (a < 0.02f) return;
        float ph = limbSwing * 0.6662f;
        float stance = Math.max(0, Mth.sin(ph));            // 다친 다리에 체중이 실린 정도
        m.rightLeg.xRot *= 0.32f;                             // 무릎을 못 굽혀 보폭이 짧고 뻣뻣함
        m.rightLeg.zRot = 0.07f + 0.1f * Math.max(0, -Mth.sin(ph)) * a;   // 발을 들 땐 바깥으로 휘둘러 내딛음
        m.leftLeg.xRot *= 1.1f;
        m.body.zRot = -0.13f * stance * a;                   // 다친 쪽으로 몸이 내려앉음
        m.head.zRot = 0.06f * stance * a;
        m.body.xRot = 0.08f * a;                              // 약간 앞으로 숙임
        m.leftArm.zRot = -0.12f - 0.22f * stance * a;        // 균형 잡으려고 팔을 벌림
        m.leftArm.xRot *= 0.6f;
        m.rightArm.zRot += 0.05f * stance * a;
        limpFrames++;
    }

    static void splint(HumanoidModel<?> m, LivingEntity e) {
        float t = e.getTicksUsingItem() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float p = t / MedicalItem.Kind.SPLINT.ticks;
        float down = kf(p, 0f, 0f, 0.15f, 1f, 0.9f, 1f, 1f, 0f);   // 쪼그려 앉았다가 마지막에 일어섬
        // 바닐라 웅크리기와 같은 몸 접힘 + 더 깊게
        m.body.xRot = 0.6f * down;
        m.body.y = 3.4f * down;
        m.head.y = 4.4f * down;
        m.head.xRot = Mth.lerp(down, m.head.xRot, 0.75f);          // 정강이를 내려다봄
        m.rightArm.y = 5.4f * down + 2f * (1 - down);
        m.leftArm.y = 5.4f * down + 2f * (1 - down);
        m.rightLeg.z = 4.2f * down + 0.1f;
        m.leftLeg.z = 4.2f * down + 0.1f;
        m.rightLeg.y = 12.2f * down + 12f * (1 - down);
        m.leftLeg.y = 12.2f * down + 12f * (1 - down);
        m.rightLeg.xRot = -0.95f * down;                            // 다친 다리를 앞으로 뻗음
        m.rightLeg.zRot = 0;
        m.leftLeg.xRot = 0.45f * down;
        splintFrames++;
    }

    private InjuryPose() {}
}
