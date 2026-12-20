package com.tycooncraft.gear;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * v0.43.48 부상 (플레이어만):
 * 관통탄(관통 인챈트·관통탄 파츠)에 맞으면 확률로 관통상(자연 회복 멈춤). 일반 탄은 관통상 없음 / 전기톱에 베이면 출혈.
 * v0.43.87 다리 부상(다리를 맞히거나 크게 떨어지면 절뚝거림)은 삭제 — 다리만 노려 쏘는 게 너무 유리했음
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class Injuries {
    public static int wounds, bleeds, regenBlocked;
    public static String lastInterrupt = "";

    static MobEffectInstance quiet(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
        return new MobEffectInstance(e, ticks, amp, false, false, true);   // 효과 입자 없음 (1인칭 눈앞을 가림), 아이콘만
    }

    static boolean target(LivingEntity t) {
        return t instanceof Player p && !p.isCreative() && !p.isSpectator() && p.isAlive();
    }

    /** 총알이 맞은 뒤 (dmg = 방어구 전 피해) */
    public static void onBullet(LivingEntity t, Vec3 impact, float dmg, boolean piercing) {
        if (!target(t)) return;
        Player p = (Player) t;
        if (piercing && p.getRandom().nextFloat() < Math.min(0.6f, dmg * 0.1f)) {
            var cur = p.getEffect(ModEffects.GUNSHOT_WOUND);
            p.addEffect(quiet(ModEffects.GUNSHOT_WOUND, 2400, cur == null ? 0 : Math.min(2, cur.getAmplifier() + 1)));
            wounds++;
        }
    }

    /** 전기톱에 베임: 출혈 (겹치면 단계가 오름) */
    public static void bleed(LivingEntity t, int ticks) {
        if (!target(t)) return;
        var cur = t.getEffect(ModEffects.BLEEDING);
        t.addEffect(quiet(ModEffects.BLEEDING, ticks, cur == null ? 0 : Math.min(2, cur.getAmplifier() + 1)));
        bleeds++;
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof Player p) || p.level().isClientSide || p.isCreative()) return;
        // 구급상자는 맞으면 끊김 (출혈 피해는 제외)
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof MedicalItem m && m.kind == MedicalItem.Kind.MEDKIT && e.getNewDamage() > 0
                && !e.getSource().is(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, TycoonCraft.id("bleeding")))) {
            p.stopUsingItem();
            MedicalItem.interrupted++;
            lastInterrupt = e.getSource().getMsgId();
        }
    }

    private Injuries() {}
}
