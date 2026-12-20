package com.tycooncraft.client;

import net.minecraft.util.Mth;

/** v0.43.48 키프레임 도우미 (의료품 · 전기톱 동작). v0.43.87 절뚝거림 · 부목 자세는 다리 부상과 함께 삭제 */
public final class InjuryPose {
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

    private InjuryPose() {}
}
