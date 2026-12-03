package com.tycooncraft.gun;

import net.minecraft.world.item.ItemStack;

/**
 * v0.43 미니건: 좌클릭을 누르고 있으면 총열이 1초 동안 돌며 예열된 뒤 초당 20발.
 * 예열·회전·이동 감속은 클라이언트(GunInput)가 처리하고, 연사 속도는 서버가 다시 확인한다.
 */
public class MinigunItem extends GunItem {
    /** 예열에 걸리는 틱 */
    public static final int SPIN_UP = 20;

    public MinigunItem(Properties properties, GunStats stats) {
        super(properties, stats);
    }

    @Override
    public int[] modes(ItemStack stack) {
        return new int[]{AUTO};
    }
}
