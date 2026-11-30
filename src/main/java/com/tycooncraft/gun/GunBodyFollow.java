package com.tycooncraft.gun;

import com.tycooncraft.TycoonCraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * v0.38.1 총을 든 사람은 몸통이 늘 시선 방향을 봄 (마크 기본은 몸이 머리를 늦게 따라와서
 * 3인칭에서 팔·총과 시선이 따로 놀았음). 탈것에 탄 동안은 탈것이 정함.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class GunBodyFollow {
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.isPassenger() || !(p.getMainHandItem().getItem() instanceof GunItem)) return;
        p.yBodyRot = p.yHeadRot;
        p.yBodyRotO = p.yHeadRotO;
    }

    private GunBodyFollow() {}
}
