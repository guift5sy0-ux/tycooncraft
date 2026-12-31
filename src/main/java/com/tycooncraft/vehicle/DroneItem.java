package com.tycooncraft.vehicle;

import com.tycooncraft.network.DronePayloads;
import com.tycooncraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** 자폭 드론: 우클릭하면 앞에 띄우고 바로 드론 카메라로 조종 */
public class DroneItem extends Item {

    private final int tier;

    public DroneItem(Properties properties, int tier) {
        super(properties.stacksTo(8));
        this.tier = tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            // v0.43.88 한 번에 한 대만 조종: 화면이 드론으로 넘어가기 전에 또 눌러도 겹쳐 뜨지 않음 (돌진 중인 드론은 세지 않음)
            if (piloted(sp) != null) return InteractionResultHolder.fail(stack);
            DroneEntity drone = ModEntities.DRONE.get().create(level);
            if (drone == null) return InteractionResultHolder.fail(stack);
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            Vec3 at = player.getEyePosition().add(look.scale(1.2)).add(0, -0.3, 0);
            drone.moveTo(at.x, at.y, at.z, player.getYRot(), 0);
            drone.setOwner(player);
            drone.setTier(tier);
            if (!level.noCollision(drone, drone.getBoundingBox())) {
                drone.moveTo(player.getX(), player.getY() + 2.1, player.getZ(), player.getYRot(), 0);
            }
            level.addFreshEntity(drone);
            stack.consume(1, player);
            startPiloting(sp, drone);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static final java.util.Map<java.util.UUID, java.lang.ref.WeakReference<DroneEntity>> PILOTED = new java.util.HashMap<>();

    /** 이 플레이어가 지금 조종 중인 드론 (없으면 null) */
    @org.jetbrains.annotations.Nullable
    static DroneEntity piloted(ServerPlayer player) {
        var ref = PILOTED.get(player.getUUID());
        DroneEntity d = ref == null ? null : ref.get();
        if (d != null && !d.isRemoved() && d.isPiloted() && d.level() == player.level()) return d;
        PILOTED.remove(player.getUUID());
        return null;
    }

    public static void startPiloting(ServerPlayer player, DroneEntity drone) {
        DroneEntity old = piloted(player);
        if (old != null && old != drone) old.setPiloted(false);
        PILOTED.put(player.getUUID(), new java.lang.ref.WeakReference<>(drone));
        drone.setPiloted(true);
        drone.armSound();
        PacketDistributor.sendToPlayer(player, new DronePayloads.Pilot(drone.getId()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (tier >= 2) lines.add(Component.translatable("tooltip.tycooncraft.drone_mk2").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.tycooncraft.drone").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.tycooncraft.drone2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
