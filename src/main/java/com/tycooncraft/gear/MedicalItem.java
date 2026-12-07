package com.tycooncraft.gear;

import com.tycooncraft.registry.ModEffects;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * v0.43.48 의료품. 쓰는 동안 느려지고(바닐라 사용 감속), 다 쓰면 효과.
 * 붕대 2초: 출혈 멈춤, 관통상 한 단계 + 체력 2 / 구급상자 5초: 출혈·관통상 치료 + 체력 10 (맞으면 끊김) /
 * 진통제 1.2초: 30초 회복 + 다리 부상을 잠시 덮음 (재사용 30초) / 부목 3.5초: 다리 부상 치료 (맞으면 끊김)
 */
public class MedicalItem extends Item {
    public enum Kind {
        BANDAGE(40), MEDKIT(100), PAINKILLER(24), SPLINT(70);

        public final int ticks;

        Kind(int ticks) {
            this.ticks = ticks;
        }
    }

    public final Kind kind;
    public static int used, interrupted;

    public MedicalItem(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return kind.ticks;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;   // 손 동작은 MedicalClient 가 직접 그림
    }

    public boolean needed(LivingEntity p) {
        boolean hurt = p.getHealth() < p.getMaxHealth();
        return switch (kind) {
            case BANDAGE -> hurt || p.hasEffect(ModEffects.BLEEDING) || p.hasEffect(ModEffects.GUNSHOT_WOUND);
            case MEDKIT -> hurt || p.hasEffect(ModEffects.BLEEDING) || p.hasEffect(ModEffects.GUNSHOT_WOUND);
            case PAINKILLER -> true;
            case SPLINT -> p.hasEffect(ModEffects.LEG_INJURY) || p.getPersistentData().getInt(Injuries.LEG_LEFT) > 0;
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!needed(p)) {
            if (!level.isClientSide) p.displayClientMessage(Component.translatable("message.tycooncraft.med_not_needed"), true);
            return InteractionResultHolder.fail(s);
        }
        p.startUsingItem(hand);
        if (!level.isClientSide) {
            var snd = switch (kind) {
                case BANDAGE -> ModSounds.MED_BANDAGE;
                case MEDKIT -> ModSounds.MED_KIT;
                case PAINKILLER -> ModSounds.MED_PILLS;
                case SPLINT -> ModSounds.MED_SPLINT;
            };
            level.playSound(null, p.getX(), p.getY(), p.getZ(), snd.get(), SoundSource.PLAYERS, 0.9f, 0.95f + level.random.nextFloat() * 0.1f);
        }
        return InteractionResultHolder.consume(s);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity e, int left) {
        // 중간에 놓으면 아무 효과 없음 (아이템도 그대로)
        if (!level.isClientSide) level.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.4f, 1.3f);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (level.isClientSide) return stack;
        apply(e);
        used++;
        if (!(e instanceof Player p && p.getAbilities().instabuild)) stack.shrink(1);
        if (kind == Kind.PAINKILLER && e instanceof Player p) p.getCooldowns().addCooldown(this, 600);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.6f, 0.8f);
        return stack;
    }

    public void apply(LivingEntity e) {
        switch (kind) {
            case BANDAGE -> {
                e.removeEffect(ModEffects.BLEEDING);
                var w = e.getEffect(ModEffects.GUNSHOT_WOUND);
                if (w != null) {
                    e.removeEffect(ModEffects.GUNSHOT_WOUND);
                    if (w.getAmplifier() > 0) e.addEffect(Injuries.quiet(ModEffects.GUNSHOT_WOUND, w.getDuration(), w.getAmplifier() - 1));
                }
                e.heal(2f);
            }
            case MEDKIT -> {
                e.removeEffect(ModEffects.BLEEDING);
                e.removeEffect(ModEffects.GUNSHOT_WOUND);
                e.heal(10f);
            }
            case PAINKILLER -> {
                if (e instanceof Player p) Injuries.numbLeg(p);
                e.addEffect(Injuries.quiet(ModEffects.PAINKILLER, 600, 0));
            }
            case SPLINT -> {
                if (e instanceof Player p) Injuries.splint(p);
                else e.removeEffect(ModEffects.LEG_INJURY);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.tycooncraft." + kind.name().toLowerCase(java.util.Locale.ROOT)).withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
