package com.tycooncraft.mob.carrier;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * v0.43.29: 플라잉 디스트로이어와 싸우는 몹은 모선을 먼저 노림.
 * 근처(사거리 안)에서 정찰기·드론 같은 디스트로이어 계열을 노리던 원거리 몹(갱단·트럭·경비병·거미 등)이
 * 플라잉 디스트로이어가 보이면 표적을 플라잉 디스트로이어로 바꿈. 근접만 하는 몹은 하늘에 못 닿으니 그대로.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class AerialFocus {
    public static int switched;

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.getGameTime() % 10 != 0) return;
        for (AerialDestroyer a : l.getEntities(ModEntities.AERIAL_DESTROYER.get(), x -> x.isAlive() && !x.crashing())) {
            for (Mob m : l.getEntitiesOfClass(Mob.class, a.getBoundingBox().inflate(48, 48, 48), AerialFocus::canShootUp)) {
                LivingEntity t = m.getTarget();
                if (t == a || t == null || !t.isAlive()) continue;
                boolean destroyerFight = Destroyers.isDestroyer(t) || com.tycooncraft.devtest.ArenaSim.foes(m, a);
                if (!destroyerFight || Destroyers.isDestroyer(m) && !com.tycooncraft.devtest.ArenaSim.foes(m, a)) continue;
                double range = m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
                if (m.distanceToSqr(a) > range * range || !m.hasLineOfSight(a)) continue;
                m.setTarget(a);
                switched++;
            }
        }
    }

    /** 하늘의 모선을 칠 수 있는 원거리 몹 */
    static boolean canShootUp(Mob m) {
        return m.isAlive() && (m instanceof RangedAttackMob || m instanceof com.tycooncraft.mob.GangTruck || m instanceof com.tycooncraft.mob.MutantSpider);
    }

    private AerialFocus() {}
}
