package dev.basehud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag anywhere to move the HUD. */
public class MoveScreen extends Screen {
	private final Screen parent;
	private double x = Config.offsetX, y = Config.offsetY;

	public MoveScreen(Screen parent) {
		super(Component.literal("HUD"));
		this.parent = parent;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.centeredText(font, Component.literal("S\u00fcr\u00fckleyerek ta\u015f\u0131, bitince ESC"), width / 2, height - 30, 0xFF2ECC71);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		x = Math.max(-4, Math.min(width / HudRenderer.SCALE - 40, x + dx / HudRenderer.SCALE));
		y = Math.max(0, Math.min(height / HudRenderer.SCALE - 40, y + dy / HudRenderer.SCALE));
		Config.offsetX = (int) x;
		Config.offsetY = (int) y;
		return true;
	}

	@Override
	public void onClose() {
		Config.save();
		minecraft.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
