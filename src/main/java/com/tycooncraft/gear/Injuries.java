package com.tycooncraft.gear;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.network.InjuryPayload;
import com.tycooncraft.registry.ModEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * v0.43.48 부상 (플레이어만):
 * 관통탄(관통 인챈트·관통탄 파츠)에 맞으면 확률로 관통상(자연 회복 멈춤). 일반 탄은 관통상 없음 / 다리 높이에 맞거나 4 이상 떨어지면 다리 부상(절뚝거림) / 전기톱에 베이면 출혈.
 * 진통제는 다리 부상을 잠시 덮어 둘 뿐이라 약효가 끝나면 남은 만큼 다시 돌아옴 (부목이 진짜 치료).
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class Injuries {
    public static int wounds, bleeds, legs, regenBlocked, legReturned;
    public static String lastInterrupt = "";
    static final String LEG_LEFT = "tycooncraft_leg_left";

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
        if (impact != null && impact.y - p.getY() < p.getBbHeight() * 0.35 && p.getRandom().nextFloat() < 0.5f) legInjury(p, 600);
    }

    /** 전기톱에 베임: 출혈 (겹치면 단계가 오름) */
    public static void bleed(LivingEntity t, int ticks) {
        if (!target(t)) return;
        var cur = t.getEffect(ModEffects.BLEEDING);
        t.addEffect(quiet(ModEffects.BLEEDING, ticks, cur == null ? 0 : Math.min(2, cur.getAmplifier() + 1)));
        bleeds++;
    }

    public static void legInjury(Player p, int ticks) {
        if (p.hasEffect(ModEffects.PAINKILLER)) {   // 진통제 중: 다친 건 기억해 뒀다가 약효가 끝나면
            p.getPersistentData().putInt(LEG_LEFT, Math.max(p.getPersistentData().getInt(LEG_LEFT), ticks));
            return;
        }
        p.addEffect(quiet(ModEffects.LEG_INJURY, ticks, 0));
        legs++;
    }

    /** 진통제를 먹을 때: 다리 부상을 덮어 둠 */
    public static void numbLeg(Player p) {
        var leg = p.getEffect(ModEffects.LEG_INJURY);
        if (leg == null) return;
        p.getPersistentData().putInt(LEG_LEFT, leg.getDuration());
        p.removeEffect(ModEffects.LEG_INJURY);
    }

    /** 부목: 덮어 둔 것까지 완전히 나음 */
    public static void splint(Player p) {
        p.removeEffect(ModEffects.LEG_INJURY);
        p.getPersistentData().remove(LEG_LEFT);
    }

    @SubscribeEvent
    public static void onExpire(MobEffectEvent.Expired e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().is(ModEffects.PAINKILLER) && e.getEntity() instanceof Player p && !p.level().isClientSide) {
            int left = p.getPersistentData().getInt(LEG_LEFT);
            p.getPersistentData().remove(LEG_LEFT);
            if (left > 0) {
                p.addEffect(quiet(ModEffects.LEG_INJURY, left, 0));
                legReturned++;
            }
        }
        if (isLeg(e.getEffectInstance())) sync(e.getEntity(), false);
    }

    static boolean isLeg(MobEffectInstance i) {
        return i != null && i.getEffect().is(ModEffects.LEG_INJURY);
    }

    @SubscribeEvent
    public static void onAdded(MobEffectEvent.Added e) {
        if (isLeg(e.getEffectInstance())) sync(e.getEntity(), true);
    }

    @SubscribeEvent
    public static void onRemoved(MobEffectEvent.Remove e) {
        if (isLeg(e.getEffectInstance())) sync(e.getEntity(), false);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof Player t && t.hasEffect(ModEffects.LEG_INJURY) && e.getEntity() instanceof ServerPlayer sp)
            PacketDistributor.sendToPlayer(sp, new InjuryPayload(t.getId(), true));
    }

    static void sync(LivingEntity e, boolean limping) {
        if (e.level().isClientSide || !(e instanceof Player)) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new InjuryPayload(e.getId(), limping));
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof Player p) || p.level().isClientSide || p.isCreative()) return;
        if (e.getSource().is(DamageTypeTags.IS_FALL) && e.getNewDamage() >= 4f) legInjury(p, 400);
        // 구급상자·부목은 맞으면 끊김 (출혈 피해는 제외)
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof MedicalItem m && (m.kind == MedicalItem.Kind.MEDKIT || m.kind == MedicalItem.Kind.SPLINT) && e.getNewDamage() > 0
                && !e.getSource().is(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, TycoonCraft.id("bleeding")))) {
            p.stopUsingItem();
            MedicalItem.interrupted++;
            lastInterrupt = e.getSource().getMsgId();
        }
    }

    private Injuries() {}
}
