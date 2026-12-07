package com.tycooncraft.registry;

import com.tycooncraft.TycoonCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 상태 효과: 섬광 (화면이 하얗게) */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, TycoonCraft.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> FLASHED = EFFECTS.register("flashed", Flashed::new);

    /** v0.26.0 추적: 암상인을 죽인 대가. 이동속도 -10%(레벨당 -2%), 재장전 +20%, 갱단 추격. 우유로 안 지워짐 */
    public static final DeferredHolder<MobEffect, MobEffect> TRACKED = EFFECTS.register("tracked", () -> new Tracked()
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, TycoonCraft.id("tracked_slow"), -0.02,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** v0.43.48 관통상: 총에 맞으면 확률로. 배고픔 자연 회복이 멈추고 공격 속도 단계마다 -5%. 붕대(한 단계)·구급상자(전부)로 치료 */
    public static final DeferredHolder<MobEffect, MobEffect> GUNSHOT_WOUND = EFFECTS.register("gunshot_wound", () -> new Uncurable(MobEffectCategory.HARMFUL, 0x5A1A1A)
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, TycoonCraft.id("gunshot_wound_slow"), -0.05,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** v0.43.48 출혈: 전기톱에 베이면. 단계마다 더 자주 피가 남 (I 3초·II 2초·III 1초마다 1). 붕대·구급상자로만 멈춤 */
    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING = EFFECTS.register("bleeding", Bleeding::new);
    /** v0.43.48 다리 부상: 다리에 맞거나 크게 떨어지면. 이동 -15%, 점프 -20%, 절뚝거림. 부목으로 낫고 진통제로 잠시 무시 */
    public static final DeferredHolder<MobEffect, MobEffect> LEG_INJURY = EFFECTS.register("leg_injury", () -> new Uncurable(MobEffectCategory.HARMFUL, 0x7A5230)
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, TycoonCraft.id("leg_injury_slow"), -0.15,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH, TycoonCraft.id("leg_injury_jump"), -0.2,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** v0.43.48 진통제: 30초 동안 3초마다 체력 1, 다리 부상 무시 */
    public static final DeferredHolder<MobEffect, MobEffect> PAINKILLER = EFFECTS.register("painkiller", Painkiller::new);

    static class Uncurable extends MobEffect {
        Uncurable(MobEffectCategory c, int color) {
            super(c, color);
        }

        @Override
        public void fillEffectCures(java.util.Set<net.neoforged.neoforge.common.EffectCure> cures, net.minecraft.world.effect.MobEffectInstance inst) {
            // 우유로 안 지워짐 (붕대·구급상자로만)
        }
    }

    static final class Bleeding extends Uncurable {
        Bleeding() {
            super(MobEffectCategory.HARMFUL, 0x9E0E0E);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            int every = amp >= 2 ? 20 : amp == 1 ? 40 : 60;
            return duration % every == 0;
        }

        @Override
        public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity e, int amp) {
            if (e.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                var type = sl.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, TycoonCraft.id("bleeding")));
                e.hurt(new net.minecraft.world.damagesource.DamageSource(type), 1f);
                var dust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.55f, 0.02f, 0.02f), 0.9f);
                for (var pl : sl.players())   // 본인 화면엔 안 보이게 (1인칭에서 눈앞을 가림)
                    if (pl != e) sl.sendParticles(pl, dust, false, e.getX(), e.getY() + e.getBbHeight() * 0.4, e.getZ(), 5, 0.2, 0.25, 0.2, 0);
            }
            return true;
        }
    }

    static final class Painkiller extends Uncurable {
        Painkiller() {
            super(MobEffectCategory.BENEFICIAL, 0xE8E0C8);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 60 == 0;
        }

        @Override
        public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity e, int amp) {
            if (!e.level().isClientSide) e.heal(1f);
            return true;
        }
    }

    static final class Tracked extends MobEffect {
        Tracked() {
            super(MobEffectCategory.HARMFUL, 0x8A1010);
        }

        @Override
        public void fillEffectCures(java.util.Set<net.neoforged.neoforge.common.EffectCure> cures, net.minecraft.world.effect.MobEffectInstance inst) {
            // 어떤 것으로도 치료되지 않음
        }
    }

    static final class Flashed extends MobEffect {
        Flashed() {
            super(MobEffectCategory.HARMFUL, 0xFFFFFF);
        }
    }

    private ModEffects() {}
}
