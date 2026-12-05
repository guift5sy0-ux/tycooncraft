package com.tycooncraft.client.gun;

import com.tycooncraft.gun.GunActionPayload;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.gun.GunPart;
import com.tycooncraft.gun.GunPartItem;
import com.tycooncraft.gun.GunParts;
import com.tycooncraft.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.38 Z: 들고 있는 총의 파츠를 그 자리에서 달고 뗌 (TaCZ 식).
 * 부위마다 한 줄: [지금 달린 파츠] ← 클릭하면 떼기 | 가방에 있는 맞는 파츠들 ← 클릭하면 달기
 */
public class GunAttachScreen extends Screen {
    private static final int W = 372, ROW = 24, COL = 184, HEAD = 58;
    /** 화면에 그려진 클릭 영역 */
    private record Hit(int x, int y, int action, int arg, ItemStack icon, Component tip) {}
    private final List<Hit> hits = new ArrayList<>();
    public static int opened;

    public GunAttachScreen() {
        super(Component.translatable("gui.tycooncraft.gun_attach"));
        opened++;
    }

    private record Row(Component name, ItemStack current, int detachAction, int detachArg, List<int[]> options) {}

    private List<Row> rows(ItemStack gun) {
        List<Row> out = new ArrayList<>();
        var inv = minecraft.player.getInventory();
        for (GunPart.Slot slot : GunPart.Slot.values()) {
            if (slot == GunPart.Slot.MUZZLE && GunItem.canTakeSilencer(gun)) continue;   // 소음기 줄에 같이 나옴
            boolean supported = GunParts.supported(gun).stream().anyMatch(p -> p.slot == slot);
            if (!supported) continue;
            GunPart cur = GunParts.installed(gun).stream().filter(p -> p.slot == slot).findFirst().orElse(null);
            List<int[]> opts = new ArrayList<>();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.getItem() instanceof GunPartItem pi && pi.part.slot == slot && pi.part != cur && GunParts.supported(gun).contains(pi.part)
                        && opts.stream().noneMatch(o -> inv.getItem(o[0]).getItem() == s.getItem())) opts.add(new int[]{i, GunActionPayload.ATTACH_PART});
            }
            out.add(new Row(Component.translatable("gui.tycooncraft.gun_slot." + slot.name().toLowerCase()), cur == null ? ItemStack.EMPTY : new ItemStack(GunParts.item(cur)),
                    GunActionPayload.DETACH_PART, slot.ordinal(), opts));
        }
        if (GunItem.canTakeSilencer(gun)) {
            int tier = GunItem.silencerTier(gun);
            List<int[]> opts = new ArrayList<>();
            boolean comp = GunParts.has(gun, GunPart.COMPENSATOR);
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                int t = s.is(ModItems.SILENCER_ADVANCED.get()) ? 2 : s.is(ModItems.SILENCER.get()) ? 1 : 0;
                if (t > 0 && t != tier && opts.stream().noneMatch(o -> inv.getItem(o[0]).getItem() == s.getItem())) opts.add(new int[]{i, GunActionPayload.ATTACH_SILENCER});
                if (!comp && s.getItem() instanceof GunPartItem pi && pi.part == GunPart.COMPENSATOR && GunParts.supported(gun).contains(GunPart.COMPENSATOR)
                        && opts.stream().noneMatch(o -> inv.getItem(o[0]).getItem() == s.getItem())) opts.add(new int[]{i, GunActionPayload.ATTACH_PART});
            }
            out.add(0, new Row(Component.translatable("gui.tycooncraft.gun_slot.muzzle"),
                    comp ? new ItemStack(GunParts.item(GunPart.COMPENSATOR)) : tier == 0 ? ItemStack.EMPTY : new ItemStack(tier == 2 ? ModItems.SILENCER_ADVANCED.get() : ModItems.SILENCER.get()),
                    comp ? GunActionPayload.DETACH_PART : GunActionPayload.DETACH_SILENCER, comp ? GunPart.Slot.MUZZLE.ordinal() : 0, opts));
        }
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        ItemStack gun = minecraft.player.getMainHandItem();
        if (!(gun.getItem() instanceof GunItem)) {
            onClose();
            return;
        }
        List<Row> rows = rows(gun);
        int lines = Math.max(1, (rows.size() + 1) / 2);
        int h = HEAD + lines * ROW + 22;
        int x0 = (width - W) / 2, y0 = Math.max(4, (height - h) / 2);
        // 판
        g.fill(x0 - 2, y0 - 2, x0 + W + 2, y0 + h + 2, 0xFF5A1010);
        g.fill(x0, y0, x0 + W, y0 + h, 0xEE121216);
        // 머리: 총 크게 + 이름 + 사격 모드·탄
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x0 + 8, y0 + 5, 0);
        pose.scale(3f, 3f, 1f);
        g.renderItem(gun, 0, 0);
        pose.popPose();
        g.drawString(font, title, x0 + 64, y0 + 8, 0xFFE8C070);
        g.drawString(font, gun.getHoverName(), x0 + 64, y0 + 22, 0xFFFFFFFF);
        GunItem gi = (GunItem) gun.getItem();
        g.drawString(font, Component.translatable(GunItem.modeKey(gi.mode(gun))).append("  ·  " + GunItem.ammo(gun) + "/" + gi.magazine(gun)), x0 + 64, y0 + 36, 0xFF9A9AA4);
        g.fill(x0 + 6, y0 + HEAD - 4, x0 + W - 6, y0 + HEAD - 3, 0xFF3A2020);
        hits.clear();
        if (rows.isEmpty()) g.drawCenteredString(font, Component.translatable("gui.tycooncraft.gun_attach.none"), width / 2, y0 + HEAD + 6, 0xFF909090);
        for (int ri = 0; ri < rows.size(); ri++) {
            Row r = rows.get(ri);
            int cx = x0 + 6 + (ri % 2) * COL, y = y0 + HEAD + (ri / 2) * ROW;
            g.fill(cx, y, cx + COL - 6, y + ROW - 2, 0xFF1C1C22);
            g.drawString(font, r.name, cx + 4, y + 7, 0xFFC8C8C8);
            int sx = cx + 44;
            // 지금 달린 것
            g.fill(sx - 1, y + 1, sx + 19, y + 21, r.current.isEmpty() ? 0xFF2A2A30 : 0xFF8A2018);
            g.fill(sx, y + 2, sx + 18, y + 20, 0xFF101014);
            if (!r.current.isEmpty()) {
                g.renderItem(r.current, sx + 1, y + 3);
                hits.add(new Hit(sx, y + 2, r.detachAction, r.detachArg, r.current, Component.translatable("gui.tycooncraft.gun_attach.detach", r.current.getHoverName())));
            } else g.drawCenteredString(font, "-", sx + 9, y + 7, 0xFF606060);
            // 가방에서 달 수 있는 것
            int ox = sx + 26;
            if (r.options.isEmpty()) g.drawString(font, "·", ox + 4, y + 7, 0xFF505058);
            for (int[] o : r.options) {
                ItemStack s = minecraft.player.getInventory().getItem(o[0]);
                g.fill(ox, y + 2, ox + 18, y + 20, 0xFF24323A);
                g.renderItem(s, ox + 1, y + 3);
                hits.add(new Hit(ox, y + 2, o[1], o[0], s, Component.translatable("gui.tycooncraft.gun_attach.attach", s.getHoverName())));
                ox += 20;
                if (ox > cx + COL - 26) break;
            }
        }
        g.drawCenteredString(font, Component.translatable("gui.tycooncraft.gun_attach.hint"), width / 2, y0 + h - 14, 0xFF808080);
        for (Hit ht : hits)
            if (mx >= ht.x && mx < ht.x + 18 && my >= ht.y && my < ht.y + 18) {
                g.fill(ht.x, ht.y, ht.x + 18, ht.y + 18, 0x40FFFFFF);
                g.renderTooltip(font, List.of(ht.tip.getVisualOrderText()), mx, my);
            }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Hit ht : hits)
            if (mx >= ht.x && mx < ht.x + 18 && my >= ht.y && my < ht.y + 18) {
                PacketDistributor.sendToServer(new GunActionPayload(ht.action, ht.arg));
                return true;
            }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (GunInput.ATTACH.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
