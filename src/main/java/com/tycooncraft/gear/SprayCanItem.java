package com.tycooncraft.gear;

import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * v0.43.50 총 도색 스프레이: 스프레이를 한 손, 총을 다른 손에 들고 우클릭을 누르고 있으면(1.5초) 칠해짐.
 * 제거제는 도색을 벗겨 원래 색으로. 도색은 겉모습만 바꿈 (성능 그대로).
 */
public class SprayCanItem extends Item {
    public static final String[] SKINS = {"desert", "woodland", "arctic", "crimson", "gold", "carbon"};
    public static final int TICKS = 30;
    public static int painted;

    /** 도색 id, "" = 제거제 */
    public final String skin;

    public SprayCanItem(Properties p, String skin) {
        super(p);
        this.skin = skin;
    }

    public static String skinOf(ItemStack gun) {
        return gun.getOrDefault(ModComponents.GUN_SKIN.get(), "");
    }

    static ItemStack target(LivingEntity e, InteractionHand sprayHand) {
        ItemStack o = e.getItemInHand(sprayHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        return o.getItem() instanceof GunItem ? o : ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack can = p.getItemInHand(hand);
        ItemStack gun = target(p, hand);
        if (gun.isEmpty()) {
            if (!level.isClientSide) p.displayClientMessage(Component.translatable("msg.tycooncraft.spray.no_gun"), true);
            return InteractionResultHolder.fail(can);
        }
        if (skinOf(gun).equals(skin)) {
            if (!level.isClientSide) p.displayClientMessage(Component.translatable(skin.isEmpty() ? "msg.tycooncraft.spray.bare" : "msg.tycooncraft.spray.same"), true);
            return InteractionResultHolder.fail(can);
        }
        p.startUsingItem(hand);
        if (!level.isClientSide) level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SPRAY.get(), SoundSource.PLAYERS, 0.8f, skin.isEmpty() ? 1.15f : 1f);
        return InteractionResultHolder.consume(can);
    }

    @Override
    public void onUseTick(Level level, LivingEntity e, ItemStack can, int left) {
        if (!(level instanceof ServerLevel sl) || e.getUsedItemHand() == null) return;
        ItemStack gun = target(e, e.getUsedItemHand());
        if (gun.isEmpty()) { e.stopUsingItem(); return; }
        if (left % 2 == 0) {   // 노즐에서 총 쪽으로 뿜는 안개
            Vec3 look = e.getLookAngle();
            Vec3 at = e.getEyePosition().add(look.scale(0.6)).add(0, -0.35, 0);
            int c = color(skin);
            var dust = new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 0.7f);
            sl.sendParticles(dust, at.x, at.y, at.z, 3, 0.12, 0.08, 0.12, 0.0);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack can, Level level, LivingEntity e) {
        if (level.isClientSide || e.getUsedItemHand() == null) return can;
        ItemStack gun = target(e, e.getUsedItemHand());
        if (gun.isEmpty()) return can;
        if (skin.isEmpty()) gun.remove(ModComponents.GUN_SKIN.get());
        else gun.set(ModComponents.GUN_SKIN.get(), skin);
        painted++;
        level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.SPRAY_DONE.get(), SoundSource.PLAYERS, 0.7f, 1f);
        if (e instanceof Player p) {
            p.displayClientMessage(Component.translatable(skin.isEmpty() ? "msg.tycooncraft.spray.removed" : "msg.tycooncraft.spray.done",
                    gun.getHoverName(), Component.translatable("skin.tycooncraft." + (skin.isEmpty() ? "none" : skin))), true);
            if (!p.getAbilities().instabuild) can.shrink(1);
        }
        return can;
    }

    public static int color(String skin) {
        return switch (skin) {
            case "desert" -> 0xBEA474;
            case "woodland" -> 0x58663E;
            case "arctic" -> 0xD6DCE2;
            case "crimson" -> 0x9C1A20;
            case "gold" -> 0xDEAC3A;
            case "carbon" -> 0x2E2F34;
            default -> 0xE6E6E2;
        };
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(skin.isEmpty() ? "tooltip.tycooncraft.spray_remover" : "tooltip.tycooncraft.spray").withStyle(ChatFormatting.GRAY));
    }
}
