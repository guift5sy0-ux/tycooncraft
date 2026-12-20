package com.tycooncraft.client;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** v0.43.48 1인칭: 의료품 쓸 때 시선, 붕대 감을 때 반대팔, 전기톱 소리 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class InjuryClientEvents {
    public static int camFrames;

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        var mc = Minecraft.getInstance();
        var pl = mc.player;
        if (pl == null || !mc.options.getCameraType().isFirstPerson() || e.getCamera().getEntity() != pl) return;
        float pt = (float) e.getPartialTick();
        float dp = MedicalClient.camPitch(pl, pt);
        if (pl.getMainHandItem().getItem() instanceof com.tycooncraft.gear.ChainsawItem) {   // 전기톱 진동이 손을 타고 올라옴
            float rev = ChainsawClient.revOf(pl, pt);
            boolean contact = rev > 0.3f && mc.hitResult != null && mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    && mc.hitResult.getLocation().distanceTo(pl.getEyePosition()) < 2.4;
            float t = (pl.tickCount + pt) / 20f;
            float a = 0.06f + 0.25f * rev + (contact ? 0.45f : 0);
            dp += a * Mth.sin(t * 81.7f);
            e.setRoll(e.getRoll() + a * 0.8f * Mth.sin(t * 57.3f + 1.3f));
        }
        if (dp != 0) {
            e.setPitch(Mth.clamp(e.getPitch() + dp, -90, 90));
            camFrames++;
        }
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (e.getHand() != InteractionHand.OFF_HAND) return;
        if (MedicalClient.renderOffArm(e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), e.getPartialTick())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        ChainsawClient.tick();
    }

    private InjuryClientEvents() {}
}
