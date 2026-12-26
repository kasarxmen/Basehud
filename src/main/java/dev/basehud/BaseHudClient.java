package dev.basehud;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public class BaseHudClient implements ClientModInitializer {
	public static final String MOD_ID = "basehud";

	@Override
	public void onInitializeClient() {
		Config.load();
		HudElementRegistry.attachElementAfter(
				VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(MOD_ID, "base_hud"),
				HudRenderer::extract
		);
	}
}
