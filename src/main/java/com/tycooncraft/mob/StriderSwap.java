package com.tycooncraft.mob;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** v0.40: 네더에 자연 스폰되는 스트라이더 중 약 10%를 헬바이크 탄 헬 듀라한으로 바꿈 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class StriderSwap {
    public static final double CHANCE = 0.10;
    public static int SWAPS;

    @SubscribeEvent
    public static void onSpawn(FinalizeSpawnEvent ev) {
        if (ev.getEntity().getType() != EntityType.STRIDER || ev.getSpawnType() != MobSpawnType.NATURAL) return;
        var level = ev.getLevel();
        if (level.getRandom().nextDouble() >= CHANCE) return;   // (갓 만든 몹의 난수는 첫 값이 치우쳐 월드 난수 사용)
        var d = ModEntities.HELL_DULLAHAN.get().create(level.getLevel());
        if (d == null) return;
        ev.setSpawnCancelled(true);
        var s = ev.getEntity();
        d.moveTo(s.getX(), s.getY(), s.getZ(), s.getYRot(), 0);
        d.finalizeSpawn(level, ev.getDifficulty(), MobSpawnType.NATURAL, null);   // 바이크도 같이 만들어 태움
        level.addFreshEntity(d);
        SWAPS++;
    }

    private StriderSwap() {}
}
