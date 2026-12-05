package com.tycooncraft.client;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.gun.GunItem;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** 클라이언트 전용 게임 이벤트: 저격총 조준 줌, 스코프 중 손 숨기기 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class ClientGameEvents {

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        // v0.38 우클릭 조준: 스코프 총은 확대, 나머지는 살짝 당겨 보기 (도트사이트는 조금 더)
        if (player == net.minecraft.client.Minecraft.getInstance().player && com.tycooncraft.client.gun.GunInput.aiming
                && player.getMainHandItem().getItem() instanceof GunItem gun) {
            var st = player.getMainHandItem();
            float t = com.tycooncraft.client.gun.GunInput.adsT;
            float target = gun.isScoped(st) ? (st.is(com.tycooncraft.registry.ModItems.VSS.get()) ? 0.28f : st.is(com.tycooncraft.registry.ModItems.DMR.get()) ? 0.4f : 0.2f)
                    : com.tycooncraft.gun.GunParts.has(st, com.tycooncraft.gun.GunPart.HOLO_SIGHT) ? 0.6f   // v0.43.19 홀로그램: 레드닷보다 더 당김
                    : com.tycooncraft.gun.GunParts.has(st, com.tycooncraft.gun.GunPart.RED_DOT) ? 0.72f : 0.82f;
            if (gun.isScoped(st) && t < 0.6f) target = 0.85f;
            event.setNewFovModifier(event.getFovModifier() * (1f - t) + target * t);
        }
    }

    /** 스코프로 볼 때는 손에 든 총을 숨김 */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (GunClient.isScoping()) event.setCanceled(true);
    }

    /**
     * 스코프 조준 중 마우스 감도를 줌 배율만큼 낮춤.
     * 마크 실제 감도 = (설정값*0.6+0.2)^3 → 원하는 배율이 되도록 설정값을 역산
     */
    @SubscribeEvent
    public static void onTurn(CalculatePlayerTurnEvent event) {
        if (!GunClient.isScoping()) return;
        double s = event.getMouseSensitivity();
        double eff = Math.pow(s * 0.6 + 0.2, 3) * SCOPE_SENS;
        double scaled = (Math.cbrt(eff) - 0.2) / 0.6;
        event.setMouseSensitivity(Math.max(-0.33, scaled));
        event.setCinematicCameraEnabled(false);
    }

    private static final double SCOPE_SENS = 0.22;

    private ClientGameEvents() {}

    /** 서버에서 레시피를 받으면 가격표도 같은 규칙으로 계산 (툴팁 기준가) */
    @SubscribeEvent
    public static void onRecipes(net.neoforged.neoforge.client.event.RecipesUpdatedEvent event) {
        var conn = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (conn != null) com.tycooncraft.economy.PriceTable.compute(event.getRecipeManager(), conn.registryAccess());
    }
}
