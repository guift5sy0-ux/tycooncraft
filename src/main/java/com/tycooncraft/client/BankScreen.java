package com.tycooncraft.client;

import com.tycooncraft.economy.Bank;
import com.tycooncraft.economy.BankData;
import com.tycooncraft.economy.BankPayloads;
import com.tycooncraft.economy.Coins;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * 타이쿤 은행 창 (v0.43.56 새 디자인): 왼쪽 메뉴(통장·송금·경매·동맹) + 위쪽 큰 잔액 + 카드형 본문.
 * 버튼·입력칸은 직접 그린 평면 스타일 (금색 = 주 버튼).
 */
public class BankScreen extends Screen {
    public static final int W = 340, H = 226, SW = 74;
    // 색
    static final int WIN = 0xF5131720, SIDE = 0xFF0D1015, CARD = 0xFF1C222B, CARD2 = 0xFF242B36, LINE = 0xFF313A46,
            GOLD = 0xFFF2C94C, GOLD_HI = 0xFFFFDB73, GOLD_D = 0xFF9C7A22, TEXT = 0xFFE9ECEF, DIM = 0xFF8D97A4, FAINT = 0xFF5B6470,
            PLUS = 0xFF5FD98A, MINUS = 0xFFFF6B6B, INK = 0xFF1A1407, FIELD = 0xFF0F1318;
    private static final int ROWS = 4, ROW_H = 24;

    public static int tab;          // 0 통장, 1 송금, 2 경매, 3 동맹
    public static int auctionMode;  // 0 둘러보기, 1 판매 등록
    private static int dur = 1;
    private final Screen parent;
    private int left, top, cx, cy, cw, page, selectedId = -1, selectedSlot = -1, refreshTimer;
    private Component status = Component.empty();
    private boolean statusOk = true;
    private long statusAt;

    private final List<AbstractWidget> allyNoneW = new ArrayList<>(), allyInW = new ArrayList<>(), allyLeadW = new ArrayList<>();
    private final List<Button> inviteAccept = new ArrayList<>(), inviteDecline = new ArrayList<>(), kickButtons = new ArrayList<>();
    private EditBox allyNameBox, allyInviteBox;
    private final List<AbstractWidget> accountW = new ArrayList<>(), transferW = new ArrayList<>(),
            browseW = new ArrayList<>(), sellW = new ArrayList<>(), auctionW = new ArrayList<>();
    private final List<Button> tabs = new ArrayList<>();
    private final List<Flat> playerButtons = new ArrayList<>();
    private final List<EditBox> fields = new ArrayList<>();
    private final Map<String, PlayerSkin> skins = new HashMap<>();
    private EditBox amountBox, nameBox, sendBox, bidBox, startBox, buyoutBox;
    private Button claimButton, durButton, browseButton, sellButton, bidButton, buyButton, cancelButton;

    public BankScreen(Screen parent) {
        super(Component.translatable("gui.tycooncraft.bank.title"));
        this.parent = parent;
    }

    // ── 평면 버튼 ─────────────────────────────────────────────
    enum Style { PRIMARY, SECONDARY, GHOST, DANGER, NAV, SEGMENT, LIST }

    final class Flat extends Button {
        final Style style;
        ItemStack icon = ItemStack.EMPTY;
        BooleanSupplier selected = () -> false;

        Flat(int x, int y, int w, int h, Component msg, Style style, OnPress press) {
            super(x, y, w, h, msg, press, DEFAULT_NARRATION);
            this.style = style;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean hov = isHoveredOrFocused() && active, sel = selected.getAsBoolean();
            int txt;
            switch (style) {
                case PRIMARY -> {
                    if (!active) { round(g, x, y, w, h, CARD2); txt = FAINT; }
                    else { round(g, x, y, w, h, hov ? GOLD_HI : GOLD); g.fill(x + 1, y + h - 1, x + w - 1, y + h, GOLD_D); txt = INK; }
                }
                case DANGER -> {
                    if (!active) { round(g, x, y, w, h, CARD2); txt = FAINT; }
                    else { outline(g, x, y, w, h, hov ? MINUS : 0xFF7A3238, hov ? 0xFF4A2226 : 0xFF33191C); txt = hov ? 0xFFFFB0B0 : MINUS; }
                }
                case SECONDARY -> {
                    outline(g, x, y, w, h, hov ? GOLD : LINE, active ? CARD2 : CARD);
                    txt = active ? (hov ? GOLD_HI : TEXT) : FAINT;
                }
                case GHOST -> {
                    outline(g, x, y, w, h, hov ? GOLD_D : LINE, hov ? 0xFF222833 : CARD);
                    txt = active ? (hov ? GOLD_HI : DIM) : FAINT;
                }
                case SEGMENT -> {
                    if (sel) { round(g, x, y, w, h, CARD2); g.fill(x + 3, y + h - 2, x + w - 3, y + h, GOLD); }
                    else if (hov) round(g, x, y, w, h, 0xFF1A1F27);
                    txt = sel ? GOLD : hov ? TEXT : DIM;
                }
                case LIST -> {
                    if (sel) outline(g, x, y, w, h, GOLD_D, 0xFF2A2618);
                    else round(g, x, y, w, h, hov ? CARD2 : 0x00000000);
                    txt = sel ? GOLD : hov ? TEXT : 0xFFC9CED6;
                }
                default -> {   // NAV
                    if (sel) { g.fill(x, y, x + w, y + h, CARD); g.fill(x, y, x + 2, y + h, GOLD); }
                    else if (hov) g.fill(x, y, x + w, y + h, 0xFF161B22);
                    txt = sel ? GOLD : hov ? TEXT : DIM;
                }
            }
            if (style == Style.NAV) {
                if (!icon.isEmpty()) g.renderItem(icon, x + 8, y + (h - 16) / 2);
                g.drawString(font, getMessage(), x + 28, y + (h - 8) / 2, txt, false);
            } else if (style == Style.LIST) {
                PlayerSkin skin = skins.get(getMessage().getString());
                if (skin != null) PlayerFaceRenderer.draw(g, skin, x + 4, y + (h - 8) / 2, 8);
                g.drawString(font, font.plainSubstrByWidth(getMessage().getString(), w - 20), x + 16, y + (h - 8) / 2, txt, false);
            } else {
                Component m = getMessage();
                g.drawString(font, m, x + (w - font.width(m)) / 2, y + (h - 8) / 2 + 1, txt, false);
            }
        }
    }

    /** 모서리 1픽셀 깎은 사각형 */
    static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        if ((c >>> 24) == 0) return;
        g.fill(x + 1, y, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    static void outline(GuiGraphics g, int x, int y, int w, int h, int border, int fill) {
        round(g, x, y, w, h, border);
        round(g, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private Flat button(String key, int x, int y, int w, int h, Style st, List<AbstractWidget> group, Button.OnPress press) {
        Flat b = new Flat(x, y, w, h, Component.translatable(key), st, press);
        addRenderableWidget(b);
        if (group != null) group.add(b);
        return b;
    }

    /** 직접 그린 입력칸: 칸(fx,fy,fw,18) 안에 테두리 없는 EditBox */
    private EditBox field(int fx, int fy, int fw, List<AbstractWidget> group, String hint, int max, boolean digits) {
        EditBox b = new EditBox(font, fx + 6, fy + 5, fw - 12, 10, Component.literal(hint));
        b.setBordered(false);
        b.setMaxLength(max);
        b.setTextColor(TEXT);
        if (digits) b.setFilter(s -> s.matches("\\d{0,13}"));
        b.setHint(Component.translatable(hint).withStyle(s -> s.withColor(FAINT)));
        addRenderableWidget(b);
        if (group != null) group.add(b);
        fields.add(b);
        return b;
    }

    private static long num(EditBox b) {
        try {
            return b.getValue().isEmpty() ? 0 : Long.parseLong(b.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void add(EditBox b, long v) {
        b.setValue(String.valueOf(Math.min(Bank.MAX_AMOUNT, num(b) + v)));
    }

    private static void send(int op, int id, int x, long a, long b, String s) {
        BankClient.send(new BankPayloads.Action(op, id, x, a, b, s));
    }

    /** +100만 +1000만 +1억 C 한 줄 (v0.43.66) */
    private void chips(int x, int y, int w, EditBox target, List<AbstractWidget> group) {
        int c = w - 6 - 16;   // C 는 16
        int a = c * 29 / 100, b = c * 32 / 100, d = c - a - b;
        button("gui.tycooncraft.bank.p10k", x, y, a, 14, Style.GHOST, group, p -> add(target, 1_000_000));   // v0.43.66 +100만
        button("gui.tycooncraft.bank.p100k", x + a + 2, y, b, 14, Style.GHOST, group, p -> add(target, 10_000_000));
        button("gui.tycooncraft.bank.p1m", x + a + b + 4, y, d, 14, Style.GHOST, group, p -> add(target, 100_000_000));
        button("gui.tycooncraft.bank.clear", x + w - 16, y, 16, 14, Style.GHOST, group, p -> target.setValue(""));
    }

    @Override
    protected void init() {
        String keepAmount = amountBox == null ? "" : amountBox.getValue(), keepName = nameBox == null ? "" : nameBox.getValue(),
                keepSend = sendBox == null ? "" : sendBox.getValue(), keepStart = startBox == null ? "" : startBox.getValue(),
                keepBuy = buyoutBox == null ? "" : buyoutBox.getValue();
        for (List<AbstractWidget> l : List.of(accountW, transferW, browseW, sellW, auctionW, allyNoneW, allyInW, allyLeadW)) l.clear();
        inviteAccept.clear();
        inviteDecline.clear();
        kickButtons.clear();
        tabs.clear();
        playerButtons.clear();
        fields.clear();
        left = (width - W) / 2;
        top = (height - H) / 2;
        cx = left + SW + 10;
        cw = W - SW - 20;
        cy = top + 50;
        int lw = 120, rx = cx + lw + 10, rw = cw - lw - 10;

        // ── 왼쪽 메뉴 ──
        String[] tabKeys = {"gui.tycooncraft.bank.tab.account", "gui.tycooncraft.bank.tab.transfer", "gui.tycooncraft.bank.tab.auction", "gui.tycooncraft.bank.tab.alliance"};
        ItemStack[] icons = {new ItemStack(com.tycooncraft.registry.ModItems.COIN_GOLD.get()), new ItemStack(com.tycooncraft.registry.ModItems.CHECK_100K.get()),
                new ItemStack(Items.NAME_TAG), new ItemStack(Items.SHIELD)};
        for (int i = 0; i < 4; i++) {
            int t = i;
            Flat b = button(tabKeys[i], left, top + 48 + i * 26, SW, 24, Style.NAV, null, p -> {
                tab = t;
                layout();
            });
            b.icon = icons[i];
            b.selected = () -> tab == t;
            tabs.add(b);
        }

        // ── 통장 ──
        amountBox = field(cx, cy + 10, lw, accountW, "gui.tycooncraft.bank.amount_hint", 13, true);
        amountBox.setValue(keepAmount);
        chips(cx, cy + 32, lw, amountBox, accountW);
        button("gui.tycooncraft.bank.deposit", cx, cy + 52, 59, 18, Style.PRIMARY, accountW, b -> {
            if (num(amountBox) > 0) send(BankPayloads.OP_DEPOSIT, 0, 0, num(amountBox), 0, "");
        });
        button("gui.tycooncraft.bank.withdraw", cx + 61, cy + 52, 59, 18, Style.SECONDARY, accountW, b -> {
            if (num(amountBox) > 0) send(BankPayloads.OP_WITHDRAW, 0, 0, num(amountBox), 0, "");
        });
        button("gui.tycooncraft.bank.deposit_all", cx, cy + 73, 59, 14, Style.GHOST, accountW, b -> send(BankPayloads.OP_DEPOSIT, 0, 0, 0, 0, ""));
        button("gui.tycooncraft.bank.withdraw_all", cx + 61, cy + 73, 59, 14, Style.GHOST, accountW, b -> send(BankPayloads.OP_WITHDRAW, 0, 0, 0, 0, ""));
        button("gui.tycooncraft.bank.card", cx, cy + 89, 59, 13, Style.SECONDARY, accountW, b -> send(BankPayloads.OP_CARD, 0, 0, 0, 0, ""));   // v0.43.66
        button("gui.tycooncraft.bank.card_limit", cx + 61, cy + 89, 59, 13, Style.SECONDARY, accountW,
                b -> send(BankPayloads.OP_CARD_LIMIT, 0, 0, num(amountBox), 0, ""));   // v0.43.67 입력한 금액을 하루 한도로

        // ── 송금 ──
        nameBox = field(cx, cy + 10, lw, transferW, "gui.tycooncraft.bank.name_hint", 16, false);
        nameBox.setValue(keepName);
        sendBox = field(cx, cy + 42, lw, transferW, "gui.tycooncraft.bank.amount_hint", 13, true);
        sendBox.setValue(keepSend);
        chips(cx, cy + 63, lw, sendBox, transferW);
        button("gui.tycooncraft.bank.send", cx, cy + 128, lw, 18, Style.PRIMARY, transferW, b -> {
            if (num(sendBox) > 0 && !nameBox.getValue().isBlank())
                send(BankPayloads.OP_TRANSFER, 0, 0, num(sendBox), 0, nameBox.getValue().trim());
        });
        for (int i = 0; i < 9; i++) {
            Flat pb = new Flat(rx + 4, cy + 16 + i * 14, rw - 8, 13, Component.empty(), Style.LIST, b -> nameBox.setValue(b.getMessage().getString()));
            pb.selected = () -> !pb.getMessage().getString().isEmpty() && pb.getMessage().getString().equalsIgnoreCase(nameBox.getValue().trim());
            addRenderableWidget(pb);
            playerButtons.add(pb);
        }

        // ── 경매 공통 ──
        browseButton = button("gui.tycooncraft.bank.browse", cx, cy - 2, 58, 16, Style.SEGMENT, auctionW, b -> {
            auctionMode = 0;
            layout();
        });
        ((Flat) browseButton).selected = () -> auctionMode == 0;
        sellButton = button("gui.tycooncraft.bank.sell", cx + 60, cy - 2, 58, 16, Style.SEGMENT, auctionW, b -> {
            auctionMode = 1;
            layout();
        });
        ((Flat) sellButton).selected = () -> auctionMode == 1;
        claimButton = button("gui.tycooncraft.bank.claim", cx + cw - 70, cy - 2, 70, 16, Style.SECONDARY, auctionW, b -> send(BankPayloads.OP_CLAIM, 0, 0, 0, 0, ""));

        // ── 경매: 둘러보기 ──
        int by = cy + 138;
        bidBox = field(cx, by, 62, browseW, "gui.tycooncraft.bank.bid_hint", 13, true);
        bidButton = button("gui.tycooncraft.bank.bid", cx + 64, by, 34, 18, Style.PRIMARY, browseW, b -> {
            if (selectedId >= 0 && num(bidBox) > 0) send(BankPayloads.OP_BID, selectedId, 0, num(bidBox), 0, "");
        });
        buyButton = button("gui.tycooncraft.bank.buyout", cx + 100, by, 48, 18, Style.SECONDARY, browseW, b -> {
            if (selectedId >= 0) send(BankPayloads.OP_BUYOUT, selectedId, 0, 0, 0, "");
        });
        cancelButton = button("gui.tycooncraft.bank.cancel", cx + 150, by, 48, 18, Style.DANGER, browseW, b -> {
            if (selectedId >= 0) send(BankPayloads.OP_CANCEL, selectedId, 0, 0, 0, "");
        });
        button("gui.tycooncraft.bank.prev", cx + cw - 50, by, 14, 18, Style.GHOST, browseW, b -> page = Math.max(0, page - 1));
        button("gui.tycooncraft.bank.next", cx + cw - 14, by, 14, 18, Style.GHOST, browseW, b -> page = Math.min(pages() - 1, page + 1));

        // ── 경매: 판매 등록 ──
        int sx = cx + 170, sw = cw - 170;
        startBox = field(sx, cy + 30, sw, sellW, "gui.tycooncraft.bank.start_hint", 13, true);
        startBox.setValue(keepStart);
        buyoutBox = field(sx, cy + 62, sw, sellW, "gui.tycooncraft.bank.buyout_hint", 13, true);
        buyoutBox.setValue(keepBuy);
        durButton = button("gui.tycooncraft.bank.dur" + dur, sx, cy + 84, sw, 16, Style.SECONDARY, sellW, b -> {
            dur = (dur + 1) % Bank.DURATIONS.length;
            b.setMessage(Component.translatable("gui.tycooncraft.bank.dur_label", Component.translatable("gui.tycooncraft.bank.dur" + dur)));
        });
        durButton.setMessage(Component.translatable("gui.tycooncraft.bank.dur_label", Component.translatable("gui.tycooncraft.bank.dur" + dur)));
        button("gui.tycooncraft.bank.list", sx, cy + 118, sw, 18, Style.PRIMARY, sellW, b -> {
            if (selectedSlot >= 0 && num(startBox) > 0) {
                send(BankPayloads.OP_LIST, selectedSlot, dur, num(startBox), num(buyoutBox), "");
                selectedSlot = -1;
            }
        });

        // ── 동맹 ──
        allyNameBox = field(cx, cy + 30, lw, allyNoneW, "gui.tycooncraft.bank.ally.name_hint", 16, false);
        button("gui.tycooncraft.bank.ally.create", cx, cy + 52, lw, 18, Style.PRIMARY, allyNoneW, b -> {
            if (!allyNameBox.getValue().isBlank()) send(BankPayloads.OP_ALLY_CREATE, 0, 0, 0, 0, allyNameBox.getValue().trim());
        });
        for (int i = 0; i < 5; i++) {
            int k = i;
            Flat acc = new Flat(rx + rw - 66, cy + 15 + i * 18, 32, 15, Component.translatable("gui.tycooncraft.bank.ally.accept"), Style.PRIMARY, b -> {
                var inv = ally().invites();
                if (k < inv.size()) send(BankPayloads.OP_ALLY_ACCEPT, 0, 0, 0, 0, inv.get(k));
            });
            Flat dec = new Flat(rx + rw - 33, cy + 15 + i * 18, 30, 15, Component.translatable("gui.tycooncraft.bank.ally.decline"), Style.GHOST, b -> {
                var inv = ally().invites();
                if (k < inv.size()) send(BankPayloads.OP_ALLY_DECLINE, 0, 0, 0, 0, inv.get(k));
            });
            addRenderableWidget(acc);
            addRenderableWidget(dec);
            inviteAccept.add(acc);
            inviteDecline.add(dec);
        }
        allyInviteBox = field(cx, cy + 52, lw - 36, allyLeadW, "gui.tycooncraft.bank.name_hint", 16, false);
        button("gui.tycooncraft.bank.ally.invite", cx + lw - 34, cy + 52, 34, 18, Style.PRIMARY, allyLeadW, b -> {
            if (!allyInviteBox.getValue().isBlank()) send(BankPayloads.OP_ALLY_INVITE, 0, 0, 0, 0, allyInviteBox.getValue().trim());
        });
        button("gui.tycooncraft.bank.ally.leave", cx, cy + 78, 59, 16, Style.SECONDARY, allyInW, b -> send(BankPayloads.OP_ALLY_LEAVE, 0, 0, 0, 0, ""));
        button("gui.tycooncraft.bank.ally.disband", cx + 61, cy + 78, 59, 16, Style.DANGER, allyLeadW, b -> send(BankPayloads.OP_ALLY_DISBAND, 0, 0, 0, 0, ""));
        for (int i = 0; i < 10; i++) {
            int k = i;
            Flat kb = new Flat(rx + rw - 14, cy + 16 + i * 12, 10, 10, Component.literal("✕"), Style.DANGER, b -> {
                var m = ally().members();
                if (k < m.size()) send(BankPayloads.OP_ALLY_KICK, 0, 0, 0, 0, m.get(k));
            });
            addRenderableWidget(kb);
            kickButtons.add(kb);
        }

        if (BankClient.last != null) onSync(BankClient.last);
        layout();
    }

    private BankPayloads.Ally ally() {
        return BankClient.last == null ? BankPayloads.Ally.NONE : BankClient.last.ally();
    }

    private void updateAlly() {
        BankPayloads.Ally a = ally();
        boolean in = !a.name().isEmpty();
        for (AbstractWidget w : allyNoneW) w.visible = tab == 3 && !in;
        for (AbstractWidget w : allyInW) w.visible = tab == 3 && in;
        for (AbstractWidget w : allyLeadW) w.visible = tab == 3 && in && a.amLeader();
        for (int i = 0; i < inviteAccept.size(); i++) {
            boolean v = tab == 3 && !in && i < a.invites().size();
            inviteAccept.get(i).visible = v;
            inviteDecline.get(i).visible = v;
        }
        for (int i = 0; i < kickButtons.size(); i++)
            kickButtons.get(i).visible = tab == 3 && in && a.amLeader() && i < a.members().size() && !a.members().get(i).equals(a.leader());
    }

    private void layout() {
        for (AbstractWidget w : accountW) w.visible = tab == 0;
        for (AbstractWidget w : transferW) w.visible = tab == 1;
        for (AbstractWidget w : auctionW) w.visible = tab == 2;
        for (AbstractWidget w : browseW) w.visible = tab == 2 && auctionMode == 0;
        for (AbstractWidget w : sellW) w.visible = tab == 2 && auctionMode == 1;
        updateAlly();
        updatePlayers();
        updateAuctionButtons();
    }

    private void updatePlayers() {
        List<String> names = new ArrayList<>();
        if (minecraft != null && minecraft.getConnection() != null) {
            for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
                String n = info.getProfile().getName();
                skins.put(n, info.getSkin());
                if (minecraft.player == null || !n.equals(minecraft.player.getGameProfile().getName())) names.add(n);
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        for (int i = 0; i < playerButtons.size(); i++) {
            Button b = playerButtons.get(i);
            b.visible = tab == 1 && i < names.size();
            b.setMessage(Component.literal(i < names.size() ? names.get(i) : ""));
        }
    }

    private List<BankPayloads.View> views() {
        return BankClient.last == null ? List.of() : BankClient.last.auctions();
    }

    private int pages() {
        return Math.max(1, (views().size() + ROWS - 1) / ROWS);
    }

    private BankPayloads.View selected() {
        for (BankPayloads.View v : views()) if (v.id() == selectedId) return v;
        return null;
    }

    private void updateAuctionButtons() {
        BankPayloads.View v = selected();
        if (v == null) selectedId = -1;
        bidButton.active = v != null && !v.mine();
        buyButton.active = v != null && !v.mine() && v.buyout() > 0;
        cancelButton.active = v != null && v.mine() && v.bid() <= 0;
        int claims = BankClient.last == null ? 0 : BankClient.last.claims();
        claimButton.setMessage(Component.translatable("gui.tycooncraft.bank.claim_n", claims));
        claimButton.active = claims > 0;
    }

    public void onSync(BankPayloads.Sync s) {
        if (!s.msg().getString().isEmpty()) {
            status = s.msg();
            statusOk = s.ok();
            statusAt = System.currentTimeMillis();
        }
        page = Math.min(page, pages() - 1);
        if (claimButton != null) updateAuctionButtons();
        if (allyNameBox != null) updateAlly();
    }

    @Override
    public void tick() {
        super.tick();
        if (++refreshTimer >= 40) {
            refreshTimer = 0;
            BankClient.send(BankPayloads.Action.of(BankPayloads.OP_REFRESH));
        }
        if (tab == 1 && refreshTimer % 20 == 0) updatePlayers();
    }

    // ── 그리기 ─────────────────────────────────────────────
    /** 본문 카드 (제목 있으면 금색 소제목) */
    private void card(GuiGraphics g, int x, int y, int w, int h, Component title) {
        outline(g, x, y, w, h, LINE, CARD);
        if (title != null) g.drawString(font, title, x + 6, y + 5, GOLD, false);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int x = left, y = top;
        // 창 + 그림자
        g.fill(x + 3, y + 3, x + W + 3, y + H + 3, 0x60000000);
        outline(g, x - 1, y - 1, W + 2, H + 2, 0xFF2A323D, WIN);
        // 왼쪽 메뉴
        g.fill(x, y + 1, x + SW, y + H - 1, SIDE);
        g.fill(x + SW, y + 1, x + SW + 1, y + H - 1, LINE);
        // 위쪽 잔액 띠
        g.fill(x + SW + 1, y + 1, x + W - 1, y + 42, 0xFF171C24);
        g.fill(x + SW + 1, y + 42, x + W - 1, y + 43, LINE);
        g.fill(x + SW + 1, y + 1, x + W - 1, y + 2, GOLD_D);
        int lw = 120, rx = cx + lw + 10, rw = cw - lw - 10;
        switch (tab) {
            case 0 -> {
                card(g, cx, cy + 104, lw, 52, null);   // v0.43.66 카드 버튼 아래로
                card(g, rx, cy - 2, rw, 160, Component.translatable("gui.tycooncraft.bank.history"));
            }
            case 1 -> {
                card(g, cx, cy + 84, lw, 38, null);
                card(g, rx, cy - 2, rw, 160, Component.translatable("gui.tycooncraft.bank.online"));
            }
            case 2 -> {
                if (auctionMode == 1) card(g, cx + 166, cy + 18, cw - 166, 140, null);
            }
            case 3 -> {
                BankPayloads.Ally a = ally();
                boolean in = !a.name().isEmpty();
                if (in) card(g, cx, cy - 2, lw, 26, null);
                card(g, rx, cy - 2, rw, 160, in ? Component.translatable("gui.tycooncraft.bank.ally.members", a.members().size(), com.tycooncraft.alliance.Alliances.MAX_MEMBERS)
                        : Component.translatable("gui.tycooncraft.bank.ally.invites"));
            }
            default -> {
            }
        }
        // 입력칸
        for (EditBox b : fields) {
            if (!b.visible) continue;
            outline(g, b.getX() - 6, b.getY() - 5, b.getWidth() + 12, 18, b.isFocused() ? GOLD : LINE, FIELD);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left, y = top;
        // 메뉴 머리: 금괴 + 이름
        g.renderItem(new ItemStack(com.tycooncraft.registry.ModItems.GOLD_BAR_1M.get()), x + (SW - 16) / 2, y + 8);
        g.drawCenteredString(font, title, x + SW / 2, y + 28, GOLD);
        g.drawCenteredString(font, Component.literal("TYCOON BANK"), x + SW / 2, y + H - 12, 0xFF3A4350);
        // 잔액 띠
        long balance = BankClient.last == null ? 0 : BankClient.last.balance();
        long wallet = minecraft != null && minecraft.player != null ? Coins.wallet(minecraft.player) : 0;
        int hx = x + SW + 10;
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.balance"), hx, y + 8, DIM, false);
        String bal = "₩" + Coins.format(balance);
        float sc = font.width(bal) * 2 <= 170 ? 2f : 1.5f;
        g.pose().pushPose();
        g.pose().translate(hx, y + 20, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(font, bal, 0, 0, GOLD, true);
        g.pose().popPose();
        Component wl = Component.translatable("gui.tycooncraft.bank.wallet");
        String ws = "₩" + Coins.format(wallet);
        int rEdge = x + W - 10;
        g.drawString(font, wl, rEdge - font.width(wl), y + 8, DIM, false);
        g.drawString(font, ws, rEdge - font.width(ws), y + 22, TEXT, false);

        ItemStack hover = ItemStack.EMPTY;
        switch (tab) {
            case 0 -> drawAccount(g);
            case 1 -> drawTransfer(g, balance);
            case 3 -> drawAlliance(g, balance);
            default -> hover = auctionMode == 0 ? drawBrowse(g, mx, my) : drawSell(g, mx, my, balance);
        }
        // 상태 알림 (아래 가운데 알약, 6초 뒤 흐려짐)
        if (!status.getString().isEmpty()) {
            long age = System.currentTimeMillis() - statusAt;
            if (statusAt == 0 || age < 6000) {
                String s = (statusOk ? "✔ " : "✖ ") + status.getString();
                s = font.plainSubstrByWidth(s, cw - 10);
                int sw = font.width(s) + 14, sx = cx + (cw - sw) / 2, sy = y + H - 17;
                outline(g, sx, sy, sw, 13, statusOk ? 0xFF2E6B45 : 0xFF7A3238, statusOk ? 0xFF15261C : 0xFF2A1416);
                g.drawString(font, s, sx + 7, sy + 3, statusOk ? PLUS : MINUS, false);
            }
        }
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }

    private void label(GuiGraphics g, String key, int x, int y) {
        g.drawString(font, Component.translatable(key), x, y, DIM, false);
    }

    private void money(GuiGraphics g, Component label, long v, int x, int y, int w, int color) {
        g.drawString(font, label, x, y, DIM, false);
        String s = "₩" + Coins.format(v);
        g.drawString(font, s, x + w - font.width(s), y, color, false);
    }

    private void drawAccount(GuiGraphics g) {
        int lw = 120, rx = cx + lw + 10, rw = cw - lw - 10;
        label(g, "gui.tycooncraft.bank.amount_hint", cx, cy);
        // 이자·화폐 카드
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.interest"), cx + 6, cy + 109, TEXT, false);
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.interest_cap", Coins.format(Bank.INTEREST_CAP)), cx + 6, cy + 119, DIM, false);
        long lim = BankClient.last == null ? -1 : BankClient.last.cardLimit();
        g.drawString(font, lim < 0 ? Component.translatable("gui.tycooncraft.bank.card_none")
                : Component.translatable("gui.tycooncraft.bank.card_limit_show", Coins.format(lim)), cx + 6, cy + 129, lim < 0 ? DIM : 0xFF8FD3FF, false);
        var dn = Coins.denominations();
        for (int i = 0; i < dn.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(cx + 4 + (dn.size() - 1 - i) * 13.5f, cy + 139, 0);
            g.pose().scale(0.75f, 0.75f, 1);
            g.renderItem(new ItemStack(dn.get(i)), 0, 0);
            g.pose().popPose();
        }
        // 거래 내역
        List<BankData.LogEntry> log = BankClient.last == null ? List.of() : BankClient.last.log();
        if (log.isEmpty()) g.drawString(font, Component.translatable("gui.tycooncraft.bank.no_history"), rx + 6, cy + 20, FAINT, false);
        for (int k = 0; k < Math.min(11, log.size()); k++) {
            BankData.LogEntry e = log.get(k);
            boolean in = switch (e.type()) {
                case "deposit", "recv", "interest", "refund", "sold", "card_in" -> true;
                default -> false;
            };
            int ly = cy + 15 + k * 12;
            if (k % 2 == 0) g.fill(rx + 3, ly - 2, rx + rw - 3, ly + 10, 0xFF20262F);
            g.fill(rx + 4, ly - 1, rx + 6, ly + 9, in ? PLUS : MINUS);
            Object other = e.other();
            if (e.type().equals("card_other") && e.other().contains(" @ ")) {   // v0.43.67 "이름 @ 차원 X, Y, Z"
                int at = e.other().indexOf(" @ ");
                other = Component.literal(e.other().substring(0, at) + " @ ").append(com.tycooncraft.economy.Cards.whereText(e.other().substring(at + 3)));
            }
            Component what = Component.translatable("gui.tycooncraft.bank.log." + e.type(), other);
            String amt = (in ? "+" : "−") + Coins.format(e.amount());
            g.drawString(font, font.plainSubstrByWidth(what.getString(), rw - 18 - font.width(amt)), rx + 10, ly, 0xFFC9CED6, false);
            g.drawString(font, amt, rx + rw - 6 - font.width(amt), ly, in ? PLUS : MINUS, false);
        }
    }

    private void drawTransfer(GuiGraphics g, long balance) {
        int lw = 120, rx = cx + lw + 10;
        label(g, "gui.tycooncraft.bank.to", cx, cy);
        label(g, "gui.tycooncraft.bank.send_amount", cx, cy + 32);
        long a = num(sendBox);
        long fee = a > 0 ? Bank.transferFee(a) : 0;
        money(g, Component.translatable("gui.tycooncraft.bank.fee"), fee, cx + 6, cy + 91, lw - 12, MINUS);
        g.fill(cx + 6, cy + 102, cx + lw - 6, cy + 103, LINE);
        money(g, Component.translatable("gui.tycooncraft.bank.total"), a + fee, cx + 6, cy + 107, lw - 12, a + fee > balance ? MINUS : TEXT);
        if (playerButtons.stream().noneMatch(b -> b.visible))
            g.drawString(font, Component.translatable("gui.tycooncraft.bank.nobody"), rx + 6, cy + 20, FAINT, false);
    }

    private void drawAlliance(GuiGraphics g, long balance) {
        int lw = 120, rx = cx + lw + 10, rw = cw - lw - 10;
        BankPayloads.Ally a = ally();
        if (a.name().isEmpty()) {
            g.drawString(font, Component.translatable("gui.tycooncraft.bank.ally.none"), cx, cy, GOLD, false);
            label(g, "gui.tycooncraft.bank.ally.create_label", cx, cy + 20);
            money(g, Component.translatable("gui.tycooncraft.bank.ally.cost"), com.tycooncraft.alliance.Alliances.CREATE_COST, cx, cy + 76, lw, MINUS);
            money(g, Component.translatable("gui.tycooncraft.bank.balance_short"), balance, cx, cy + 87, lw, GOLD);
            if (a.invites().isEmpty()) g.drawString(font, Component.translatable("gui.tycooncraft.bank.ally.no_invites"), rx + 6, cy + 20, FAINT, false);
            for (int i = 0; i < Math.min(5, a.invites().size()); i++)
                g.drawString(font, font.plainSubstrByWidth("⚑ " + a.invites().get(i), rw - 76), rx + 6, cy + 19 + i * 18, TEXT, false);
        } else {
            g.drawString(font, Component.literal("⚑ " + a.name()), cx + 6, cy + 3, GOLD, false);
            g.drawString(font, Component.translatable("gui.tycooncraft.bank.ally.leader", a.leader()), cx + 6, cy + 13, DIM, false);
            if (a.amLeader()) label(g, "gui.tycooncraft.bank.ally.invite_label", cx, cy + 42);
            for (int i = 0; i < a.members().size(); i++) {
                int ry = cy + 17 + i * 12;
                boolean on = i < a.online().size() && a.online().get(i);
                round(g, rx + 6, ry + 1, 5, 5, on ? PLUS : FAINT);
                String n = a.members().get(i) + (a.members().get(i).equals(a.leader()) ? " ★" : "");
                g.drawString(font, font.plainSubstrByWidth(n, rw - 32), rx + 15, ry, on ? TEXT : DIM, false);
            }
        }
        g.drawWordWrap(font, Component.translatable("gui.tycooncraft.bank.ally.info"), cx, cy + 104, lw, FAINT);
    }

    private static String time(long ms) {
        long s = ms / 1000;
        if (s >= 3600) return Component.translatable("gui.tycooncraft.bank.time_hm", s / 3600, (s % 3600) / 60).getString();
        return Component.translatable("gui.tycooncraft.bank.time_ms", s / 60, s % 60).getString();
    }

    private int rowY(int r) {
        return cy + 30 + r * ROW_H;
    }

    private ItemStack drawBrowse(GuiGraphics g, int mx, int my) {
        List<BankPayloads.View> list = views();
        long elapsed = System.currentTimeMillis() - BankClient.lastAt;
        ItemStack hover = ItemStack.EMPTY;
        int px = cx + 128;
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.col_item"), cx + 24, cy + 19, FAINT, false);
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.col_price"), px, cy + 19, FAINT, false);
        Component ct = Component.translatable("gui.tycooncraft.bank.col_time");
        g.drawString(font, ct, cx + cw - 4 - font.width(ct), cy + 19, FAINT, false);
        if (list.isEmpty()) g.drawCenteredString(font, Component.translatable("gui.tycooncraft.bank.empty_house"), cx + cw / 2, cy + 70, FAINT);
        for (int r = 0; r < ROWS; r++) {
            int idx = page * ROWS + r;
            if (idx >= list.size()) break;
            BankPayloads.View v = list.get(idx);
            int ry = rowY(r);
            boolean sel = v.id() == selectedId, hov = mx >= cx && mx < cx + cw && my >= ry && my < ry + ROW_H - 2;
            if (sel) outline(g, cx, ry, cw, ROW_H - 2, GOLD_D, 0xFF2A2618);
            else outline(g, cx, ry, cw, ROW_H - 2, hov ? 0xFF3C4656 : LINE, hov ? CARD2 : CARD);
            g.renderItem(v.item(), cx + 4, ry + 3);
            g.renderItemDecorations(font, v.item(), cx + 4, ry + 3);
            if (mx >= cx + 4 && mx < cx + 20 && my >= ry + 3 && my < ry + 19) hover = v.item();
            g.drawString(font, font.plainSubstrByWidth(v.item().getHoverName().getString(), 100), cx + 24, ry + 3, v.mine() ? GOLD : TEXT, false);
            Component who = Component.translatable(v.mine() ? "gui.tycooncraft.bank.my_listing" : "gui.tycooncraft.bank.seller", v.seller());
            g.drawString(font, font.plainSubstrByWidth(who.getString(), 100), cx + 24, ry + 12, FAINT, false);
            String price = "₩" + Coins.format(v.bid() > 0 ? v.bid() : v.start());
            g.drawString(font, price, px, ry + 3, v.leading() ? PLUS : v.bid() > 0 ? TEXT : DIM, false);
            String sub = v.buyout() > 0 ? Component.translatable("gui.tycooncraft.bank.buyout_short", Coins.format(v.buyout())).getString()
                    : Component.translatable(v.bid() > 0 ? "gui.tycooncraft.bank.bids_on" : "gui.tycooncraft.bank.no_bids").getString();
            g.drawString(font, font.plainSubstrByWidth(sub, cx + cw - 4 - px), px, ry + 12, FAINT, false);   // 아랫줄은 오른쪽 끝까지
            long rem = Math.max(0, v.remainMs() - elapsed);
            String t = time(rem);
            g.drawString(font, t, cx + cw - 4 - font.width(t), ry + 3, rem < 60_000 ? MINUS : DIM, false);   // 남은 시간은 윗줄 오른쪽
        }
        String pg = (page + 1) + "/" + pages();
        g.drawString(font, pg, cx + cw - 25 - font.width(pg) / 2, cy + 143, DIM, false);
        BankPayloads.View sel = selected();
        if (sel != null && !sel.mine()) {
            String hint = Component.translatable("gui.tycooncraft.bank.min_bid", Coins.format(sel.bid() <= 0 ? sel.start() : sel.bid() + Math.max(1, sel.bid() * 5 / 100))).getString();
            g.drawString(font, hint, cx, cy + 127, DIM, false);
        }
        return hover;
    }

    private ItemStack drawSell(GuiGraphics g, int mx, int my, long balance) {
        ItemStack hover = ItemStack.EMPTY;
        label(g, "gui.tycooncraft.bank.pick_item", cx, cy + 19);
        if (minecraft == null || minecraft.player == null) return hover;
        var items = minecraft.player.getInventory().items;
        for (int i = 0; i < 36; i++) {
            int[] p = slotPos(i);
            int sx = cx + p[0], sy = cy + p[1];
            boolean sel = i == selectedSlot;
            round(g, sx, sy, 18, 18, sel ? GOLD : LINE);
            round(g, sx + 1, sy + 1, 16, 16, sel ? 0xFF3A3218 : FIELD);
            ItemStack st = items.get(i);
            if (st.isEmpty()) continue;
            g.renderItem(st, sx + 1, sy + 1);
            g.renderItemDecorations(font, st, sx + 1, sy + 1);
            if (Coins.isCoin(st)) g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xA0101317);
            if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) {
                hover = st;
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x30FFFFFF);
            }
        }
        int sx = cx + 170, sw = cw - 170;
        label(g, "gui.tycooncraft.bank.start", sx, cy + 21);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("gui.tycooncraft.bank.buyout_opt").getString(), sw), sx, cy + 53, DIM, false);
        long start = num(startBox);
        money(g, Component.translatable("gui.tycooncraft.bank.list_fee"), start > 0 ? Bank.listFee(start) : 0, sx, cy + 105, sw, MINUS);
        g.drawString(font, Component.translatable("gui.tycooncraft.bank.sale_cut"), sx, cy + 142, FAINT, false);
        if (selectedSlot >= 0 && selectedSlot < 36 && !items.get(selectedSlot).isEmpty()) {
            ItemStack st = items.get(selectedSlot);
            g.drawString(font, font.plainSubstrByWidth(st.getHoverName().getString() + " ×" + st.getCount(), 162), cx, cy + 112, GOLD, false);
        }
        money(g, Component.translatable("gui.tycooncraft.bank.balance_short"), balance, cx, cy + 142, 162, GOLD);
        return hover;
    }

    /** 가방 3줄(9~35) 위, 핫바(0~8) 아래 (본문 기준) */
    private static int[] slotPos(int i) {
        int row = i < 9 ? 3 : (i - 9) / 9, col = i % 9;
        return new int[]{col * 18, 30 + row * 18 + (i < 9 ? 4 : 0)};
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (tab != 2) return false;
        if (auctionMode == 0) {
            for (int r = 0; r < ROWS; r++) {
                int idx = page * ROWS + r;
                int ry = rowY(r);
                if (idx < views().size() && mx >= cx && mx < cx + cw && my >= ry && my < ry + ROW_H - 2) {
                    BankPayloads.View v = views().get(idx);
                    selectedId = v.id();
                    if (!v.mine()) bidBox.setValue(String.valueOf(v.bid() <= 0 ? v.start() : v.bid() + Math.max(1, v.bid() * 5 / 100)));
                    updateAuctionButtons();
                    return true;
                }
            }
        } else if (minecraft != null && minecraft.player != null) {
            for (int i = 0; i < 36; i++) {
                int[] p = slotPos(i);
                if (mx >= cx + p[0] && mx < cx + p[0] + 18 && my >= cy + p[1] && my < cy + p[1] + 18) {
                    ItemStack st = minecraft.player.getInventory().items.get(i);
                    selectedSlot = st.isEmpty() || Coins.isCoin(st) ? -1 : i;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (tab == 2 && auctionMode == 0) {
            page = (int) Math.max(0, Math.min(pages() - 1, page - Math.signum(sy)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft != null && minecraft.options.keyInventory.matches(key, scan) && !(getFocused() instanceof EditBox)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    /** 자동 시험용: 탭 전환 + 예시 입력 */
    public void demo(int t, int mode) {
        tab = t;
        auctionMode = mode;
        if (t == 0) amountBox.setValue("250000");
        if (t == 1) {
            nameBox.setValue("Bob");
            sendBox.setValue("50000");
        }
        if (t == 2 && mode == 0 && !views().isEmpty()) {
            selectedId = views().get(0).id();
            bidBox.setValue(String.valueOf(views().get(0).bid() <= 0 ? views().get(0).start() : views().get(0).bid() + Math.max(1, views().get(0).bid() * 5 / 100)));
        }
        if (t == 2 && mode == 1) {
            selectedSlot = 19;
            startBox.setValue("20000");
            buyoutBox.setValue("45000");
        }
        statusAt = 0;   // 시험 화면에선 알림을 계속 보이게
        layout();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
