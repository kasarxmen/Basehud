package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.function.DoubleConsumer;

public class SettingsScreen extends Screen {
    private static final int BG = 0xF2080B10, CARD = 0xFF111821, HOVER = 0xFF18232F;
    private static final int BLUE = 0xFF2F81F7, GREEN = 0xFF2ECC71;
    private static final int TEXT = 0xFFE6EDF3, DIM = 0xFF7D8A99, OFF = 0xFF2A3441;
    private static final int PW = 300, PH = 206, PER_PAGE = 12;

    private static final List<String> TYPES = List.of(
            "mob_spawner", "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box",
            "hopper", "dropper", "dispenser", "furnace", "blast_furnace", "smoker",
            "brewing_stand", "enchanting_table", "beacon", "bed", "sign", "hanging_sign",
            "banner", "lectern", "crafter", "decorated_pot", "bell", "conduit", "comparator",
            "daylight_detector", "armor_stand", "hopper_minecart", "chest_minecart",
            "tnt_minecart", "furnace_minecart", "item_frame", "glow_item_frame", "painting",
            "end_crystal", "villager", "zombie_villager", "iron_golem", "chest_boat",
            "tamed_wolf", "tamed_cat", "tamed_parrot", "named_mob");

    private record Hit(int x, int y, int w, int h, boolean slider, DoubleConsumer action) {}

    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private int tab = 0, page = 0, mx, my;

    public SettingsScreen() {
        super(Component.literal("Base HUD"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        mx = mouseX;
        my = mouseY;
        hits.clear();
        int x = (width - PW) / 2, y = (height - PH) / 2;

        g.fill(x, y, x + PW, y + PH, BG);
        g.fill(x, y, x + PW / 2, y + 2, BLUE);
        g.fill(x + PW / 2, y, x + PW, y + 2, GREEN);
        g.text(font, "BASE HUD", x + 10, y + 10, TEXT, false);

        String[] tabs = {"Genel", "G\u00f6r\u00fcn\u00fcm", "Uyar\u0131lar"};
        for (int i = 0; i < 3; i++) {
            int n = i, tx = x + 10 + i * 94;
            g.text(font, tabs[i], tx + (92 - font.width(tabs[i])) / 2, y + 28, tab == i ? TEXT : DIM, false);
            g.fill(tx, y + 40, tx + 92, y + 41, tab == i ? BLUE : OFF);
            hits.add(new Hit(tx, y + 24, 92, 18, false, v -> tab = n));
        }

        int cx = x + 10, cy = y + 48, cw = PW - 20;
        if (tab == 0) {
            slider(g, cx, cy, cw, "Ses seviyesi", 0, 100, Config.volume * 100, "%",
                    v -> Config.volume = (float) (v / 100));
            slider(g, cx, cy + 28, cw, "Uyar\u0131 mesafesi", 8, 128, Config.proximityRange, " blok",
                    v -> Config.proximityRange = Math.round(v));
            slider(g, cx, cy + 56, cw, "Acil mesafe", 3, 40, Config.urgentRange, " blok",
                    v -> Config.urgentRange = Math.round(v));
            toggle(g, cx, cy + 84, cw, "Uyar\u0131 sesi", Config.soundEnabled,
                    () -> Config.soundEnabled = !Config.soundEnabled);
        } else if (tab == 1) {
            toggle(g, cx, cy, cw, "Pasta grafikler", Config.showPies, () -> Config.showPies = !Config.showPies);
            toggle(g, cx, cy + 22, cw, "Uyar\u0131 \u00e7ubuklar\u0131", Config.showBars, () -> Config.showBars = !Config.showBars);
            toggle(g, cx, cy + 44, cw, "Bak\u0131lan kutusu", Config.showLookedAt, () -> Config.showLookedAt = !Config.showLookedAt);
            toggle(g, cx, cy + 66, cw, "Yak\u0131nl\u0131k kutusu", Config.showWarnBox, () -> Config.showWarnBox = !Config.showWarnBox);
            toggle(g, cx, cy + 88, cw, "Blok k\u00fcpleri", Config.showMarkers, () -> Config.showMarkers = !Config.showMarkers);
            toggle(g, cx, cy + 110, cw, "Kenar oklar\u0131", Config.showArrows, () -> Config.showArrows = !Config.showArrows);
        } else {
            int pages = (TYPES.size() + PER_PAGE - 1) / PER_PAGE;
            for (int i = page * PER_PAGE; i < Math.min(TYPES.size(), (page + 1) * PER_PAGE); i++) {
                String id = TYPES.get(i);
                int n = i - page * PER_PAGE;
                toggle(g, cx + (n % 2) * 142, cy + (n / 2) * 21, 138, Scanner.pretty(id), warns(id), () -> flip(id));
            }
            button(g, cx, cy + 130, 60, "<", () -> page = Math.floorMod(page - 1, pages));
            button(g, cx + 64, cy + 130, 60, (page + 1) + " / " + pages, () -> {});
            button(g, cx + 128, cy + 130, 60, ">", () -> page = Math.floorMod(page + 1, pages));
            button(g, cx + 192, cy + 130, 88, "Hepsini a\u00e7", () -> Config.proximityTypes.clear());
        }
    }

    private boolean over(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void toggle(GuiGraphicsExtractor g, int x, int y, int w, String name, boolean on, Runnable flip) {
        g.fill(x, y, x + w, y + 18, over(x, y, w, 18) ? HOVER : CARD);
        g.text(font, name, x + 6, y + 5, on ? TEXT : DIM, false);
        int sx = x + w - 24;
        g.fill(sx, y + 5, sx + 18, y + 13, on ? GREEN : OFF);
        int knob = on ? sx + 11 : sx + 1;
        g.fill(knob, y + 6, knob + 6, y + 12, TEXT);
        hits.add(new Hit(x, y, w, 18, false, v -> flip.run()));
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String name, Runnable action) {
        g.fill(x, y, x + w, y + 18, over(x, y, w, 18) ? HOVER : CARD);
        g.text(font, name, x + (w - font.width(name)) / 2, y + 5, TEXT, false);
        hits.add(new Hit(x, y, w, 18, false, v -> action.run()));
    }

    private void slider(GuiGraphicsExtractor g, int x, int y, int w, String name, double min, double max,
                        double value, String unit, DoubleConsumer set) {
        g.fill(x, y, x + w, y + 24, over(x, y, w, 24) ? HOVER : CARD);
        String shown = Math.round(value) + unit;
        g.text(font, name, x + 6, y + 5, TEXT, false);
        g.text(font, shown, x + w - 6 - font.width(shown), y + 5, BLUE, false);
        int bx = x + 6, bw = w - 12;
        int fill = (int) (bw * Math.max(0, Math.min(1, (value - min) / (max - min))));
        g.fill(bx, y + 17, bx + bw, y + 19, OFF);
        g.fill(bx, y + 17, bx + fill, y + 19, BLUE);
        g.fill(bx + fill - 2, y + 15, bx + fill + 2, y + 21, GREEN);
        hits.add(new Hit(bx, y, bw, 24, true, v -> set.accept(min + v * (max - min))));
    }

    private static void apply(Hit h, double mouseX) {
        h.action().accept(Math.max(0, Math.min(1, (mouseX - h.x()) / h.w())));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Hit h : hits) {
                if (event.x() >= h.x() && event.x() < h.x() + h.w() && event.y() >= h.y() && event.y() < h.y() + h.h()) {
                    if (h.slider()) dragging = h;
                    apply(h, event.x());
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        apply(dragging, event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    private static boolean warns(String id) {
        return Config.proximityTypes.isEmpty() || Config.proximityTypes.contains(id);
    }

    private static void flip(String id) {
        if (Config.proximityTypes.isEmpty()) Config.proximityTypes = new HashSet<>(TYPES);
        if (!Config.proximityTypes.remove(id)) Config.proximityTypes.add(id);
        if (Config.proximityTypes.isEmpty()) Config.proximityTypes.add("none");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("basehud.properties");
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) { p.load(in); } catch (IOException ignored) {}
        }
        p.setProperty("volume", String.valueOf(Config.volume));
        p.setProperty("soundEnabled", String.valueOf(Config.soundEnabled));
        p.setProperty("proximityRange", String.valueOf(Config.proximityRange));
        p.setProperty("urgentRange", String.valueOf(Config.urgentRange));
        p.setProperty("showPies", String.valueOf(Config.showPies));
        p.setProperty("showBars", String.valueOf(Config.showBars));
        p.setProperty("showLookedAt", String.valueOf(Config.showLookedAt));
        p.setProperty("showWarnBox", String.valueOf(Config.showWarnBox));
        p.setProperty("showMarkers", String.valueOf(Config.showMarkers));
        p.setProperty("showArrows", String.valueOf(Config.showArrows));
        p.setProperty("proximityTypes", String.join(",", Config.proximityTypes));
        try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "Base Hud settings"); } catch (IOException ignored) {}
        super.onClose();
    }
}
