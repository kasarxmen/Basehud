package dev.basehud;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class HudRenderer {
	private static final int[] PALETTE = {
			0xFF2F81F7, 0xFF2ECC71, 0xFF22D3EE, 0xFF1D4ED8, 0xFF14B8A6, 0xFF93C5FD
	};
	private static final int OTHER = 0xFF9CA3AF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int LIGHT = 0xFFD1D5DB;
	private static final int RED = 0xFFFF5555;
	private static final int PANEL_BG = 0x0B1118;
	private static final int PANEL_BORDER = 0xFF2F81F7;
	private static final int GREEN = 0xFF2ECC71;
	private static final int PIE_ROWS = 6;
	private static final int ROW_H = 10;
	private static final int PANEL_H = 14 + PIE_ROWS * ROW_H + 6;

	private static long lastSoundMs = 0;
	static final float SCALE = 0.75f;

	private HudRenderer() {}

	public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!BaseHudClient.enabled || mc.options.hideGui || mc.level == null || mc.player == null) return;
		Font font = mc.font;
		Scanner.tick(mc);
		Scanner.Result res = Scanner.result;

		int screenW = (int) (mc.getWindow().getGuiScaledWidth() / SCALE);
		int panelW = Math.min(190, (screenW - 16) / 2);
		int totalW = panelW * 2 + 4;
		int x0 = 4 + Config.offsetX;
		int y = Config.offsetY;

		g.pose().pushMatrix();
		g.pose().scale(SCALE, SCALE);

		// Pie panels
		if (Config.showPies) {
			panel(g, font, "Block Entities", Scanner.sorted(res.blockEntities), x0, y, panelW);
			panel(g, font, "Entities", Scanner.sorted(res.entities), x0 + panelW + 4, y, panelW);
			y += PANEL_H + 3;
		}

		// Priority alert bars
		if (Config.showBars) {
			if (bar(g, font, "SPAWNER", res.spawners, 0xFFB91C1C, 0xFFFF6B6B, x0, y, totalW)) y += 15;
			if (bar(g, font, "ARMOR STAND", res.armorStands, 0xFFB45309, 0xFFFFC857, x0, y, totalW)) y += 15;
			if (bar(g, font, "HOPPER MINECART", res.hopperMinecarts, 0xFFB45309, 0xFFFFC857, x0, y, totalW)) y += 15;
			y += 2;
		}

		if (Config.showBases && !res.bases.isEmpty()) {
			for (Scanner.Base b : res.bases.subList(0, Math.min(2, res.bases.size()))) {
				box(g, x0, y, totalW, 13, bg(), GREEN);
				g.text(font, String.format(Locale.ROOT, "Olas\u0131 base \u2022 skor %d \u2022 %.0fm %s", b.score(), b.dist(), dir(b.pos())), x0 + 6, y + 3, GREEN, false);
				y += 15;
			}
		}
		if (Config.showChunk && !res.chunk.isEmpty()) {
			String top = res.chunk.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
					.limit(3).map(e -> e.getValue() + " " + Scanner.pretty(e.getKey())).collect(java.util.stream.Collectors.joining(", "));
			box(g, x0, y, totalW, 13, bg(), PANEL_BORDER);
			g.text(font, "Bu chunk: " + top, x0 + 6, y + 3, LIGHT, false);
			y += 15;
		}

		// Looked-at box
		if (Config.showLookedAt) y = lookedAt(g, font, mc, res, x0, y, totalW);

		// Proximity warning
		proximity(g, font, res, x0, y + 3, totalW);
		if (System.currentTimeMillis() < Places.messageUntil) {
			g.text(font, Places.message, (screenW - font.width(Places.message)) / 2, (int) (mc.getWindow().getGuiScaledHeight() / SCALE) - 90, GREEN, true);
		}

		g.pose().popMatrix();

		Markers.draw(g, mc, res);
		if (Config.showRadar) radar(g, mc, res);
		soundTick(mc, res);
	}

	// ---------- pie panel ----------

	private static void panel(GuiGraphicsExtractor g, Font font, String title, List<Scanner.Group> groups,
							  int x, int y, int w) {
		box(g, x, y, w, PANEL_H, bg(), border());
		int total = 0;
		for (Scanner.Group gr : groups) total += gr.count;
		g.text(font, title, x + 6, y + 4, WHITE, false);
		String tot = "(" + total + " total)";
		g.text(font, tot, x + w - 6 - font.width(tot), y + 4, LIGHT, false);

		int n = Math.min(PIE_ROWS - 1, groups.size());
		int shown = 0;
		double[] frac = new double[n + 1];
		int[] col = new int[n + 1];
		String[] names = new String[n + 1];
		String[] right = new String[n + 1];
		boolean[] warn = new boolean[n + 1];
		for (int i = 0; i < n; i++) {
			Scanner.Group gr = groups.get(i);
			shown += gr.count;
			frac[i] = gr.count / (double) total;
			col[i] = PALETTE[i % PALETTE.length];
			names[i] = gr.name;
			right[i] = String.format(Locale.ROOT, "%.1f%% (%d)", 100.0 * gr.count / total, gr.count);
			warn[i] = gr.count >= Config.legendWarnCount;
		}
		int rows = n;
		if (groups.size() > n && total > shown) {
			int other = total - shown;
			frac[n] = other / (double) total;
			col[n] = OTHER;
			names[n] = "Other";
			right[n] = String.format(Locale.ROOT, "%.1f%% (%d)", 100.0 * other / total, other);
			rows = n + 1;
		}

		int r = 25;
		int cx = x + 6 + r;
		int cy = y + 14 + r + 2;
		if (total == 0) {
			pie(g, cx, cy, r, new double[]{1.0}, new int[]{0xFF3A3F4B});
			g.text(font, "none found", x + 6 + r * 2 + 8, y + 18, LIGHT, false);
			return;
		}
		pie(g, cx, cy, r, java.util.Arrays.copyOf(frac, rows), java.util.Arrays.copyOf(col, rows));

		int lx = x + 6 + r * 2 + 8;
		for (int i = 0; i < rows; i++) {
			int ly = y + 14 + i * ROW_H;
			int tc = warn[i] ? RED : WHITE;
			g.fill(lx, ly + 2, lx + 5, ly + 7, col[i]);
			String rt = right[i];
			int rw = font.width(rt);
			g.text(font, rt, x + w - 6 - rw, ly, warn[i] ? RED : LIGHT, false);
			int avail = x + w - 6 - rw - (lx + 9) - 3;
			String nm = names[i];
			while (nm.length() > 1 && font.width(nm) > avail) nm = nm.substring(0, nm.length() - 1);
			g.text(font, nm, lx + 9, ly, tc, false);
		}
	}

	/** Filled pie drawn as horizontal runs; starts at 12 o'clock, clockwise. */
	private static void pie(GuiGraphicsExtractor g, int cx, int cy, int r, double[] frac, int[] colors) {
		double[] cum = new double[frac.length];
		double acc = 0;
		for (int i = 0; i < frac.length; i++) { acc += frac[i]; cum[i] = acc; }
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.floor(Math.sqrt((double) r * r - (double) dy * dy));
			int runStart = -half;
			int runColor = colorAt(-half, dy, cum, colors);
			for (int dx = -half + 1; dx <= half; dx++) {
				int c = colorAt(dx, dy, cum, colors);
				if (c != runColor) {
					g.fill(cx + runStart, cy + dy, cx + dx, cy + dy + 1, runColor);
					runStart = dx;
					runColor = c;
				}
			}
			g.fill(cx + runStart, cy + dy, cx + half + 1, cy + dy + 1, runColor);
		}
	}

	private static int colorAt(int dx, int dy, double[] cum, int[] colors) {
		double a = Math.atan2(dx, -dy) / (2 * Math.PI);
		if (a
