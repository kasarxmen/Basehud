package dev.basehud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class BaseHudClient implements ClientModInitializer {
    public static final String MOD_ID = "basehud";
    public static boolean enabled = true;
    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey, saveKey, safeKey, mineKey, lockKey, camKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        Places.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        toggleKey = key("key.basehud.toggle", 72, category);
        settingsKey = key("key.basehud.settings", 344, category);
        saveKey = key("key.basehud.save", 75, category);
        safeKey = key("key.basehud.safezone", 74, category);
        mineKey = key("key.basehud.mine", 78, category);
        lockKey = key("key.basehud.lock", 66, category);
        camKey = key("key.basehud.freecam", 86, category);

        ClientTickEvents.START_CLIENT_TICK.register(Freecam::tick);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) enabled = !enabled;
            while (settingsKey.consumeClick()) {
                Freecam.stop(client);
                client.setScreen(new SettingsScreen());
            }
            while (saveKey.consumeClick()) Places.saveBase(client);
            while (safeKey.consumeClick()) Places.toggleSafe(client);
            while (mineKey.consumeClick()) if (!Freecam.active()) AutoPilot.toggleMine(client);
            while (lockKey.consumeClick()) if (!Freecam.active()) AutoPilot.toggleLock();
            while (camKey.consumeClick()) {
                Freecam.remember(client);
                Freecam.toggle(client);
            }
            Scanner.tick(client);
            Scanner.scanStep(client); 
            if (!Freecam.active()) AutoPilot.tick(client);
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "base_hud"),
                HudRenderer::extract
        );
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "freecam"),
                (g, delta) -> Freecam.frame(Minecraft.getInstance())
        );
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, code, category));
    }
}
