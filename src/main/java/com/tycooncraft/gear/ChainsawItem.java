package com.tycooncraft.gear;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * v0.43.48 전기톱: 베면 출혈 (겹치면 단계가 오름). 우클릭을 누르고 있으면 최대 회전으로 앞을 계속 갈아냄 (0.2초마다 피해 + 출혈).
 * 나무는 도끼보다 빠르게 벰. 내구도 600.
 */
public class ChainsawItem extends Item {
    public static final float HIT_DAMAGE = 7f, GRIND_DAMAGE = 2.5f;
    public static int grindHits, swingHits;

    public ChainsawItem(Properties p) {
        super(p);
    }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, HIT_DAMAGE - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.MOVEMENT_SPEED, new AttributeModifier(TycoonCraft.id("chainsaw_weight"), -0.08, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        Injuries.bleed(target, 400);
        attacker.level().playSound(null, target.getX(), target.getY() + 1, target.getZ(), ModSounds.CHAINSAW_CUT.get(), SoundSource.PLAYERS, 1.0f, 1.1f);
        swingHits++;
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) ? 14f : state.is(BlockTags.LEAVES) ? 20f : 1f;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(BlockTags.LEAVES);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, net.minecraft.core.BlockPos pos, LivingEntity e) {
        if (!level.isClientSide && state.getDestroySpeed(level, pos) != 0f) stack.hurtAndBreak(1, e, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(p.getItemInHand(hand));
    }

    /** 누르고 있는 동안: 4틱마다 앞 1.6칸을 갈아냄 */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (level.isClientSide || (72000 - left) % 4 != 0) return;
        Vec3 look = user.getViewVector(1f);
        Vec3 c = user.getEyePosition().add(look.scale(1.3)).add(0, -0.35, 0);
        AABB box = new AABB(c, c).inflate(0.75);
        boolean hit = false;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, box, t -> t != user && t.isAlive() && !user.isPassengerOfSameVehicle(t))) {
            t.invulnerableTime = 0;
            var src = user instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(user);
            if (t.hurt(src, GRIND_DAMAGE)) {
                Injuries.bleed(t, 400);
                grindHits++;
                hit = true;
            }
        }
        if (hit) {
            stack.hurtAndBreak(1, user, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            if ((72000 - left) % 8 == 0)
                level.playSound(null, c.x, c.y, c.z, ModSounds.CHAINSAW_CUT.get(), SoundSource.PLAYERS, 1.0f, 0.95f + level.random.nextFloat() * 0.1f);
            if (level instanceof net.minecraft.server.level.ServerLevel sl)
                sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.6f, 0.02f, 0.02f), 1.2f), c.x, c.y, c.z, 8, 0.25, 0.25, 0.25, 0.05);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.tycooncraft.chainsaw").withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(Component.translatable("tooltip.tycooncraft.chainsaw2").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }
}
