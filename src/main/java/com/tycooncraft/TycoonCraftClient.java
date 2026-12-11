package com.tycooncraft;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** v0.43.85 클라이언트 진입점: 클라이언트 설정 등록 + 모드 목록의 '설정' 버튼 */
@Mod(value = TycoonCraft.MODID, dist = Dist.CLIENT)
public class TycoonCraftClient {
    public TycoonCraftClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, com.tycooncraft.client.ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
