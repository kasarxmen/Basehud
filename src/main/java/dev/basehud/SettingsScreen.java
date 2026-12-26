package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;

public class SettingsScreen extends Screen {
    private static final List<String> TYPES = List.of(
            "mob_spawner", "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box",
            "hopper", "dropper", "dispenser", "furnace", "blast_furnace", "smoker",
            "brewing_stand", "enchanting_table", "beacon", "bed", "sign", "hanging_sign",
            "banner", "lectern", "crafter", "decorated_pot", "bell", "conduit", "comparator",
            "daylight_detector", "armor_stand", "hopper_minecart", "chest_minecart",
            "tnt_minecart", "furnace_minecart", "item_frame", "glow_item_frame", "painting",
            "end_crystal", "villager", "zombie_villager", "iron_golem", "chest_boat",
            "tamed_wolf", "tamed_cat", "tamed_parrot", "named_mob");

    private boolean typesPage = false;
    private int page = 0;

    public SettingsScreen() {
        super(Component.literal("Base HUD Ayarlar\u0131"));
    }

    @Override
    protected void init() {
        int l = width / 2 - 152, r = width / 2 + 2;
        if (typesPage) {
            int rows = Math.max(1, (height - 74) / 22);
            int perPage = rows * 2;
            int pages = (TYPES.size() + perPage - 1) / perPage;
            page = Math.floorMod(page, pages);
            for (int i = page * perPage; i < Math.min(TYPES.size(), (page + 1) * perPage); i++) {
                String id = TYPES.get(i);
                int n = i - page * perPage;
                button(n % 2 == 0 ? l : r, 22 + (n / 2) * 22,
                        Scanner.pretty(id) + ": " + onOff(warns(id)), () -> flip(id));
            }
            button(l, height - 46, "Sayfa " + (page + 1) + "/" + pages + " >", () -> page++);
            button(r, height - 46, "Hepsini a\u00e7", () -> Config.proximityTypes.clear());
            button(l, height - 24, "Geri", () -> typesPage = false);
            return;
        }
        button(l, 22, "Ses: %" + Math.round(Config.volume * 100),
                () -> Config.volume = ((Math.round(Config.volume * 10) + 1) % 11) / 10f);
        button(r, 22, "Uyar\u0131 sesi: " + onOff(Config.soundEnabled),
                () -> Config.soundEnabled = !Config.soundEnabled);
        button(l, 44, "Uyar\u0131 mesafesi: " + (int) Config.proximityRange,
                () -> Config.proximityRange = Config.proximityRange >= 128 ? 8 : Config.proximityRange + 8);
        button(r, 44, "Acil mesafe: " + (int) Config.urgentRange,
                () -> Config.urgentRange = Config.urgentRange >= 40 ? 5 : Config.urgentRange + 5);
        button(l, 66, "Grafikler: " + onOff(Config.showPies), () -> Config.showPies = !Config.showPies);
        button(r, 66, "\u00c7ubuklar: " + onOff(Config.showBars), () -> Config.showBars = !Config.showBars);
        button(l, 88, "Bak\u0131lan kutusu: " + onOff(Config.showLookedAt), () -> Config.showLookedAt = !Config.showLookedAt);
        button(r, 88, "Yak\u0131nl\u0131k kutusu: " + onOff(Config.showWarnBox), () -> Config.showWarnBox = !Config.showWarnBox);
        button(l, 110, "Blok k\u00fcpleri: " + onOff(Config.showMarkers), () -> Config.showMarkers = !Config.showMarkers);
        button(r, 110, "Oklar: " + onOff(Config.showArrows), () -> Config.showArrows = !Config.showArrows);
        button(l, 132, "Uyar\u0131 veren t\u00fcrler...", () -> typesPage = true);
        button(r, 132, "Tamam", this::onClose);
    }

    private void button(int x, int y, String text, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> {
            action.run();
            if (minecraft.screen == this) rebuildWidgets();
        }).bounds(x, y, 150, 20).build());
    }

    private static String onOff(boolean on) {
        return on ? "A\u00c7IK" : "KAPALI";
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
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
