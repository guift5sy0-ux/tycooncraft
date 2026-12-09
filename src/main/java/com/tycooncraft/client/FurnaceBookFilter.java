package com.tycooncraft.client;

import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.network.protocol.game.ServerboundRecipeBookChangeSettingsPacket;
import net.minecraft.world.inventory.RecipeBookType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * v0.43.53 화로·용광로·훈연기 레시피북은 열 때마다 "제작 가능만 보기"로 시작:
 * 지금 가진 재료로 구울 수 있는 것만 보이고 재료가 없는 빨간 칸(철·금 조각 등)은 숨김.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class FurnaceBookFilter {
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Pre event) {
        if (!(event.getScreen() instanceof AbstractFurnaceScreen<?> s)) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return;
        RecipeBookType type = s instanceof BlastFurnaceScreen ? RecipeBookType.BLAST_FURNACE : s instanceof SmokerScreen ? RecipeBookType.SMOKER : RecipeBookType.FURNACE;
        var book = mc.player.getRecipeBook();
        if (book.isFiltering(type)) return;
        book.setFiltering(type, true);
        mc.getConnection().send(new ServerboundRecipeBookChangeSettingsPacket(type, book.isOpen(type), true));   // 서버에도 저장
    }

    private FurnaceBookFilter() {}
}
