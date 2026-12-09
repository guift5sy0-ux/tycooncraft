package com.tycooncraft.client;

import com.tycooncraft.TycoonCraft;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * v0.43.65 바닐라 엑스레이 글리치 막기 (퇴비통·돼지·중력 블록·보트+겉날개 등으로 카메라가 블록 속에 들어가는 경우).
 * 카메라 위치가 빛을 막는 꽉 찬 블록 안이면 화면 전체를 검게 덮는다. 관전자 모드는 예외.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WallVisionGuard {
    public static int frames;

    public static boolean blocked(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.player.isSpectator()) return false;
        Camera cam = mc.gameRenderer.getMainCamera();
        if (!cam.isInitialized()) return false;
        BlockPos p = BlockPos.containing(cam.getPosition());
        BlockState s = mc.level.getBlockState(p);
        return s.isSolidRender(mc.level, p);
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent e) {
        e.registerBelowAll(TycoonCraft.id("wall_vision_guard"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!blocked(mc)) return;
            frames++;
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
        });
    }

    private WallVisionGuard() {}
}
