package ru.tapefeeder;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/**
 * AXSION AutoClicker & AutoEat - custom drawn in-game menu (opened by Right Shift by default).
 * Everything is drawn in a fixed 540x300 virtual canvas which is scaled to fit the window.
 */
public class TapeFeederScreen extends Screen {

    // ---------- virtual canvas ----------
    private static final int VW = 540;
    private static final int VH = 300;

    // ---------- palette ----------
    private static final int COL_BORDER = 0xFF253243;
    private static final int COL_WINDOW = 0xFF0D131C;
    private static final int COL_BAR = 0xFF111923;
    private static final int COL_SIDEBAR = 0xFF0B1119;
    private static final int COL_CARD = 0xFF141C27;
    private static final int COL_CARD_BORDER = 0xFF263343;
    private static final int COL_FIELD = 0xFF0A1119;
    private static final int COL_ROW = 0xFF17212E;
    private static final int COL_ROW_HOVER = 0xFF1F2C3D;
    private static final int COL_CYAN = 0xFF43DFDB;
    private static final int COL_CYAN_HOVER = 0xFF6FF3EF;
    private static final int COL_CYAN_DIM = 0xFF2A9E9C;
    private static final int COL_TEXT = 0xFFF2F6FA;
    private static final int COL_TEXT2 = 0xFF9AA7B5;
    private static final int COL_TEXT3 = 0xFF6F7C8A;
    private static final int COL_GREEN = 0xFF3ED07C;
    private static final int COL_RED = 0xFFF05B50;
    private static final int COL_DARK_TEXT = 0xFF06141A;
    private static final int COL_YELLOW = 0xFFF2D25C;

    private static final Identifier FOOD_FULL = Identifier.withDefaultNamespace("hud/food_full");
    private static final Identifier FOOD_EMPTY = Identifier.withDefaultNamespace("hud/food_empty");
    private static final ItemStack ICON_SWORD = new ItemStack(Items.DIAMOND_SWORD);
    private static final ItemStack ICON_APPLE = new ItemStack(Items.GOLDEN_APPLE);

    private static final String[] TABS = {"Главная", "Настройки", "Статистика", "О моде", "Помощь"};

    // ---------- main page layout ----------
    private static final int CLK_X = 88, CLK_Y = 42, CLK_W = 218, CLK_H = 164;
    private static final int EAT_X = 316, EAT_Y = 42, EAT_W = 220, EAT_H = 164;
    private static final int STA_X = 88, STA_Y = 212, STA_W = 218, STA_H = 84;
    private static final int ACT_X = 316, ACT_Y = 212, ACT_W = 220, ACT_H = 84;

    // clicker card controls
    private static final int CLK_TOGGLE_X = CLK_X + CLK_W - 56, CLK_TOGGLE_Y = CLK_Y + 10;
    private static final int CLK_COL_X = CLK_X + 76;                 // 164
    private static final int CLK_STEPPER_Y = 97;
    // eater card controls
    private static final int EAT_TOGGLE_X = EAT_X + EAT_W - 56, EAT_TOGGLE_Y = EAT_Y + 10;
    private static final int EAT_COL_X = EAT_X + 76;                 // 392
    private static final int EAT_COL_W = 136;
    private static final int EAT_SLIDER_Y = 95;
    private static final int EAT_ICONS_Y = 108;
    private static final int EAT_ICON_START_X = EAT_COL_X + 4;       // 396
    private static final int EAT_ICON_SIZE = 11;
    private static final int EAT_ICON_STEP = 13;

    // settings page layout
    private static final int SET_X = 88, SET_Y = 42, SET_W = 448, SET_H = 254;
    private static final int SET_LABEL_X = 104;
    private static final int SET_STEP_X = 300;
    private static final int SET_STEP_BOX_W = 130;

    private float scale = 1f;
    private float offX = 0f;
    private float offY = 0f;
    private int page = 0;
    private boolean draggingThreshold = false;

    public TapeFeederScreen() {
        super(Component.literal("AXSION AutoClicker & AutoEat"));
    }

    @Override
    protected void init() {
        scale = Math.min((this.width - 8f) / VW, (this.height - 8f) / VH);
        if (scale > 2.0f) scale = 2.0f;
        if (scale < 0.3f) scale = 0.3f;
        offX = (this.width - VW * scale) / 2f;
        offY = (this.height - VH * scale) / 2f;
    }

    private double vx(double mouseX) {
        return (mouseX - offX) / scale;
    }

    private double vy(double mouseY) {
        return (mouseY - offY) / scale;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ==================================================================
    // Rendering
    // ==================================================================

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        double mx = vx(mouseX);
        double my = vy(mouseY);

        g.pose().pushMatrix();
        g.pose().translate(offX, offY);
        g.pose().scale(scale, scale);

        drawWindow(g, mx, my);
        switch (page) {
            case 0 -> drawMainPage(g, mx, my);
            case 1 -> drawSettingsPage(g, mx, my);
            case 2 -> drawStatsPage(g, mx, my);
            case 3 -> drawAboutPage(g, mx, my);
            default -> drawHelpPage(g, mx, my);
        }

        g.pose().popMatrix();
    }

    private void drawWindow(GuiGraphics g, double mx, double my) {
        // window body
        g.fill(0, 0, VW, VH, COL_BORDER);
        g.fill(1, 1, VW - 1, VH - 1, COL_WINDOW);

        // top bar
        g.fill(4, 4, VW - 4, 38, COL_BORDER);
        g.fill(5, 5, VW - 5, 37, COL_BAR);

        // logo tile + sword
        box(g, 7, 7, 28, 28, COL_FIELD, COL_BORDER);
        drawItemScaled(g, ICON_SWORD, 8, 8, 1.5f);

        // title
        drawScaledText(g, "AXSION", 42, 7, 2f, COL_TEXT);
        g.drawString(font, "AutoClicker & AutoEat", 43, 27, COL_TEXT2, false);

        // version + close
        String ver = "v1.0.0";
        g.drawString(font, ver, 500 - font.width(ver), 16, COL_TEXT2, false);
        drawClose(g, mx, my);

        // sidebar
        g.fill(4, 42, 82, 296, COL_BORDER);
        g.fill(5, 43, 81, 295, COL_SIDEBAR);
        for (int i = 0; i < TABS.length; i++) {
            int tx = 8, ty = 48 + i * 30, tw = 70, th = 26;
            boolean active = page == i;
            boolean hover = !active && in(mx, my, tx, ty, tw, th);
            int bg = active ? COL_CYAN : (hover ? COL_ROW_HOVER : COL_ROW);
            int border = active ? COL_CYAN_HOVER : (hover ? COL_CYAN_DIM : COL_BORDER);
            int fg = active ? COL_DARK_TEXT : (hover ? COL_TEXT : COL_TEXT2);
            box(g, tx, ty, tw, th, bg, border);
            drawTabIcon(g, i, tx + 6, ty + 8, fg, bg);
            g.drawString(font, TABS[i], tx + 21, ty + 9, fg, false);
        }
        drawCrown(g, 34, 271);
    }

    private void drawClose(GuiGraphics g, double mx, double my) {
        boolean hover = in(mx, my, 506, 8, 26, 26);
        box(g, 506, 8, 26, 26, hover ? 0xFF1A2A33 : COL_FIELD, hover ? COL_CYAN : COL_BORDER);
        int c = hover ? COL_CYAN : COL_TEXT2;
        for (int i = 0; i < 5; i++) {
            g.fill(514 + i, 15 + i, 517 + i, 17 + i, c);
            g.fill(522 - i, 15 + i, 525 - i, 17 + i, c);
        }
    }

    // ---------------- main page ----------------

    private void drawMainPage(GuiGraphics g, double mx, double my) {
        drawClickerCard(g, mx, my);
        drawEaterCard(g, mx, my);
        drawStatusCard(g);
        drawActionsCard(g, mx, my);
    }

    private void drawClickerCard(GuiGraphics g, double mx, double my) {
        card(g, CLK_X, CLK_Y, CLK_W, CLK_H);
        g.renderItem(ICON_SWORD, CLK_X + 8, CLK_Y + 8);
        g.drawString(font, "АвтоКликер", CLK_X + 28, CLK_Y + 8, COL_TEXT, false);
        g.drawString(font, "Авто-клик по прицелу", CLK_X + 28, CLK_Y + 20, COL_TEXT2, false);
        drawToggle(g, CLK_TOGGLE_X, CLK_TOGGLE_Y, TapeFeeder.isClickEnabled());

        // big sword artwork
        drawItemScaled(g, ICON_SWORD, CLK_X + 12, CLK_Y + 42, 3f);

        int x0 = CLK_COL_X;
        g.drawString(font, "Интервал:", x0, CLK_Y + 44, COL_TEXT2, false);
        drawStepper(g, mx, my, x0, CLK_STEPPER_Y, 90, TapeFeeder.delayBoxText());

        drawCheckbox(g, mx, my, x0, CLK_Y + 84, "Только с мечом", TapeFeeder.isSwordOnly());
        g.drawString(font, "Клик в точку прицела", x0, CLK_Y + 104, COL_TEXT3, false);
        g.drawString(font, "Камера не двигается", x0, CLK_Y + 116, COL_TEXT3, false);

        drawButton(g, mx, my, CLK_X + 8, CLK_Y + 136, 98, 20, "Запустить", true);
        drawButton(g, mx, my, CLK_X + 112, CLK_Y + 136, 98, 20, "Остановить", false);
    }

    private void drawEaterCard(GuiGraphics g, double mx, double my) {
        card(g, EAT_X, EAT_Y, EAT_W, EAT_H);
        g.renderItem(ICON_APPLE, EAT_X + 8, EAT_Y + 8);
        g.drawString(font, "АвтоЕда", EAT_X + 28, EAT_Y + 8, COL_TEXT, false);
        g.drawString(font, "Авто-еда при голоде", EAT_X + 28, EAT_Y + 20, COL_TEXT2, false);
        drawToggle(g, EAT_TOGGLE_X, EAT_TOGGLE_Y, TapeFeeder.isEatEnabled());

        // big apple artwork
        drawItemScaled(g, ICON_APPLE, EAT_X + 12, EAT_Y + 40, 3f);

        int x0 = EAT_COL_X;
        int threshold = TapeFeeder.getThresholdShanks();
        g.drawString(font, "Порог еды: ", x0, EAT_Y + 38, COL_TEXT2, false);
        g.drawString(font, threshold + " из 10", x0 + font.width("Порог еды: "), EAT_Y + 38, COL_YELLOW, false);

        // slider
        drawSlider(g, x0, EAT_SLIDER_Y, EAT_COL_W, (threshold - 1) / 8f);

        // hunger icons row
        for (int i = 0; i < 10; i++) {
            int ix = EAT_ICON_START_X + i * EAT_ICON_STEP;
            Identifier sprite = i < threshold ? FOOD_FULL : FOOD_EMPTY;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, ix, EAT_ICONS_Y, EAT_ICON_SIZE, EAT_ICON_SIZE);
            if (in(mx, my, ix, EAT_ICONS_Y, EAT_ICON_SIZE, EAT_ICON_SIZE)) {
                g.renderOutline(ix - 1, EAT_ICONS_Y - 1, EAT_ICON_SIZE + 2, EAT_ICON_SIZE + 2, 0xFFFFFFFF);
            }
        }

        drawCheckbox(g, mx, my, x0, EAT_Y + 86, "Брать еду из хотбара", TapeFeeder.isAutoSwitchFood());
        g.drawString(font, "Вторая рука: да", x0, EAT_Y + 104, COL_TEXT3, false);

        drawButton(g, mx, my, EAT_X + 8, EAT_Y + 136, 100, 20, "Запустить", true);
        drawButton(g, mx, my, EAT_X + 112, EAT_Y + 136, 100, 20, "Остановить", false);
    }

    private void drawStatusCard(GuiGraphics g) {
        card(g, STA_X, STA_Y, STA_W, STA_H);
        drawBarsIcon(g, STA_X + 8, STA_Y + 7, COL_CYAN);
        g.drawString(font, "Статус", STA_X + 24, STA_Y + 8, COL_TEXT, false);

        int labelX = STA_X + 16;   // 104
        int valueX = STA_X + 98;   // 186

        drawStatusRow(g, STA_Y + 26, labelX, valueX, "АвтоКликер:", TapeFeeder.isClickEnabled(), "Работает", "Не запущен");
        drawStatusRow(g, STA_Y + 40, labelX, valueX, "АвтоЕда:", TapeFeeder.isEatEnabled(), "Работает", "Не запущена");

        fillCircle(g, labelX + 3, STA_Y + 58, 3, COL_TEXT2);
        g.fill(labelX + 2, STA_Y + 55, labelX + 4, STA_Y + 58, COL_TEXT2);
        g.fill(labelX + 4, STA_Y + 57, labelX + 5, STA_Y + 59, COL_TEXT2);
        g.drawString(font, "Время работы:", labelX, STA_Y + 54, COL_TEXT2, false);
        g.drawString(font, formatTime(TapeFeeder.getWorkingTicks()), valueX, STA_Y + 54, COL_TEXT, false);
    }

    private void drawStatusRow(GuiGraphics g, int y, int labelX, int valueX, String label, boolean on, String onText, String offText) {
        fillCircle(g, labelX + 3, y + 4, 3, on ? COL_GREEN : COL_RED);
        g.drawString(font, label, labelX, y, COL_TEXT2, false);
        g.drawString(font, on ? onText : offText, valueX, y, on ? COL_GREEN : COL_RED, false);
    }

    private void drawActionsCard(GuiGraphics g, double mx, double my) {
        card(g, ACT_X, ACT_Y, ACT_W, ACT_H);
        drawGearIcon(g, ACT_X + 8, ACT_Y + 7, COL_CYAN);
        g.drawString(font, "Быстрые действия", ACT_X + 24, ACT_Y + 8, COL_TEXT, false);

        drawButton(g, mx, my, ACT_X + 8, ACT_Y + 24, 98, 20, "Запустить всё", true);
        drawButton(g, mx, my, ACT_X + 112, ACT_Y + 24, 100, 20, "Остановить всё", false);
        drawButton(g, mx, my, ACT_X + 8, ACT_Y + 48, 98, 20, "Сброс настроек", false);
        drawButton(g, mx, my, ACT_X + 112, ACT_Y + 48, 100, 20, "Сохранить", false);
    }

    // ---------------- settings page ----------------

    private void drawSettingsPage(GuiGraphics g, double mx, double my) {
        card(g, SET_X, SET_Y, SET_W, SET_H);
        drawGearIcon(g, SET_X + 8, SET_Y + 7, COL_CYAN);
        g.drawString(font, "Настройки", SET_X + 24, SET_Y + 8, COL_TEXT, false);
        g.drawString(font, "Всё сохраняется автоматически", SET_X + SET_W - 8 - font.width("Всё сохраняется автоматически"),
                SET_Y + 8, COL_TEXT3, false);

        // row 1: click interval
        g.drawString(font, "Интервал клика:", SET_LABEL_X, 83, COL_TEXT2, false);
        drawStepper(g, mx, my, SET_STEP_X, 78, SET_STEP_BOX_W, TapeFeeder.delayShortText());

        // row 2: eat threshold
        g.drawString(font, "Порог еды:", SET_LABEL_X, 109, COL_TEXT2, false);
        drawStepper(g, mx, my, SET_STEP_X, 104, SET_STEP_BOX_W, TapeFeeder.getThresholdShanks() + " из 10");

        // checkboxes
        drawCheckbox(g, mx, my, SET_LABEL_X, 130, "Только с мечом", TapeFeeder.isSwordOnly());
        drawCheckbox(g, mx, my, SET_LABEL_X, 150, "Авто-выбор еды из хотбара", TapeFeeder.isAutoSwitchFood());
        drawCheckbox(g, mx, my, SET_LABEL_X, 170, "Не ставить на паузу при сворачивании", TapeFeeder.isDisablePauseOnLostFocus());
        drawCheckbox(g, mx, my, SET_LABEL_X, 190, "Отладка (debug)", TapeFeeder.isDebug());

        // row: eat cooldown
        g.drawString(font, "Задержка после еды:", SET_LABEL_X, 215, COL_TEXT2, false);
        int cd = TapeFeeder.getEatCooldownTicks();
        String cdText = cd + " тиков (" + String.format(Locale.ROOT, "%.2f", cd / 20.0) + " с)";
        drawStepper(g, mx, my, SET_STEP_X, 210, SET_STEP_BOX_W, cdText);

        drawButton(g, mx, my, SET_LABEL_X, 266, 200, 20, "Сбросить настройки", false);
        drawButton(g, mx, my, SET_X + SET_W - 8 - 208, 266, 208, 20, "Сохранить настройки", true);
    }

    // ---------------- stats page ----------------

    private void drawStatsPage(GuiGraphics g, double mx, double my) {
        card(g, SET_X, SET_Y, SET_W, SET_H);
        drawBarsIcon(g, SET_X + 8, SET_Y + 7, COL_CYAN);
        g.drawString(font, "Статистика", SET_X + 24, SET_Y + 8, COL_TEXT, false);

        String time = formatTime(TapeFeeder.getWorkingTicks());
        int tw = font.width(time) * 2;
        drawScaledText(g, time, SET_X + (SET_W - tw) / 2, 76, 2f, COL_CYAN);

        int labelX = SET_X + 40;
        int valueX = SET_X + 290;
        drawStatRow(g, 126, labelX, valueX, "Кликов сделано:", String.valueOf(TapeFeeder.getStatClicks()));
        drawStatRow(g, 148, labelX, valueX, "Еды съедено:", String.valueOf(TapeFeeder.getStatEaten()));
        drawStatRow(g, 170, labelX, valueX, "Авто-клик:", TapeFeeder.isClickEnabled() ? "запущен" : "остановлен");
        drawStatRow(g, 192, labelX, valueX, "Авто-еда:", TapeFeeder.isEatEnabled() ? "запущена" : "остановлена");

        g.drawString(font, "Время работы считается, пока включён клик или еда (в мире, без открытых меню).",
                labelX, 222, COL_TEXT3, false);

        drawButton(g, mx, my, SET_X + (SET_W - 220) / 2, 266, 220, 20, "Сбросить статистику", false);
    }

    private void drawStatRow(GuiGraphics g, int y, int labelX, int valueX, String label, String value) {
        g.drawString(font, label, labelX, y, COL_TEXT2, false);
        g.drawString(font, value, valueX, y, COL_TEXT, false);
    }

    // ---------------- about / help pages ----------------

    private void drawAboutPage(GuiGraphics g, double mx, double my) {
        card(g, SET_X, SET_Y, SET_W, SET_H);
        g.renderItem(ICON_SWORD, SET_X + 8, SET_Y + 8);
        g.drawString(font, "О моде", SET_X + 28, SET_Y + 8, COL_TEXT, false);

        int x = SET_X + 20;
        int y = SET_Y + 34;
        g.drawString(font, "AXSION AutoClicker & AutoEat", x, y, COL_CYAN, false);
        y += 14;
        g.drawString(font, "Версия 1.0.0  •  Minecraft 1.21.11  •  Fabric Loader 0.20.1", x, y, COL_TEXT2, false);
        y += 22;
        String[] lines = {
                "• Авто-клик ровно в точку прицела: меч ~1.6 удара/с (по кулдауну оружия)",
                "• Камера и игрок не двигаются; клик идёт даже если мобов нет",
                "• Авто-еда: самая сытная еда из хотбара (слот возвращается) или из второй руки",
                "• Порог еды — в иконках голода из 10 (например 7 из 10)",
                "• Работает, когда окно свёрнуто или не в фокусе",
                "• Один jar, Fabric API не требуется; команды /tapefeeder ...",
        };
        for (String line : lines) {
            g.drawString(font, line, x, y, COL_TEXT, false);
            y += 16;
        }
        y += 8;
        g.drawString(font, "Меню: Right Shift (меняется в Настройки → Управление → Клавиши)", x, y, COL_TEXT2, false);
    }

    private void drawHelpPage(GuiGraphics g, double mx, double my) {
        card(g, SET_X, SET_Y, SET_W, SET_H);
        fillCircle(g, SET_X + 13, SET_Y + 12, 5, COL_CYAN);
        g.drawString(font, "?", SET_X + 11, SET_Y + 8, COL_DARK_TEXT, false);
        g.drawString(font, "Помощь", SET_X + 24, SET_Y + 8, COL_TEXT, false);

        int x = SET_X + 20;
        int y = SET_Y + 32;
        String[] lines = {
                "Right Shift — открыть / закрыть это меню (переназначается в Управлении)",
                "F8 — всё вкл/выкл   •   F9 — авто-еда   •   F10 — авто-клик",
                "",
                "/tapefeeder click start|stop — только авто-клик",
                "/tapefeeder eat start|stop — только авто-еда",
                "/tapefeeder start|stop — включить / выключить всё",
                "/tapefeeder status — текущее состояние",
                "/tapefeeder delay <0|тики|0.7s> — интервал клика (0 = скорость атаки)",
                "/tapefeeder threshold <1-9> — порог еды в иконках голода из 10",
                "/tapefeeder reload — перечитать конфиг",
                "",
                "Стой с мечом в основной руке; еда — в хотбаре или во второй руке.",
                "Пока открыто меню или чат, клики и еда приостановлены.",
        };
        for (String line : lines) {
            int color = line.startsWith("/") || line.startsWith("F8") || line.startsWith("Right") ? COL_TEXT : COL_TEXT2;
            g.drawString(font, line, x, y, color, false);
            y += 14;
        }
    }

    // ==================================================================
    // Custom controls
    // ==================================================================

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        box(g, x, y, w, h, COL_CARD, COL_CARD_BORDER);
    }

    private void box(GuiGraphics g, int x, int y, int w, int h, int bg, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
    }

    private void drawButton(GuiGraphics g, double mx, double my, int x, int y, int w, int h, String text, boolean primary) {
        boolean hover = in(mx, my, x, y, w, h);
        int bg, border, fg;
        if (primary) {
            bg = hover ? COL_CYAN_HOVER : COL_CYAN;
            border = 0xFFA6FAF7;
            fg = COL_DARK_TEXT;
        } else {
            bg = hover ? COL_ROW_HOVER : COL_ROW;
            border = hover ? COL_CYAN_DIM : COL_BORDER;
            fg = hover ? COL_TEXT : 0xFFD5DEE8;
        }
        box(g, x, y, w, h, bg, border);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, fg);
    }

    private void drawToggle(GuiGraphics g, int x, int y, boolean on) {
        box(g, x, y, 46, 16, COL_FIELD, on ? COL_CYAN : 0xFF3B4757);
        if (on) {
            g.drawString(font, "Вкл", x + 6, y + 4, COL_CYAN, false);
            fillCircle(g, x + 37, y + 8, 5, COL_CYAN);
        } else {
            fillCircle(g, x + 9, y + 8, 5, 0xFF5A6878);
            g.drawString(font, "Выкл", x + 17, y + 4, COL_TEXT2, false);
        }
    }

    private void drawCheckbox(GuiGraphics g, double mx, double my, int x, int y, String label, boolean checked) {
        boolean hover = in(mx, my, x, y, 15 + font.width(label), 12);
        box(g, x, y, 10, 10, checked ? COL_CYAN : COL_FIELD, checked ? COL_CYAN_HOVER : (hover ? COL_CYAN_DIM : 0xFF3A4A5C));
        if (checked) {
            g.fill(x + 2, y + 5, x + 4, y + 7, COL_DARK_TEXT);
            g.fill(x + 4, y + 6, x + 6, y + 8, COL_DARK_TEXT);
            g.fill(x + 6, y + 3, x + 8, y + 6, COL_DARK_TEXT);
        }
        g.drawString(font, label, x + 15, y + 1, hover ? COL_TEXT : 0xFFE0E8F0, false);
    }

    /** [-] [ value ] [+] ; value box is centered for the given total width. */
    private void drawStepper(GuiGraphics g, double mx, double my, int x, int y, int boxW, String value) {
        int nav = 18;
        smallButton(g, mx, my, x, y, nav, 16, "-");
        box(g, x + nav + 2, y, boxW, 16, COL_FIELD, COL_CARD_BORDER);
        g.drawCenteredString(font, value, x + nav + 2 + boxW / 2, y + 4, COL_YELLOW);
        smallButton(g, mx, my, x + nav + 2 + boxW + 2, y, nav, 16, "+");
    }

    private void smallButton(GuiGraphics g, double mx, double my, int x, int y, int w, int h, String text) {
        boolean hover = in(mx, my, x, y, w, h);
        box(g, x, y, w, h, hover ? COL_ROW_HOVER : COL_ROW, hover ? COL_CYAN : COL_BORDER);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, hover ? COL_CYAN : COL_TEXT);
    }

    private void drawSlider(GuiGraphics g, int x, int y, int w, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int h = 6;
        int kx = x + 1 + Math.round(t * (w - 9));
        box(g, x, y, w, h, COL_FIELD, COL_CARD_BORDER);
        g.fill(x + 1, y + 1, kx + 3, y + h - 1, COL_CYAN);
        g.fill(kx, y - 4, kx + 7, y + h + 4, 0xFF0A1119);
        g.fill(kx + 1, y - 3, kx + 6, y + h + 3, COL_CYAN);
        g.fill(kx + 2, y - 2, kx + 5, y - 1, COL_CYAN_HOVER);
    }

    // ==================================================================
    // Pixel icons
    // ==================================================================

    private void fillCircle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.floor(Math.sqrt(r * r - dy * dy + 0.25));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private void drawTabIcon(GuiGraphics g, int idx, int x, int y, int color, int bg) {
        switch (idx) {
            case 0 -> { // house
                g.fill(x + 3, y, x + 7, y + 1, color);
                g.fill(x + 2, y + 1, x + 8, y + 2, color);
                g.fill(x + 1, y + 2, x + 9, y + 3, color);
                g.fill(x, y + 3, x + 10, y + 4, color);
                g.fill(x + 1, y + 4, x + 9, y + 9, color);
                g.fill(x + 4, y + 6, x + 6, y + 9, bg);
            }
            case 1 -> { // gear
                fillCircle(g, x + 5, y + 5, 4, color);
                g.fill(x + 4, y, x + 6, y + 2, color);
                g.fill(x + 4, y + 8, x +6, y + 10, color);
                g.fill(x, y + 4, x + 2, y + 6, color);
                g.fill(x + 8, y + 4, x + 10, y + 6, color);
                fillCircle(g, x + 5, y + 5, 2, bg);
            }
            case 2 -> { // bars
                g.fill(x, y + 6, x + 3, y + 10, color);
                g.fill(x + 4, y + 3, x + 7, y + 10, color);
                g.fill(x + 8, y, x + 11, y + 10, color);
            }
            case 3 -> { // info
                fillCircle(g, x + 5, y + 5, 5, color);
                g.fill(x + 4, y + 2, x + 6, y + 3, bg);
                g.fill(x + 4, y + 4, x + 6, y + 8, bg);
            }
            default -> { // help
                fillCircle(g, x + 5, y + 5, 5, color);
                g.fill(x + 3, y + 2, x + 7, y + 3, bg);
                g.fill(x + 6, y + 3, x + 8, y + 5, bg);
                g.fill(x + 4, y + 5, x + 6, y + 6, bg);
                g.fill(x + 4, y + 7, x + 6, y + 8, bg);
            }
        }
    }

    private void drawBarsIcon(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y + 6, x + 3, y + 10, color);
        g.fill(x + 4, y + 3, x + 7, y + 10, color);
        g.fill(x + 8, y, x + 11, y + 10, color);
    }

    private void drawGearIcon(GuiGraphics g, int x, int y, int color) {
        fillCircle(g, x + 5, y + 5, 4, color);
        g.fill(x + 4, y - 1, x + 6, y + 1, color);
        g.fill(x + 4, y + 9, x + 6, y + 11, color);
        g.fill(x - 1, y + 4, x + 1, y + 6, color);
        g.fill(x + 9, y + 4, x + 11, y + 6, color);
        fillCircle(g, x + 5, y + 5, 2, COL_CARD);
    }

    private void drawCrown(GuiGraphics g, int x, int y) {
        int c = COL_CYAN_DIM;
        g.fill(x, y + 5, x + 18, y + 11, c);
        g.fill(x + 1, y + 3, x + 4, y + 6, c);
        g.fill(x + 7, y, x + 11, y + 6, c);
        g.fill(x + 14, y + 3, x + 17, y + 6, c);
        g.fill(x + 2, y + 2, x + 3, y + 4, COL_CYAN);
        g.fill(x + 8, y - 1, x + 10, y + 1, COL_CYAN);
        g.fill(x + 15, y + 2, x + 16, y + 4, COL_CYAN);
    }

    // ==================================================================
    // Text / item helpers
    // ==================================================================

    private void drawScaledText(GuiGraphics g, String text, int x, int y, float s, int color) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(s, s);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void drawItemScaled(GuiGraphics g, ItemStack stack, int x, int y, float s) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(s, s);
        g.renderItem(stack, 0, 0);
        g.pose().popMatrix();
    }

    private static String formatTime(long ticks) {
        long total = ticks / 20L;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60);
    }

    // ==================================================================
    // Input
    // ==================================================================

    private void updateThresholdFromMouse(double mx) {
        float t = (float) ((mx - (EAT_COL_X + 4)) / (EAT_COL_W - 9));
        t = Math.max(0f, Math.min(1f, t));
        TapeFeeder.setThresholdShanks(1 + Math.round(t * 8f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = vx(event.x());
        double my = vy(event.y());

        if (in(mx, my, 506, 8, 26, 26)) {
            this.onClose();
            return true;
        }
        for (int i = 0; i < TABS.length; i++) {
            if (in(mx, my, 8, 48 + i * 30, 70, 26)) {
                page = i;
                draggingThreshold = false;
                return true;
            }
        }
        if (page == 0 && clickMainPage(mx, my)) return true;
        if (page == 1 && clickSettingsPage(mx, my)) return true;
        if (page == 2 && in(mx, my, SET_X + (SET_W - 220) / 2, 266, 220, 20)) {
            TapeFeeder.resetStats();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickMainPage(double mx, double my) {
        // clicker card
        if (in(mx, my, CLK_TOGGLE_X, CLK_TOGGLE_Y, 46, 16)) {
            TapeFeeder.setClickEnabled(!TapeFeeder.isClickEnabled());
            return true;
        }
        if (in(mx, my, CLK_COL_X, CLK_STEPPER_Y, 18, 16)) {
            TapeFeeder.stepDelay(-1);
            return true;
        }
        if (in(mx, my, CLK_COL_X + 112, CLK_STEPPER_Y, 18, 16)) {
            TapeFeeder.stepDelay(1);
            return true;
        }
        if (in(mx, my, CLK_COL_X, CLK_Y + 82, 134, 14)) {
            TapeFeeder.setSwordOnly(!TapeFeeder.isSwordOnly());
            return true;
        }
        if (in(mx, my, CLK_X + 8, CLK_Y + 136, 98, 20)) {
            TapeFeeder.setClickEnabled(true);
            return true;
        }
        if (in(mx, my, CLK_X + 112, CLK_Y + 136, 98, 20)) {
            TapeFeeder.setClickEnabled(false);
            return true;
        }

        // eater card
        if (in(mx, my, EAT_TOGGLE_X, EAT_TOGGLE_Y, 46, 16)) {
            TapeFeeder.setEatEnabled(!TapeFeeder.isEatEnabled());
            return true;
        }
        if (in(mx, my, EAT_COL_X, EAT_SLIDER_Y - 5, EAT_COL_W, 16)) {
            draggingThreshold = true;
            updateThresholdFromMouse(mx);
            return true;
        }
        for (int i = 0; i < 10; i++) {
            if (in(mx, my, EAT_ICON_START_X + i * EAT_ICON_STEP, EAT_ICONS_Y, EAT_ICON_SIZE, EAT_ICON_SIZE)) {
                TapeFeeder.setThresholdShanks(Math.min(i + 1, 9));
                return true;
            }
        }
        if (in(mx, my, EAT_COL_X, EAT_Y + 84, EAT_COL_W, 14)) {
            TapeFeeder.setAutoSwitchFood(!TapeFeeder.isAutoSwitchFood());
            return true;
        }
        if (in(mx, my, EAT_X + 8, EAT_Y + 136, 100, 20)) {
            TapeFeeder.setEatEnabled(true);
            return true;
        }
        if (in(mx, my, EAT_X + 112, EAT_Y + 136, 100, 20)) {
            TapeFeeder.setEatEnabled(false);
            return true;
        }

        // quick actions
        if (in(mx, my, ACT_X + 8, ACT_Y + 24, 98, 20)) {
            TapeFeeder.setClickEnabled(true);
            TapeFeeder.setEatEnabled(true);
            return true;
        }
        if (in(mx, my, ACT_X + 112, ACT_Y + 24, 100, 20)) {
            TapeFeeder.setClickEnabled(false);
            TapeFeeder.setEatEnabled(false);
            return true;
        }
        if (in(mx, my, ACT_X + 8, ACT_Y + 48, 98, 20)) {
            TapeFeeder.resetSettings();
            return true;
        }
        if (in(mx, my, ACT_X + 112, ACT_Y + 48, 100, 20)) {
            TapeFeeder.saveSettings();
            return true;
        }
        return false;
    }

    private boolean clickSettingsPage(double mx, double my) {
        int plusX = SET_STEP_X + 18 + 2 + SET_STEP_BOX_W + 2; // 454
        if (in(mx, my, SET_STEP_X, 78, 18, 16)) {
            TapeFeeder.stepDelay(-1);
            return true;
        }
        if (in(mx, my, plusX, 78, 18, 16)) {
            TapeFeeder.stepDelay(1);
            return true;
        }
        if (in(mx, my, SET_STEP_X, 104, 18, 16)) {
            TapeFeeder.stepThreshold(-1);
            return true;
        }
        if (in(mx, my, plusX, 104, 18, 16)) {
            TapeFeeder.stepThreshold(1);
            return true;
        }
        if (in(mx, my, SET_LABEL_X, 128, 320, 14)) {
            TapeFeeder.setSwordOnly(!TapeFeeder.isSwordOnly());
            return true;
        }
        if (in(mx, my, SET_LABEL_X, 148, 320, 14)) {
            TapeFeeder.setAutoSwitchFood(!TapeFeeder.isAutoSwitchFood());
            return true;
        }
        if (in(mx, my, SET_LABEL_X, 168, 380, 14)) {
            TapeFeeder.setDisablePauseOnLostFocus(!TapeFeeder.isDisablePauseOnLostFocus());
            return true;
        }
        if (in(mx, my, SET_LABEL_X, 188, 320, 14)) {
            TapeFeeder.setDebug(!TapeFeeder.isDebug());
            return true;
        }
        if (in(mx, my, SET_STEP_X, 210, 18, 16)) {
            TapeFeeder.stepEatCooldown(-2);
            return true;
        }
        if (in(mx, my, plusX, 210, 18, 16)) {
            TapeFeeder.stepEatCooldown(2);
            return true;
        }
        if (in(mx, my, SET_LABEL_X, 266, 200, 20)) {
            TapeFeeder.resetSettings();
            return true;
        }
        if (in(mx, my, SET_X + SET_W - 8 - 208, 266, 208, 20)) {
            TapeFeeder.saveSettings();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingThreshold) {
            if (page == 0) {
                updateThresholdFromMouse(vx(event.x()));
            }
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            draggingThreshold = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
