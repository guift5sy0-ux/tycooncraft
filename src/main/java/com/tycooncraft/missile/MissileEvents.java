package com.tycooncraft.missile;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 미사일 제작 시 3% 불발 판정, 대형 폭발 진행 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class MissileEvents {
    public static int CRAFTED, DUDS;
    /** 테스트용: 불발 확률 강제 (NaN = 기본 3%) */
    public static double dudOverride = Double.NaN;

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        var s = e.getCrafting();
        if (!s.is(ModItems.MISSILE.get()) || e.getEntity().level().isClientSide) return;
        CRAFTED++;
        double p = Double.isNaN(dudOverride) ? MissileItem.DUD_CHANCE : dudOverride;
        if (e.getEntity().getRandom().nextDouble() < p) {
            s.set(ModComponents.MISSILE_DUD.get(), true);
            DUDS++;
            e.getEntity().displayClientMessage(Component.translatable("msg.tycooncraft.missile.dud_crafted").withStyle(ChatFormatting.RED), false);
        }
    }

    @SubscribeEvent
    public static void onServerStart(net.neoforged.neoforge.event.server.ServerStartedEvent e) {
        MegaBlast.warm();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        MegaBlast.tickAll(e.getServer());
    }

    private MissileEvents() {}
}
