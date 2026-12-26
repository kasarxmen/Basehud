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
			0xFFA855F7, 0xFFF97316, 0xFF3B82F6, 0xFF22C55E, 0xFF22D3EE, 0xFFFACC15
	};
	private static final int OTHER = 0xFF9CA3AF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int LIGHT = 0xFFD1D5DB;
	private static final int RED = 0xFFFF5555;
	private static final int PANEL_BG = 0xB0101018;
	private static final int PANEL_BORDER = 0xFF5B6070;
	private static final int PIE_ROWS = 6;
	private static final int ROW_H = 10;
	private static final int PANEL_H = 14 + PIE_ROWS * ROW_H + 6;

	private static long lastSoundMs = 0;
	private static final float SCALE = 0.75f;
	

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
		boolean priority = res.spawners != null || res.armorStands != null || res.hopperMinecarts != null;
if (Config.showBars) {
    bar(g, font, "SPAWNER", res.spawners, 0xFFB91C1C, 0xFFFF6B6B, x0, y, totalW);
    if (res.spawners != null) y += 15;
    bar(g, font, "ARMOR STAND", res.armorStands, 0xFFB45309, 0xFFFFC857, x0, y, totalW);
    if (res.armorStands != null) y += 15;
    bar(g, font, "HOPPER MINECART", res.hopperMinecarts, 0xFFB45309, 0xFFFFC857, x0, y, totalW);
    if (res.hopperMinecarts != null) y += 15;
    y += 2;
}

		// Looked-at box
		y = lookedAt(g, font, mc, res, x0, y, totalW);

		// Proximity warning
		boolean urgent = proximity(g, font, res, x0, y + 3, totalW);

		g.pose().popMatrix();

		Markers.draw(g, mc, res);
		soundTick(mc, urgent, urgent || priority);
	}

	// ---------- pie panel ----------

	private static void panel(GuiGraphicsExtractor g, Font font, String title, List<Scanner.Group> groups,
							  int x, int y, int w) {
		box(g, x, y, w, PANEL_H, PANEL_BG, PANEL_BORDER);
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
		if (a < 0) a += 1.0;
		for (int i = 0; i < cum.length; i++) if (a <= cum[i]) return colors[i];
		return colors[colors.length - 1];
	}

	// ---------- alert bars ----------

	private static boolean bar(GuiGraphicsExtractor g, Font font, String label, Scanner.Group gr,
							   int bg, int fg, int x, int y, int w) {
		if (gr == null || gr.count == 0) return false;
		box(g, x, y, w, 13, 0xC0000000 | (bg & 0xFFFFFF), fg);
		String text = String.format(Locale.ROOT, "! %s \u2022 %.0f blocks away (%d pcs) \u2022 %s", label, gr.nearest, gr.count, dir(gr.nearestPos));
		g.text(font, text, x + 6, y + 3, 0xFFFFFFFF, false);
		return true;
	}

	// ---------- looked-at box ----------

	private static int lookedAt(GuiGraphicsExtractor g, Font font, Minecraft mc, Scanner.Result res,
								int x, int y, int w) {
		String entityLine = "Entity: -";
		String beLine = "Block Entity: -";

		HitResult hit = mc.hitResult;
		if (hit instanceof EntityHitResult ehr) {
			Entity e = ehr.getEntity();
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
			double d = e.distanceTo(mc.player);
			String loaded = loadedText(res.entities.get(id));
			entityLine = String.format(Locale.ROOT, "Entity: %s - %.0f blocks%s", Scanner.pretty(id), d, loaded);
		}
		// Own ray so the block entity row works even when an entity is in front of it.
		HitResult blockHit = mc.player.pick(20.0, 1.0f, false);
		if (blockHit instanceof BlockHitResult bhr && blockHit.getType() == HitResult.Type.BLOCK) {
			BlockPos p = bhr.getBlockPos();
			BlockEntity be = mc.level.getBlockEntity(p);
			if (be != null) {
				String id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getPath();
				double d = Math.sqrt(mc.player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
				String loaded = loadedText(res.blockEntities.get(id));
				beLine = String.format(Locale.ROOT, "Block Entity: %s - %.0f blocks%s  [%d %d %d]",
						Scanner.pretty(id), d, loaded, p.getX(), p.getY(), p.getZ());
			}
		}

		box(g, x, y, w, 25, PANEL_BG, PANEL_BORDER);
		g.text(font, entityLine, x + 6, y + 4, WHITE, false);
		g.text(font, beLine, x + 6, y + 14, WHITE, false);
		return y + 25;
	}

	private static String loadedText(Scanner.Group gr) {
		if (gr == null) return "";
		return " - 1 of " + gr.count + " loaded";
	}

	// ---------- proximity ----------

	private static boolean proximity(GuiGraphicsExtractor g, Font font, Scanner.Result res, int x, int y, int w) {
		List<String[]> hits = new ArrayList<>();
		List<Double> dists = new ArrayList<>();
		collect(res.blockEntities, hits, dists);
		collect(res.entities, hits, dists);
		if (hits.isEmpty()) return false;

		int best = 0;
		for (int i = 1; i < dists.size(); i++) if (dists.get(i) < dists.get(best)) best = i;
		double d = dists.get(best);
		boolean urgent = d <= Config.urgentRange;

		int lines = Math.min(3, hits.size());
		box(g, x, y, w, 8 + lines * 10, urgent ? 0xE0B00000 : 0xD0802020, 0xFFFF5555);
		g.text(font, String.format(Locale.ROOT, "WARNING: %s %.0f blocks away - %s", hits.get(best)[0], d, hits.get(best)[1]), x + 6, y + 4, WHITE, false);
		// next closest
		boolean[] used = new boolean[hits.size()];
		used[best] = true;
		for (int line = 1; line < lines; line++) {
			int nb = -1;
			for (int i = 0; i < hits.size(); i++) if (!used[i] && (nb < 0 || dists.get(i) < dists.get(nb))) nb = i;
			used[nb] = true;
			g.text(font, String.format(Locale.ROOT, "%s %.0f blocks - %s", hits.get(nb)[0], dists.get(nb), hits.get(nb)[1]), x + 6, y + 4 + line * 10, LIGHT, false);
		}
		return urgent;
	}

	private static void collect(Map<String, Scanner.Group> map, List<String[]> hits, List<Double> dists) {
		for (Scanner.Group gr : map.values()) {
			if (Config.hiddenTypes.contains(gr.id)) continue;
			if (!Config.proximityTypes.isEmpty() && !Config.proximityTypes.contains(gr.id)) continue;
			if (gr.nearest <= Config.proximityRange) {
				hits.add(new String[]{gr.name, dir(gr.nearestPos)});
				dists.add(gr.nearest);
			}
		}
	}

	// ---------- helpers ----------

	/** Direction of a position relative to where the player looks, e.g. "sol onde (KB), asagida". */
	private static String dir(BlockPos p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "";
		double dx = p.getX() + 0.5 - mc.player.getX();
		double dz = p.getZ() + 0.5 - mc.player.getZ();
		double dy = p.getY() - mc.player.getY();
		double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
		double rel = targetYaw - mc.player.getYRot();
		rel = ((rel % 360) + 540) % 360 - 180;
		String[] relNames = {"\u00F6nde", "sa\u011F \u00F6nde", "sa\u011Fda", "sa\u011F arkada", "arkada", "sol arkada", "solda", "sol \u00F6nde"};
		String[] compass = {"G", "GB", "B", "KB", "K", "KD", "D", "GD"};
		int ri = (int) Math.floorMod(Math.round(rel / 45.0), 8L);
		int ci = (int) Math.floorMod(Math.round(targetYaw / 45.0), 8L);
		String s = relNames[ri] + " (" + compass[ci] + ")";
		if (dy > 4) s += ", yukar\u0131da";
		else if (dy < -4) s += ", a\u015Fa\u011F\u0131da";
		return s;
	}

	private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int border) {
		g.fill(x + 1, y, x + w - 1, y + h, border);
		g.fill(x, y + 1, x + w, y + h - 1, border);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
	}

	private static final long SOUND_DURATION_MS = 10_000;
	private static final long REARM_GAP_MS = 3_000;
	private static long alertStartMs = 0;
	private static long lastAlertSeenMs = 0;

	/** Plays the alert sound only for the first 10 seconds of an alert; re-arms after 3 quiet seconds. */
	private static void soundTick(Minecraft mc, boolean urgent, boolean alerting) {
		long now = System.currentTimeMillis();
		if (!alerting) {
			if (now - lastAlertSeenMs > REARM_GAP_MS) alertStartMs = 0;
			return;
		}
		lastAlertSeenMs = now;
		if (alertStartMs == 0) alertStartMs = now;
		if (now - alertStartMs > SOUND_DURATION_MS) return;
		sound(mc, urgent);
	}

	private static void sound(Minecraft mc, boolean urgent) {
		if (!Config.soundEnabled) return;
		long now = System.currentTimeMillis();
		long cd = urgent ? Config.urgentCooldownMs : Config.soundCooldownMs;
		if (now - lastSoundMs < cd) return;
		lastSoundMs = now;
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), urgent ? 1.6f : 0.8f, Config.volume));
	}
}
