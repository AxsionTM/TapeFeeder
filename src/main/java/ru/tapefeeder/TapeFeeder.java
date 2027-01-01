package ru.tapefeeder;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;
import ru.tapefeeder.mixin.MinecraftAccessor;

import java.util.Locale;

/**
 * TapeFeeder = TapeMouse (auto clicker at the crosshair) + Auto Feeder (auto eat).
 *
 * Two independent parts, each started/stopped separately:
 *   /TapeFeeder click start|stop   - auto click only
 *   /TapeFeeder eat start|stop     - auto eat only
 *   /TapeFeeder start|stop         - both
 * After joining a world both parts are OFF until started by a command (or F8/F9/F10).
 *
 * Auto click: calls vanilla's left-click handler (Minecraft#startAttack) when the
 * weapon attack cooldown is full - the player does NOT turn, aim or move. It clicks
 * at the crosshair point, even when there is no mob (swing at air). Sword = ~1.6 hits/sec.
 *
 * Auto eat: when hunger <= threshold (default 14) takes the best food from the hotbar
 * (switching the slot and restoring it afterwards) or from the offhand, eats it and
 * pauses clicking while eating.
 */
public class TapeFeeder implements ClientModInitializer {

    public static final String MOD_ID = "tapefeeder";
    private static final String LOG = "[TapeFeeder] ";

    private static Config cfg = new Config();

    private static KeyMapping keyToggleAll;
    private static KeyMapping keyToggleAttack;
    private static KeyMapping keyToggleEat;
    private static KeyMapping keyMenu;   // registered in Options (Controls) via OptionsMixin, default = Right Shift

    // Both parts are OFF after joining a world; commands/hotkeys turn them on.
    private static boolean attackEnabled = false;
    private static boolean eatEnabled = false;
    private static boolean worldActive = false;

    // ---- auto click state ----
    private static int attackTimer = 0;

    // ---- auto eat state ----
    private static final int EAT_IDLE = 0;
    private static final int EAT_USING = 1;
    private static int eatState = EAT_IDLE;
    private static int eatCooldown = 0;
    private static int eatTimeout = 0;
    private static boolean eatKeyHeld = false;
    private static boolean eatSwitchedSlot = false;
    private static int eatPrevSlot = -1;

    // ---- stats (shown in GUI) ----
    private static long workingTicks = 0;
    private static long statClicks = 0;
    private static long statEaten = 0;

    // ---- debug ----
    private static int debugTicker = 0;

    @Override
    public void onInitializeClient() {
        cfg = Config.load();
        attackEnabled = false;
        eatEnabled = false;

        // KeyMapping registers itself in the vanilla key map, so no Fabric API is needed.
        keyToggleAll = new KeyMapping("key.tapefeeder.toggle_all", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8, KeyMapping.Category.MISC);
        keyToggleAttack = new KeyMapping("key.tapefeeder.toggle_attack", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F10, KeyMapping.Category.MISC);
        keyToggleEat = new KeyMapping("key.tapefeeder.toggle_eat", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F9, KeyMapping.Category.MISC);
        keyMenu = menuKey();

        System.out.println(LOG + "loaded (click: " + delayText() + ", eat threshold "
                + cfg.eatThresholdShanks + "/10). Config: " + Config.path());
    }

    /**
     * Opens the GUI. Also called very early from OptionsMixin (before mod initializers)
     * so the keybind is present in Options.keyMappings and shows up in Controls (Key Binds).
     * Default key: Right Shift, category "TapeFeeder".
     */
    public static KeyMapping menuKey() {
        if (keyMenu == null) {
            KeyMapping.Category category = KeyMapping.Category.register(
                    Identifier.fromNamespaceAndPath(MOD_ID, "general"));
            keyMenu = new KeyMapping("key.tapefeeder.menu", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        }
        return keyMenu;
    }

    // ---- API for the GUI screen ----

    public static boolean isClickEnabled() {
        return attackEnabled;
    }

    public static boolean isEatEnabled() {
        return eatEnabled;
    }

    public static void setClickEnabled(boolean on) {
        attackEnabled = on;
        attackTimer = 0;
    }

    public static void setEatEnabled(boolean on) {
        eatEnabled = on;
        if (!on) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) cancelEating(mc, mc.player);
        }
    }

    public static int getThresholdShanks() {
        return cfg.eatThresholdShanks;
    }

    public static boolean isSwordOnly() {
        return cfg.swordOnly;
    }

    public static void setSwordOnly(boolean on) {
        cfg.swordOnly = on;
        Config.save(cfg);
    }

    public static boolean isAutoSwitchFood() {
        return cfg.autoSwitchFood;
    }

    public static void setAutoSwitchFood(boolean on) {
        cfg.autoSwitchFood = on;
        Config.save(cfg);
    }

    public static boolean isDisablePauseOnLostFocus() {
        return cfg.disablePauseOnLostFocus;
    }

    public static void setDisablePauseOnLostFocus(boolean on) {
        cfg.disablePauseOnLostFocus = on;
        Config.save(cfg);
    }

    public static boolean isDebug() {
        return cfg.debug;
    }

    public static void setDebug(boolean on) {
        cfg.debug = on;
        Config.save(cfg);
    }

    public static int getEatCooldownTicks() {
        return cfg.eatCooldownTicks;
    }

    public static void stepEatCooldown(int delta) {
        cfg.eatCooldownTicks = Math.max(0, Math.min(40, cfg.eatCooldownTicks + delta));
        Config.save(cfg);
    }

    public static void resetSettings() {
        cfg = new Config();
        Config.save(cfg);
        attackTimer = 0;
    }

    public static void saveSettings() {
        Config.save(cfg);
    }

    public static long getWorkingTicks() {
        return workingTicks;
    }

    public static long getStatClicks() {
        return statClicks;
    }

    public static long getStatEaten() {
        return statEaten;
    }

    public static void resetStats() {
        workingTicks = 0;
        statClicks = 0;
        statEaten = 0;
    }

    public static void stepThreshold(int delta) {
        int v = cfg.eatThresholdShanks + delta;
        if (v > 9) v = 1;
        if (v < 1) v = 9;
        setThresholdShanks(v);
    }

    public static void setThresholdShanks(int value) {
        cfg.eatThresholdShanks = Math.max(1, Math.min(9, value));
        Config.save(cfg);
    }

    static final int[] DELAY_PRESETS = {0, 14, 20, 26, 32, 40}; // auto, 0.7s, 1.0s, 1.3s, 1.6s, 2.0s

    public static void stepDelay(int dir) {
        int cur = cfg.attackDelayTicks;
        int idx = 0;
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < DELAY_PRESETS.length; i++) {
            int d = Math.abs(DELAY_PRESETS[i] - cur);
            if (d < best) {
                best = d;
                idx = i;
            }
        }
        idx = (idx + (dir >= 0 ? 1 : -1) + DELAY_PRESETS.length) % DELAY_PRESETS.length;
        cfg.attackDelayTicks = DELAY_PRESETS[idx];
        Config.save(cfg);
    }

    /** Called from MinecraftMixin at the end of every client tick. */
    public static void onClientTick(Minecraft mc) {
        if (mc.options == null) return;

        // Keep singleplayer running while the window is not focused.
        if (cfg.disablePauseOnLostFocus) {
            mc.options.pauseOnLostFocus = false;
        }

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            resetEating(mc);
            attackTimer = 0;
            worldActive = false;
            attackEnabled = false;
            eatEnabled = false;
            return;
        }

        // GUI hotkey (rebindable in Options -> Controls -> Key Binds, category TapeFeeder)
        while (keyMenu.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new TapeFeederScreen());
            }
        }

        handleHotkeys(mc, player);

        // Never automate while a screen/menu/chat or an overlay is open.
        if (mc.screen != null || mc.getOverlay() != null) {
            cancelEating(mc, player);
            return;
        }

        if (!worldActive) {
            worldActive = true;
            attackTimer = 0;
            showStatus(player, "готов");
        }

        if (!player.isAlive() || player.isSpectator()) {
            cancelEating(mc, player);
            return;
        }

        if (attackEnabled || eatEnabled) {
            workingTicks++;
        }

        if (cfg.debug && (debugTicker++ % 20 == 0)) {
            System.out.println(LOG + "[debug] tick: click=" + attackEnabled + " eat=" + eatEnabled
                    + " using=" + player.isUsingItem() + " eatState=" + eatState + " timer=" + attackTimer
                    + " food=" + player.getFoodData().getFoodLevel()
                    + " slot=" + player.getInventory().getSelectedSlot()
                    + " yaw=" + player.getYRot() + " pitch=" + player.getXRot()
                    + " screen=" + (mc.screen != null) + " overlay=" + (mc.getOverlay() != null)
                    + " focused=" + mc.isWindowActive());
        }

        tickAutoEat(mc, player);
        tickAutoAttack(mc, player);
    }

    // ------------------------------------------------------------------
    // Client-side commands:
    //   /TapeFeeder click start|stop   - auto click only
    //   /TapeFeeder eat start|stop     - auto eat only
    //   /TapeFeeder start|stop         - both
    //   /TapeFeeder status | delay | threshold | reload | help
    // Called from ClientPacketListenerMixin BEFORE the command is sent to the server.
    // ------------------------------------------------------------------

    /** @return true if this is a TapeFeeder command and it was handled locally. */
    public static boolean handleClientCommand(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.startsWith("/")) s = s.substring(1);
        String[] parts = s.split("\\s+");
        if (parts.length == 0 || !parts[0].equalsIgnoreCase(MOD_ID)) return false;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return true;

        String sub = parts.length > 1 ? parts[1].toLowerCase(Locale.ROOT) : "help";

        switch (sub) {
            case "start" -> {
                attackEnabled = true;
                eatEnabled = true;
                attackTimer = 0;
                reply(player, "TapeFeeder ЗАПУЩЕН (клик + еда). состояние: " + statusLine(), ChatFormatting.GREEN);
            }
            case "stop" -> {
                attackEnabled = false;
                eatEnabled = false;
                attackTimer = 0;
                cancelEating(mc, player);
                reply(player, "TapeFeeder ОСТАНОВЛЕН (клик + еда).", ChatFormatting.YELLOW);
            }
            case "click", "attack", "clicker" -> {
                Boolean on = parts.length > 2 ? parseOnOff(parts[2]) : Boolean.TRUE;
                if (on == null) {
                    reply(player, "Использование: /TapeFeeder click start|stop", ChatFormatting.RED);
                } else {
                    attackEnabled = on;
                    attackTimer = 0;
                    reply(player, "Авто-клик: " + (on ? "ЗАПУЩЕН" : "ОСТАНОВЛЕН")
                            + ". состояние: " + statusLine(), on ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
                }
            }
            case "eat", "food" -> {
                Boolean on = parts.length > 2 ? parseOnOff(parts[2]) : Boolean.TRUE;
                if (on == null) {
                    reply(player, "Использование: /TapeFeeder eat start|stop", ChatFormatting.RED);
                } else {
                    eatEnabled = on;
                    if (!on) cancelEating(mc, player);
                    reply(player, "Авто-еда: " + (on ? "ЗАПУЩЕНА" : "ОСТАНОВЛЕНА")
                            + ". состояние: " + statusLine(), on ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
                }
            }
            case "status" -> reply(player, "состояние: " + statusLine(), ChatFormatting.WHITE);
            case "delay", "interval" -> {
                int ticks = parts.length > 2 ? parseDelayTicks(parts[2]) : -1;
                if (ticks < 0) {
                    reply(player, "Использование: /TapeFeeder delay <0|тики|0.7s> (0 = по скорости атаки, сейчас "
                            + delayText() + ")", ChatFormatting.RED);
                } else {
                    cfg.attackDelayTicks = Math.max(0, Math.min(200, ticks));
                    Config.save(cfg);
                    reply(player, "Интервал клика: " + delayText(), ChatFormatting.WHITE);
                }
            }
            case "threshold" -> {
                int value = parts.length > 2 ? parseInt(parts[2]) : -1;
                if (value < 1 || value > 9) {
                    reply(player, "Использование: /TapeFeeder threshold <1-9> — сколько иконок голода из 10 "
                            + "(сейчас " + cfg.eatThresholdShanks + " из 10)", ChatFormatting.RED);
                } else {
                    cfg.eatThresholdShanks = value;
                    Config.save(cfg);
                    reply(player, "Порог еды: " + cfg.eatThresholdShanks + " из 10 (голод "
                            + (cfg.eatThresholdShanks * 2) + " из 20)", ChatFormatting.WHITE);
                }
            }
            case "reload" -> {
                cfg = Config.load();
                reply(player, "Конфиг перечитан. состояние: " + statusLine(), ChatFormatting.WHITE);
            }
            case "help" -> {
                reply(player, "TapeFeeder — авто-кликер + авто-еда", ChatFormatting.YELLOW);
                reply(player, "/TapeFeeder click start|stop — только авто-клик (без аргумента = start)",
                        ChatFormatting.GRAY);
                reply(player, "/TapeFeeder eat start|stop — только авто-еда (без аргумента = start)",
                        ChatFormatting.GRAY);
                reply(player, "/TapeFeeder start | stop — включить / выключить всё", ChatFormatting.GRAY);
                reply(player, "/TapeFeeder status — текущее состояние", ChatFormatting.GRAY);
                reply(player, "/TapeFeeder delay <0|тики|0.7s> — 0 = скорость атаки (меч ~1.6/с), сейчас: "
                        + delayText(), ChatFormatting.GRAY);
                reply(player, "/TapeFeeder threshold <1-9> — порог еды в иконках голода из 10 (сейчас "
                        + cfg.eatThresholdShanks + " из 10)", ChatFormatting.GRAY);
                reply(player, "/TapeFeeder reload — перечитать конфиг", ChatFormatting.GRAY);
                reply(player, "Клавиши: F8 — всё вкл/выкл, F9 — еда, F10 — клик", ChatFormatting.DARK_GRAY);
            }
            default -> reply(player, "Неизвестная подкоманда. Введи /TapeFeeder help", ChatFormatting.RED);
        }
        return true;
    }

    private static Boolean parseOnOff(String s) {
        if (s == null) return null;
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "start", "on", "true", "1", "вкл" -> Boolean.TRUE;
            case "stop", "off", "false", "0", "выкл" -> Boolean.FALSE;
            default -> null;
        };
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Accepts ticks ("14", "14t"), seconds ("0.7s") or milliseconds ("700ms"). Returns -1 if invalid. */
    private static int parseDelayTicks(String raw) {
        try {
            String a = raw.trim().toLowerCase(Locale.ROOT).replace(',', '.');
            double ticks;
            if (a.endsWith("ms")) {
                ticks = Double.parseDouble(a.substring(0, a.length() - 2)) / 50.0;
            } else if (a.endsWith("s")) {
                ticks = Double.parseDouble(a.substring(0, a.length() - 1)) * 20.0;
            } else if (a.endsWith("ticks")) {
                ticks = Double.parseDouble(a.substring(0, a.length() - 5));
            } else if (a.endsWith("t")) {
                ticks = Double.parseDouble(a.substring(0, a.length() - 1));
            } else {
                ticks = Double.parseDouble(a);
            }
            if (Double.isNaN(ticks) || Double.isInfinite(ticks)) return -1;
            return (int) Math.round(ticks);
        } catch (Exception e) {
            return -1;
        }
    }

    static String delayText() {
        if (cfg.attackDelayTicks <= 0) {
            return "авто (по скорости атаки: меч ~1.6 удара/с)";
        }
        return "мин. " + cfg.attackDelayTicks + " тиков ("
                + String.format(Locale.ROOT, "%.2f", cfg.attackDelayTicks / 20.0) + " с)";
    }

    static String delayShortText() {
        if (cfg.attackDelayTicks <= 0) {
            return "авто (~1.6 удара/с)";
        }
        return cfg.attackDelayTicks + " тиков ("
                + String.format(Locale.ROOT, "%.2f", cfg.attackDelayTicks / 20.0) + " с)";
    }

    static String delayBoxText() {
        if (cfg.attackDelayTicks <= 0) {
            return "авто ~1.6/с";
        }
        return cfg.attackDelayTicks + "т ("
                + String.format(Locale.ROOT, "%.2f", cfg.attackDelayTicks / 20.0) + "с)";
    }

    private static String statusLine() {
        return "клик: " + onOff(attackEnabled)
                + " | еда: " + onOff(eatEnabled)
                + " | интервал: " + delayText()
                + " | порог еды: " + cfg.eatThresholdShanks + " из 10";
    }

    private static void reply(LocalPlayer player, String text, ChatFormatting color) {
        if (player == null) return;
        player.displayClientMessage(Component.literal(text).withStyle(color), false);
        System.out.println(LOG + "[cmd] " + text);
    }

    // ------------------------------------------------------------------
    // Hotkeys / status
    // ------------------------------------------------------------------

    private static void handleHotkeys(Minecraft mc, LocalPlayer player) {
        boolean changed = false;
        while (keyToggleAll.consumeClick()) {
            boolean turnOn = !attackEnabled && !eatEnabled;
            attackEnabled = turnOn;
            eatEnabled = turnOn;
            if (!turnOn) cancelEating(mc, player);
            attackTimer = 0;
            changed = true;
        }
        while (keyToggleAttack.consumeClick()) {
            attackEnabled = !attackEnabled;
            attackTimer = 0;
            changed = true;
        }
        while (keyToggleEat.consumeClick()) {
            eatEnabled = !eatEnabled;
            if (!eatEnabled) cancelEating(mc, player);
            changed = true;
        }
        if (changed) {
            showStatus(player, null);
        }
    }

    private static void showStatus(LocalPlayer player, String action) {
        if (player == null) return;
        boolean any = attackEnabled || eatEnabled;
        String text = "TapeFeeder: " + (any ? "ВКЛ" : "ВЫКЛ")
                + " | клик: " + onOff(attackEnabled)
                + " | еда: " + onOff(eatEnabled);
        if (!any) {
            text = text + " | /TapeFeeder help";
        } else if (action != null) {
            text = text + " (" + action + ")";
        }
        player.displayClientMessage(Component.literal(text), true);
        System.out.println(LOG + text);
    }

    private static String onOff(boolean value) {
        return value ? "вкл" : "выкл";
    }

    // ------------------------------------------------------------------
    // Auto eat (Auto Feeder part)
    // ------------------------------------------------------------------

    private static void tickAutoEat(Minecraft mc, LocalPlayer player) {
        if (eatCooldown > 0) eatCooldown--;

        if (eatState == EAT_IDLE) {
            if (eatKeyHeld) {
                mc.options.keyUse.setDown(false);
                eatKeyHeld = false;
            }
            if (!eatEnabled) return;
            if (eatCooldown > 0) return;
            if (player.isUsingItem()) return; // player is using something on their own
            // eatThresholdShanks is in hunger icons (0..10), food level is in points (0..20)
            if (player.getFoodData().getFoodLevel() > cfg.eatThresholdShanks * 2) return;

            boolean switched = false;
            int prevSlot = -1;
            InteractionHand hand = InteractionHand.MAIN_HAND;

            if (foodOf(player.getMainHandItem()) == null) {
                int slot = cfg.autoSwitchFood ? findBestFoodSlot(player) : -1;
                if (slot >= 0) {
                    prevSlot = player.getInventory().getSelectedSlot();
                    player.getInventory().setSelectedSlot(slot);
                    switched = true;
                } else if (foodOf(player.getOffhandItem()) != null) {
                    hand = InteractionHand.OFF_HAND;
                } else {
                    return; // no food anywhere
                }
            }

            // Use the item directly: this skips block/entity interaction at the crosshair
            // (so looking at a trapdoor/chest on the farm will not open it instead of eating).
            mc.gameMode.useItem(player, hand);

            if (player.isUsingItem() && foodOf(player.getUseItem()) != null) {
                // Vanilla cancels item usage when keyUse is not down, so hold it while eating.
                mc.options.keyUse.setDown(true);
                eatKeyHeld = true;
                eatState = EAT_USING;
                eatTimeout = 0;
                eatSwitchedSlot = switched;
                eatPrevSlot = prevSlot;
                if (cfg.debug) {
                    System.out.println(LOG + "[debug] EAT start: hand=" + hand + " switched=" + switched
                            + " prevSlot=" + prevSlot + " food=" + player.getFoodData().getFoodLevel()
                            + " item=" + player.getUseItem().getItem());
                }
            } else {
                if (switched) restoreSlot(player, prevSlot);
                eatCooldown = 20;
            }
            return;
        }

        // EAT_USING
        eatTimeout++;
        if (player.isUsingItem()) {
            if (foodOf(player.getUseItem()) == null) {
                cancelEating(mc, player);
                return;
            }
            mc.options.keyUse.setDown(true);
            eatKeyHeld = true;
            if (eatTimeout > 400) {
                cancelEating(mc, player);
            }
        } else {
            // Eating finished or was interrupted.
            if (eatKeyHeld) {
                mc.options.keyUse.setDown(false);
                eatKeyHeld = false;
            }
            boolean wasSwitched = eatSwitchedSlot;
            int prev = eatPrevSlot;
            eatState = EAT_IDLE;
            eatSwitchedSlot = false;
            eatPrevSlot = -1;
            eatTimeout = 0;
            if (wasSwitched) restoreSlot(player, prev);
            eatCooldown = cfg.eatCooldownTicks;
            statEaten++;
            if (cfg.debug) {
                System.out.println(LOG + "[debug] EAT done: food=" + player.getFoodData().getFoodLevel()
                        + " restored=" + wasSwitched + " slot=" + player.getInventory().getSelectedSlot());
            }
        }
    }

    /** Stops our auto eating (if active) and restores the hotbar slot. */
    private static void cancelEating(Minecraft mc, LocalPlayer player) {
        if (eatKeyHeld && mc != null && mc.options != null) {
            mc.options.keyUse.setDown(false);
        }
        eatKeyHeld = false;
        boolean wasSwitched = eatSwitchedSlot;
        int prev = eatPrevSlot;
        eatSwitchedSlot = false;
        eatPrevSlot = -1;
        eatTimeout = 0;

        boolean wasEating = eatState == EAT_USING;
        eatState = EAT_IDLE;
        if (wasEating) {
            eatCooldown = Math.max(eatCooldown, 5);
        }
        if (wasSwitched && player != null) {
            restoreSlot(player, prev);
        }
    }

    /** Full reset (leaving the world / title screen). */
    private static void resetEating(Minecraft mc) {
        if (eatKeyHeld && mc != null && mc.options != null) {
            mc.options.keyUse.setDown(false);
        }
        eatKeyHeld = false;
        eatState = EAT_IDLE;
        eatTimeout = 0;
        eatCooldown = 0;
        eatSwitchedSlot = false;
        eatPrevSlot = -1;
    }

    private static void restoreSlot(LocalPlayer player, int slot) {
        if (slot >= 0 && slot < 9) {
            player.getInventory().setSelectedSlot(slot);
        }
    }

    private static FoodProperties foodOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (!stack.has(DataComponents.FOOD) || !stack.has(DataComponents.CONSUMABLE)) return null;
        return stack.get(DataComponents.FOOD);
    }

    /** Best food in hotbar slots 0..8: highest (nutrition * 2 + saturation). */
    private static int findBestFoodSlot(LocalPlayer player) {
        int bestSlot = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            FoodProperties food = foodOf(stack);
            if (food == null) continue;
            int score = food.nutrition() * 2 + Math.round(food.saturation());
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    // ------------------------------------------------------------------
    // Auto click (TapeMouse part): vanilla left click at the crosshair
    // ------------------------------------------------------------------

    private static void tickAutoAttack(Minecraft mc, LocalPlayer player) {
        if (attackTimer < 1_000_000) attackTimer++;

        if (!attackEnabled) return;
        if (eatState != EAT_IDLE) return;       // do not click while eating
        if (player.isUsingItem()) return;       // do not interrupt manual item use
        if (cfg.swordOnly && !player.getMainHandItem().is(ItemTags.SWORDS)) return;
        if (attackTimer < cfg.attackDelayTicks) return;

        // Click as soon as the weapon's attack cooldown is full: for a sword the
        // attack speed is 1.6 hits/sec (~12-13 ticks between clicks), just like
        // perfectly timed manual clicks. Other weapons are automatically slower.
        float strength = player.getAttackStrengthScale(0.5f);
        if (strength < 0.999f) return;

        // When looking at a block, attack strength is not consumed by startAttack(),
        // so keep block clicks at a sane rate (max 2 per second).
        HitResult hit = mc.hitResult;
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && attackTimer < 10) return;

        // Exactly what a physical left click does: vanilla startAttack() uses the
        // crosshair hit result. Camera rotation / position is never touched.
        // Clicked even when there is no mob (swing at the crosshair point / air).
        if (cfg.debug) {
            System.out.println(LOG + "[debug] CLICK: timer=" + attackTimer
                    + " strength=" + strength
                    + " yaw=" + player.getYRot() + " pitch=" + player.getXRot()
                    + " hit=" + (hit != null ? hit.getType() : "null"));
        }
        ((MinecraftAccessor) (Object) mc).tapefeeder$startAttack();
        statClicks++;
        attackTimer = 0;
    }
}
