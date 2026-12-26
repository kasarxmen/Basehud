package dev.basehud;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class BaseHudClient implements ClientModInitializer {
    public static final String MOD_ID = "basehud";
    public static boolean enabled = true;
    private static KeyMapping toggleKey;
    private static KeyMapping settingsKey;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        toggleKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.basehud.toggle", InputConstants.Type.KEYSYM, 72, category));
        settingsKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.basehud.settings", InputConstants.Type.KEYSYM, 344, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) enabled = !enabled;
            while (settingsKey.consumeClick()) client.setScreen(new SettingsScreen());
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "base_hud"),
                HudRenderer::extract
        );
    }
}
