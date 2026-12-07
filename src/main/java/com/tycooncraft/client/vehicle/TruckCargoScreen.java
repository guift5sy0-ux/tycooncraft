package com.tycooncraft.client.vehicle;

import com.tycooncraft.vehicle.TruckCargoMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** v0.43.49 화물차 짐칸 화면 (텍스처 없이 그림): 알루미늄 판 + 12×9 칸 */
public class TruckCargoScreen extends AbstractContainerScreen<TruckCargoMenu> {
    public TruckCargoScreen(TruckCargoMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = TruckCargoMenu.W;
        imageHeight = TruckCargoMenu.H;
        inventoryLabelX = TruckCargoMenu.INV_X;
        inventoryLabelY = TruckCargoMenu.INV_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF2A2C30);                       // 테두리
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C9CE);       // 알루미늄
        for (int i = x + 4; i < x + w - 4; i += 6) g.fill(i, y + 2, i + 1, y + 14, 0xFFADB0B6);   // 위 리브
        g.fill(x + 2, y + 14, x + w - 2, y + 15, 0xFFEC7612);         // 주황 띠
        slots(g, x + TruckCargoMenu.GRID_X, y + TruckCargoMenu.GRID_Y, TruckCargoMenu.COLS, TruckCargoMenu.ROWS);
        slots(g, x + TruckCargoMenu.INV_X, y + TruckCargoMenu.INV_Y, 9, 3);
        slots(g, x + TruckCargoMenu.INV_X, y + TruckCargoMenu.INV_Y + 58, 9, 1);
    }

    static void slots(GuiGraphics g, int x0, int y0, int cols, int rows) {
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                int x = x0 + c * 18 - 1, y = y0 + r * 18 - 1;
                g.fill(x, y, x + 18, y + 18, 0xFF8B8E94);
                g.fill(x, y, x + 17, y + 1, 0xFF373A3F);
                g.fill(x, y, x + 1, y + 17, 0xFF373A3F);
                g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8F9298);
                g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFF0F2F5);
                g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFF0F2F5);
            }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
