package dev.basehud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.DoubleConsumer;

public class SettingsScreen extends Screen {
    private static final int BG = 0xF2080B10, CARD = 0xFF111821, HOVER = 0xFF18232F;
    private static final int BLUE = 0xFF2F81F7, GREEN = 0xFF2ECC71;
    private static final int TEXT = 0xFFE6EDF3, DIM = 0xFF7D8A99, OFF = 0xFF2A3441;
    private static final int PW = 300, PH = 214, PER_PAGE = 12;

    private static final List<String> TYPES = List.of(
            "mob_spawner", "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box",
            "hopper", "dropper", "dispenser", "furnace", "blast_furnace", "smoker",
            "brewing_stand", "enchanting_table", "beacon", "bed", "sign", "hanging_sign",
            "banner", "lectern", "crafter", "decorated_pot", "bell", "conduit", "comparator",
            "daylight_detector", "armor_stand", "hopper_minecart", "chest_minecart",
            "tnt_minecart", "furnace_minecart", "item_frame", "glow_item_frame", "painting",
            "end_crystal", "villager", "zombie_villager", "iron_golem", "chest_boat",
            "tamed_wolf", "tamed_cat", "tamed_parrot", "named_mob");

    private static final int[] COLORS = {0x2F81F7, 0x2ECC71, 0x22D3EE, 0xFACC15, 0xF97316, 0xEF4444, 0xA855F7, 0xFFFFFF};

    private record Hit(int x, int y, int w, int h, boolean slider, DoubleConsumer action) {}

    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private EditBox search;
    private String query = "";
    private int tab = 0, page = 0, mx, my;

    public SettingsScreen() {
        super(Component.literal("Base HUD"));
    }

    @Override
    protected void init() {
        search = new EditBox(font, (width - PW) / 2 + 10, (height - PH) / 2 + 48, PW - 20, 16, Component.literal("Ara"));
        search.setValue(query);
        search.setResponder(v -> { query = v; page = 0; });
        search.visible = tab == 2;
        addRenderableWidget(search);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        mx = mouseX;
        my = mouseY;
        hits.clear();
        search.visible = tab == 2;
        int x = (width - PW) / 2, y = (height - PH) / 2;

        g.fill(x, y, x + PW, y + PH, BG);
        g.fill(x, y, x + PW / 2, y + 2, BLUE);
        g.fill(x + PW / 2, y, x + PW, y + 2, GREEN);
        g.text(font, "BASE HUD", x + 10, y + 10, TEXT, false);

        String[] tabs = {"Genel", "G\u00f6r\u00fcn\u00fcm", "Uyar\u0131lar", "Yerler", "Oto"};
        for (int i = 0; i < 5; i++) {
            int n = i, tx = x + 10 + i * 56;
            g.text(font, tabs[i], tx + (54 - font.width(tabs[i])) / 2, y + 28, tab == i ? TEXT : DIM, false);
            g.fill(tx, y + 40, tx + 54, y + 41, tab == i ? BLUE : OFF);
            hits.add(new Hit(tx, y + 24, 54, 18, false, v -> { tab = n; page = 0; setFocused(null); }));
        }

        int cx = x + 10, cy = y + 48, cw = PW - 20;
        if (tab == 0) {
            slider(g, cx, cy, cw, "Ses seviyesi", 0, 100, Config.volume * 100, "%", v -> Config.volume = (float) (v / 100));
            slider(g, cx, cy + 26, cw, "Uyar\u0131 mesafesi", 8, 128, Config.proximityRange, " blok", v -> Config.proximityRange = Math.round(v));
            slider(g, cx, cy + 52, cw, "Acil mesafe", 3, 40, Config.urgentRange, " blok", v -> Config.urgentRange = Math.round(v));
            slider(g, cx, cy + 78, cw, "Base skoru e\u015fi\u011fi", 8, 100, Config.baseScore, "", v -> Config.baseScore = (int) Math.round(v));
            slider(g, cx, cy + 104, cw, "G\u00fcvenli b\u00f6lge yar\u0131\u00e7ap\u0131", 16, 160, Config.safeRadius, " blok", v -> Config.safeRadius = (int) Math.round(v));
            toggle(g, cx, cy + 132, 138, "Uyar\u0131 sesi", Config.soundEnabled, () -> Config.soundEnabled = !Config.soundEnabled);
            toggle(g, cx + 142, cy + 132, 138, "T\u00fcre g\u00f6re ses", Config.typeSounds, () -> Config.typeSounds = !Config.typeSounds);
        } else if (tab == 1) {
            String[] names = {"Grafikler", "\u00c7ubuklar", "Bak\u0131lan", "Yak\u0131nl\u0131k", "K\u00fcpler", "Oklar",
                    "\u00c7izgiler", "Radar", "Base tespiti", "Chunk sayac\u0131", "Mesafe solmas\u0131", "Etiket grupla"};
            boolean[] on = {Config.showPies, Config.showBars, Config.showLookedAt, Config.showWarnBox, Config.showMarkers,
                    Config.showArrows, Config.showTracers, Config.showRadar, Config.showBases, Config.showChunk, Config.fade, Config.groupLabels};
            Runnable[] flip = {() -> Config.showPies ^= true, () -> Config.showBars ^= true, () -> Config.showLookedAt ^= true,
                    () -> Config.showWarnBox ^= true, () -> Config.showMarkers ^= true, () -> Config.showArrows ^= true,
                    () -> Config.showTracers ^= true, () -> Config.showRadar ^= true, () -> Config.showBases ^= true,
                    () -> Config.showChunk ^= true, () -> Config.fade ^= true, () -> Config.groupLabels ^= true};
            for (int i = 0; i < names.length; i++) toggle(g, cx + (i % 2) * 142, cy + (i / 2) * 19, 138, names[i], on[i], flip[i]);
            slider(g, cx, cy + 116, 138, "Opakl\u0131k", 10, 100, Config.panelOpacity * 100, "%", v -> Config.panelOpacity = (float) (v / 100));
            slider(g, cx + 142, cy + 116, 138, "Radar", 32, 128, Config.radarRange, "m", v -> Config.radarRange = (int) Math.round(v));
            button(g, cx, cy + 142, cw, "HUD'u fareyle ta\u015f\u0131", () -> { Config.save(); minecraft.setScreen(new MoveScreen(this)); });
        } else if (tab == 2) {
            String q = query.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
            List<String> list = TYPES.stream().filter(id -> id.contains(q)).toList();
            int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
            page = Math.floorMod(page, pages);
            for (int i = page * PER_PAGE; i < Math.min(list.size(), (page + 1) * PER_PAGE); i++) {
                String id = list.get(i);
                int n = i - page * PER_PAGE, bx = cx + (n % 2) * 142, by = cy + 20 + (n / 2) * 19;
                toggle(g, bx, by, 120, Scanner.pretty(id), warns(id), () -> flip(id));
                Integer rgb = Config.typeColors.get(id);
                g.fill(bx + 122, by, bx + 138, by + 18, rgb == null ? OFF : 0xFF000000 | rgb);
                if (rgb == null) g.text(font, "A", bx + 127, by + 5, DIM, false);
                hits.add(new Hit(bx + 122, by, 16, 18, false, v -> nextColor(id)));
            }
            button(g, cx, cy + 136, 50, "<", () -> page--);
            button(g, cx + 54, cy + 136, 60, (page + 1) + " / " + pages, () -> {});
            button(g, cx + 118, cy + 136, 50, ">", () -> page++);
            button(g, cx + 172, cy + 136, 108, "Hepsini a\u00e7", () -> Config.proximityTypes.clear());
        } else if (tab == 4) {
            toggle(g, cx, cy, cw, "Oto strip mine (N)", Config.autoMine, () -> Config.autoMine = !Config.autoMine);
            slider(g, cx, cy + 22, cw, "\u015eerit uzunlu\u011fu", 8, 128, Config.stripLength, " blok", v -> Config.stripLength = (int) Math.round(v));
            slider(g, cx, cy + 48, cw, "\u015eerit aral\u0131\u011f\u0131", 2, 6, Config.stripGap, " blok", v -> Config.stripGap = (int) Math.round(v));
            toggle(g, cx, cy + 74, cw, "Base bulunca dur", Config.stopOnBase, () -> Config.stopOnBase = !Config.stopOnBase);
            toggle(g, cx, cy + 118, cw, "Free cam (V)", Freecam.allowed(), Freecam::toggleAllowed);
            toggle(g, cx, cy + 140, cw, "Oyuncular\u0131 g\u00f6ster", Scanner.showPlayers(), Scanner::togglePlayers);
        } else {
            List<Places.Place> list = Places.here(minecraft, false);
            int pages = Math.max(1, (list.size() + 5) / 6);
            page = Math.floorMod(page, pages);
            if (list.isEmpty()) g.text(font, "Kay\u0131t yok. Oyunda K tu\u015fuyla kaydet.", cx, cy + 6, DIM, false);
            for (int i = page * 6; i < Math.min(list.size(), (page + 1) * 6); i++) {
                Places.Place p = list.get(i);
                int by = cy + (i - page * 6) * 20;
                g.text(font, p.coords() + "  (skor " + p.score() + ")", cx, by + 5, TEXT, false);
                button(g, cx + 182, by, 56, "Kopyala", () -> minecraft.keyboardHandler.setClipboard(p.coords()));
                button(g, cx + 242, by, 38, "Sil", () -> { Places.all.remove(p); Places.save(); });
            }
            button(g, cx, cy + 136, 90, "Sayfa " + (page + 1) + "/" + pages, () -> page++);
            button(g, cx + 94, cy + 136, 186, "Listeyi panoya kopyala", () -> minecraft.keyboardHandler.setClipboard(
                    String.join("\n", list.stream().map(Places.Place::coords).toList())));
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private static void nextColor(String id) {
        Integer now = Config.typeColors.get(id);
        int i = -1;
        for (int n = 0; n < COLORS.length; n++) if (now != null && COLORS[n] == now) i = n;
        if (i + 1 >= COLORS.length) Config.typeColors.remove(id);
        else Config.typeColors.put(id, COLORS[i + 1]);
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
        Config.save();
        Scanner.invalidate();
        super.onClose();
    }
}
