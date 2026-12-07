package com.tycooncraft.mob;

import com.tycooncraft.TycoonCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * v0.43.9: 모드 보스 하향 — 카르텔 두목(갱단 보스)과 디스트로이어(파괴수 골렘·정찰 디스트로이어).
 * v0.43.10: 플라잉 디스트로이어·그 드론은 제외 (원래대로), 바닐라 보스는 원래부터 해당 없음.
 * 체력 15% ↓ (속성 배율, 이미 있던 몹도 체력 비율 유지하며 적용),
 * 이들이 주는 피해 10% ↓ (총·로켓·폭발·근접 모두: 피해의 주인이 이들이면)
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class ModBossNerf {
    static final ResourceLocation HP_NERF = TycoonCraft.id("boss_hp_nerf");
    static final ResourceLocation GANG_HP = TycoonCraft.id("gang_hp_nerf");
    static final ResourceLocation MOB_HP = TycoonCraft.id("mob_rebal_hp");
    /** v0.43.45 플레이어 총 피해 0.72 → 0.65 에 맞춰 모드 적 몹(보스 포함) 체력·피해 ×0.9 */
    public static final float MOB_REBAL = 0.9f;
    public static int mobRebalHits;

    /** 모드 적 몹 (아군 드론 제외). 플라잉 디스트로이어는 코어 체력이라 따로 */
    public static boolean hostileMod(Entity e) {
        if (!(e instanceof net.minecraft.world.entity.monster.Monster)) return false;
        if (e instanceof com.tycooncraft.mob.carrier.MiniDrone md && md.allyClient()) return false;
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals(TycoonCraft.MODID);
    }
    /** v0.43.42: 카르텔 두목 체력 0.85 → 0.85 × 0.88 (플레이어 총알 피해 12% 하향에 맞춤) */
    public static final float HP_MULT = 0.85f * 0.88f, DMG_MULT = 0.9f, AERIAL_DMG_MULT = 0.75f * VanillaBossBuffs.BOSS_EXTRA;
    /** v0.43.18: 카르텔 보스는 피해 20% 더 하향 (0.9 × 0.8), v0.43.20: 또 20% (× 0.8) */
    public static final float CARTEL_DMG_MULT = DMG_MULT * 0.8f * 0.8f;
    public static int dmgReduced;

    public static boolean nerfed(Entity e) {
        // v0.43.10: 플라잉 디스트로이어(와 그 드론)는 제외, 바닐라 보스(위더·드래곤)도 해당 없음
        return e instanceof CartelBoss || e instanceof DestroyerGolem;   // v0.43.12: 정찰 디스트로이어는 고정 스탯이라 제외
    }

    /** 체력 배율을 붙이는 대상 (v0.43.11: 디스트로이어(골렘)는 체력을 250으로 직접 정해서 제외) */
    public static boolean hpNerfed(Entity e) {
        return e instanceof CartelBoss;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity e)) return;
        AttributeInstance mh = e.getAttribute(Attributes.MAX_HEALTH);
        rebase(e, mh);
        if (hostileMod(e) && !(e instanceof com.tycooncraft.mob.carrier.AerialDestroyer) && mh != null && !mh.hasModifier(MOB_HP)) {
            float r = e.getHealth() / e.getMaxHealth();
            mh.addPermanentModifier(new AttributeModifier(MOB_HP, MOB_REBAL - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            e.setHealth(Math.max(1f, e.getMaxHealth() * Math.min(1f, r)));
        }
        if (e instanceof GunnerEntity g && g.kind().gang() && mh != null
                && (mh.getModifier(GANG_HP) == null || Math.abs(mh.getModifier(GANG_HP).amount() - (GunnerEntity.GANG_HP - 1f)) > 1e-4)) {   // v0.43.44 갱단원 체력 하향 (이미 있던 것도 비율 유지, 배율 바뀌면 다시)
            float r = e.getHealth() / e.getMaxHealth();
            mh.removeModifier(GANG_HP);
            mh.addPermanentModifier(new AttributeModifier(GANG_HP, GunnerEntity.GANG_HP - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            e.setHealth(Math.max(1f, e.getMaxHealth() * Math.min(1f, r)));
        }
        if (!hpNerfed(e)) {   // 하향 대상이 아닌데 붙어 있으면 떼어냄 (0.43.9 의 적 드론, 0.43.11 의 디스트로이어)
            if (mh != null && mh.hasModifier(HP_NERF)) {
                float ratio = e.getHealth() / e.getMaxHealth();
                mh.removeModifier(HP_NERF);
                e.setHealth(Math.max(1f, e.getMaxHealth() * ratio));
            }
            return;
        }
        if (mh == null) return;
        var old = mh.getModifier(HP_NERF);
        if (old != null && Math.abs(old.amount() - (HP_MULT - 1f)) < 1e-4) return;
        if (old != null) {   // 예전 배율로 붙어 있던 것: 체력 비율 유지하며 바꿈
            float r = e.getHealth() / e.getMaxHealth();
            mh.removeModifier(HP_NERF);
            mh.addPermanentModifier(new AttributeModifier(HP_NERF, HP_MULT - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            e.setHealth(Math.max(1f, e.getMaxHealth() * Math.min(1f, r)));
            return;
        }
        float ratio = e.getMaxHealth() > 0 ? e.getHealth() / e.getMaxHealth() : 1f;
        mh.addPermanentModifier(new AttributeModifier(HP_NERF, HP_MULT - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        e.setHealth(Math.max(1f, e.getMaxHealth() * Math.min(1f, ratio)));
    }

    /** v0.43.42 이미 있던 디스트로이어·뮤턴트 거미: 예전 기본 체력이면 새 값으로 (체력 비율 유지) */
    static void rebase(LivingEntity e, AttributeInstance mh) {
        if (mh == null) return;
        double from = e instanceof DestroyerGolem ? DestroyerGolem.OLD_HP : e instanceof MutantSpider ? MutantSpider.OLD_HP : -1;
        double to = e instanceof DestroyerGolem ? DestroyerGolem.HP : e instanceof MutantSpider ? MutantSpider.HP : -1;
        if (from < 0 || Math.abs(mh.getBaseValue() - from) > 1e-3) return;
        float r = e.getHealth() / e.getMaxHealth();
        mh.setBaseValue(to);
        e.setHealth(Math.max(1f, e.getMaxHealth() * Math.min(1f, r)));
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        // v0.43.12: 정찰 디스트로이어의 베기는 난이도와 상관없이 고정 (v0.43.25: 8 → 10)
        if (event.getSource().getDirectEntity() instanceof com.tycooncraft.mob.carrier.ScoutDestroyer && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)) {
            event.setAmount(10f * MOB_REBAL);
            return;
        }
        Entity src = event.getSource().getEntity();
        if (src instanceof com.tycooncraft.mob.carrier.AerialDestroyer && src != event.getEntity()) {   // v0.43.21: 플라잉 디스트로이어 자체 피해(추락 폭발 등) 25% 하향
            event.setAmount(event.getAmount() * AERIAL_DMG_MULT * MOB_REBAL);
            return;
        }
        if (src instanceof com.tycooncraft.mob.carrier.MiniDrone md && !md.allyClient() && src != event.getEntity()) {   // v0.43.43 플라잉 디스트로이어의 적 드론도 보스 피해 하향
            event.setAmount(event.getAmount() * VanillaBossBuffs.BOSS_EXTRA * MOB_REBAL);
            return;
        }
        if (src != null && src != event.getEntity() && hostileMod(src)) {   // v0.43.45 모드 적 몹 전부(보스 포함) 피해 10% 하향
            event.setAmount(event.getAmount() * MOB_REBAL);
            mobRebalHits++;
        }
        if (src == null || src == event.getEntity() || !nerfed(src)) return;
        event.setAmount(event.getAmount() * (src instanceof CartelBoss ? CARTEL_DMG_MULT * VanillaBossBuffs.BOSS_EXTRA : DMG_MULT));
        dmgReduced++;
    }

    private ModBossNerf() {}
}
