package com.tycooncraft.client.missile;

import com.tycooncraft.missile.LaunchPayload;
import com.tycooncraft.missile.MissileItem;
import com.tycooncraft.missile.MissileLauncherBlockEntity;
import com.tycooncraft.missile.MissileLauncherMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

/** 발사대 화면: 미사일·레드스톤 칸 + 목표 X/Z 입력 + 거리·준비 상태 + [발사] */
public class MissileLauncherScreen extends AbstractContainerScreen<MissileLauncherMenu> {
    private static final int BG = 0xFF3A3D42, PANEL = 0xFF23262B, LCD = 0xFF0E1A12, GREEN = 0xFF5CFF8C, RED = 0xFFFF5A4A, AMBER = 0xFFFFC24A, DIM = 0xFF8A9096;
    private EditBox xBox, zBox;
    private Button fire;

    public MissileLauncherScreen(MissileLauncherMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 176;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        xBox = new EditBox(font, leftPos + 76, topPos + 22, 40, 14, Component.literal("X"));
        zBox = new EditBox(font, leftPos + 76, topPos + 42, 40, 14, Component.literal("Z"));
        for (EditBox b : new EditBox[]{xBox, zBox}) {
            b.setMaxLength(9);
            b.setFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d{1,8}"));
            addRenderableWidget(b);
        }
        xBox.setValue(Integer.toString(menu.initX));
        zBox.setValue(Integer.toString(menu.initZ));
        fire = addRenderableWidget(Button.builder(Component.translatable("gui.tycooncraft.missile.fire"), b -> launch())
                .bounds(leftPos + 120, topPos + 62, 50, 20).build());
    }

    private Integer val(EditBox b) {
        try {
            return Integer.parseInt(b.getValue());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void launch() {
        Integer x = val(xBox), z = val(zBox);
        if (x == null || z == null) return;
        PacketDistributor.sendToServer(new LaunchPayload(menu.pos, x, z));
    }

    /** 화면에 보이는 준비 상태 (서버에서 다시 확인함) */
    private Component status() {
        Integer x = val(xBox), z = val(zBox);
        if (menu.cooldown() > 0) return Component.translatable("gui.tycooncraft.missile.cooling", (menu.cooldown() + 19) / 20);
        if (menu.missile().isEmpty()) return Component.translatable("gui.tycooncraft.missile.need_missile");
        if (menu.redstone() < MissileLauncherBlockEntity.REDSTONE_COST)
            return Component.translatable("gui.tycooncraft.missile.need_redstone", menu.redstone(), MissileLauncherBlockEntity.REDSTONE_COST);
        if (x == null || z == null) return Component.translatable("gui.tycooncraft.missile.need_target");
        double d = dist(x, z);
        if (d > MissileLauncherBlockEntity.MAX_RANGE) return Component.translatable("gui.tycooncraft.missile.too_far", MissileLauncherBlockEntity.MAX_RANGE);
        if (d < 40) return Component.translatable("gui.tycooncraft.missile.too_close");
        return Component.translatable("gui.tycooncraft.missile.ready");
    }

    private double dist(int x, int z) {
        return Math.hypot(x - menu.pos.getX(), z - menu.pos.getZ());
    }

    private boolean ready() {
        Integer x = val(xBox), z = val(zBox);
        if (x == null || z == null || menu.cooldown() > 0 || menu.missile().isEmpty() || menu.redstone() < MissileLauncherBlockEntity.REDSTONE_COST) return false;
        double d = dist(x, z);
        return d <= MissileLauncherBlockEntity.MAX_RANGE && d >= 40;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (fire != null) fire.active = ready();
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF101114);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, BG);
        // 위쪽 노랑·검정 경고 띠
        for (int i = 0; i < imageWidth - 2; i += 8)
            g.fill(x + 1 + i, y + 1, x + 1 + Math.min(i + 4, imageWidth - 2), y + 4, 0xFFE2B023);
        g.fill(x + 6, y + 16, x + 170, y + 86, PANEL);
        g.fill(x + 6, y + 70, x + 116, y + 85, 0xFF1A1C20);
        // 왼쪽 칸
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF15171A);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF55595F);
        }
        // 오른쪽 LCD (거리·상태)
        g.fill(x + 118, y + 18, x + 170, y + 58, LCD);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0xFFE8E8E8, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFBFC3C8, false);
        g.drawString(font, Component.translatable("gui.tycooncraft.missile.slot_missile"), 37, 30, DIM, false);
        g.drawString(font, Component.translatable("gui.tycooncraft.missile.slot_redstone"), 37, 60, DIM, false);
        g.drawString(font, "X", 68, 25, 0xFFE8E8E8, false);
        g.drawString(font, "Z", 68, 45, 0xFFE8E8E8, false);
        Integer tx = val(xBox), tz = val(zBox);
        if (tx != null && tz != null) {
            int d = (int) dist(tx, tz);
            g.drawString(font, Component.translatable("gui.tycooncraft.missile.dist"), 121, 21, 0xFF3CA060, false);
            g.drawString(font, d + " / " + MissileLauncherBlockEntity.MAX_RANGE, 121, 31, d > MissileLauncherBlockEntity.MAX_RANGE ? RED : GREEN, false);
        }
        if (!menu.missile().isEmpty() && MissileItem.isDud(menu.missile()))
            g.drawString(font, Component.translatable("gui.tycooncraft.missile.dud"), 121, 44, RED, false);
        Component st = status();
        g.drawString(font, st, 10, 74, ready() ? GREEN : AMBER, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // 입력칸에 글자 칠 때 인벤토리 키(E)로 창이 닫히지 않게
        if ((xBox.isFocused() || zBox.isFocused()) && key != 256) {
            return xBox.keyPressed(key, scan, mods) || zBox.keyPressed(key, scan, mods) || true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
