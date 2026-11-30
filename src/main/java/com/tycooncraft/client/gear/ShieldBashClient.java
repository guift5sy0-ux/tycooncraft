package com.tycooncraft.client.gear;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.gear.PoliceShieldItem;
import com.tycooncraft.gear.ShieldBashPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 오른손에 진압용 방패: 좌클릭하면 돌진 (v0.38: Q 키는 쓰지 않음) */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class ShieldBashClient {
    @SubscribeEvent
    public static void onClick(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isAttack() || mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof PoliceShieldItem)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem().getItem())) PacketDistributor.sendToServer(new ShieldBashPayload());
    }

    private ShieldBashClient() {}
}
