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
		if (a < 0) a += 1.0;
		for (int i = 0; i < cum.length; i++) if (a <= cum[i]) return colors[i];
		return colors[colors.length - 1];
	}

	// ---------- alert bars ----------

	private static boolean bar(GuiGraphicsExtractor g, Font font, String label, Scanner.Group gr,
							   int bg, int fg, int x, int y, int w) {
		if (gr == null || gr.count == 0 || !Config.warns(gr.id)) return false;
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

		box(g, x, y, w, 25, bg(), border());
		g.text(font, entityLine, x + 6, y + 4, WHITE, false);
		g.text(font, beLine, x + 6, y + 14, WHITE, false);
		return y + 25;
	}

	private static String loadedText(Scanner.Group gr) {
		if (gr == null) return "";
		return " - 1 of " + gr.count + " loaded";
	}

	// ---------- proximity ----------

	private static void proximity(GuiGraphicsExtractor g, Font font, Scanner.Result res, int x, int y, int w) {
		List<String[]> hits = new ArrayList<>();
		List<Double> dists = new ArrayList<>();
		collect(res.blockEntities, hits, dists);
		collect(res.entities, hits, dists);
		if (hits.isEmpty()) return;
		if (!Config.showWarnBox) return;

		int best = 0;
		for (int i = 1; i < dists.size(); i++) if (dists.get(i) < dists.get(best)) best = i;
		double d = dists.get(best);
		boolean urgent = d <= Config.urgentRange;

		int lines = Math.min(3, hits.size());
		boolean blink = (System.currentTimeMillis() / 250) % 2 == 0;
		box(g, x, y, w, 8 + lines * 10, bg(), urgent ? (blink ? 0xFFFF2222 : 0xFF551111) : PANEL_BORDER);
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
	}

	private static void collect(Map<String, Scanner.Group> map, List<String[]> hits, List<Double> dists) {
		for (Scanner.Group gr : map.values()) {
			if (!Config.warns(gr.id)) continue;
			if (gr.nearest <= Config.proximityRange) {
				hits.add(new String[]{gr.name, dir(gr.nearestPos)});
				dists.add(gr.nearest);
			}
		}
	}

	// ---------- helpers ----------

	/** Direction of a position relative to where the player looks. */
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

	private static int bg() {
		return ((int) (Config.panelOpacity * 255) << 24) | PANEL_BG;
	}

	/** Panel border; blinks red while something is inside the urgent range. */
	private static int border() {
		for (Scanner.Target t : Scanner.result.targets) {
			if (t.dist() <= Config.urgentRange) {
				return (System.currentTimeMillis() / 250) % 2 == 0 ? 0xFFFF3333 : 0xFF661A1A;
			}
		}
		return PANEL_BORDER;
	}

	/** Top-right radar; up is where the player looks. */
	private static void radar(GuiGraphicsExtractor g, Minecraft mc, Scanner.Result res) {
		int r = 40, cx = mc.getWindow().getGuiScaledWidth() - r - 8, cy = r + 8;
		box(g, cx - r, cy - r, r * 2, r * 2, bg(), border());
		g.fill(cx, cy - r + 2, cx + 1, cy + r - 2, 0x302ECC71);
		g.fill(cx - r + 2, cy, cx + r - 2, cy + 1, 0x302ECC71);
		double yaw = Math.toRadians(mc.player.getYRot());
		for (Scanner.Target t : res.targets) {
			dot(g, mc, yaw, cx, cy, r, t.x(), t.z(), 0xFF000000 | Markers.colorFor(t), 1);
		}
		for (Scanner.Base b : res.bases) dot(g, mc, yaw, cx, cy, r, b.pos().getX(), b.pos().getZ(), GREEN, 2);
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, WHITE);
	}

	private static void dot(GuiGraphicsExtractor g, Minecraft mc, double yaw, int cx, int cy, int r,
							double x, double z, int color, int size) {
		double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
		double right = -dx * Math.cos(yaw) - dz * Math.sin(yaw);
		double forward = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
		double k = (r - 3) / (double) Config.radarRange;
		int px = cx + (int) Math.round(Math.max(-(r - 3), Math.min(r - 3, right * k)));
		int py = cy - (int) Math.round(Math.max(-(r - 3), Math.min(r - 3, forward * k)));
		g.fill(px - size, py - size, px + size, py + size, color);
	}

	private static final long SOUND_DURATION_MS = 10_000;
	private static final long REARM_GAP_MS = 3_000;
	private static final Map<String, Long> seen = new java.util.HashMap<>();
	private static long alertStartMs = 0;

	/** Beeps for 10 s whenever a new type starts alerting or becomes urgent. */
	private static void soundTick(Minecraft mc, Scanner.Result res) {
		long now = System.currentTimeMillis();
		Scanner.Group nearest = null;
		boolean fresh = false;
		for (Map<String, Scanner.Group> map : List.of(res.blockEntities, res.entities)) {
			for (Scanner.Group gr : map.values()) {
				if (!Config.warns(gr.id) || gr.nearest > Config.proximityRange) continue;
				if (nearest == null || gr.nearest < nearest.nearest) nearest = gr;
				fresh |= isNew(gr.id, now);
				if (gr.nearest <= Config.urgentRange) fresh |= isNew("!" + gr.id, now);
			}
		}
		if (fresh) alertStartMs = now;
		if (nearest == null || !Config.soundEnabled || now - alertStartMs > SOUND_DURATION_MS) return;
		boolean urgent = nearest.nearest <= Config.urgentRange;
		if (now - lastSoundMs < (urgent ? Config.urgentCooldownMs : Config.soundCooldownMs)) return;
		lastSoundMs = now;
		var sound = !Config.typeSounds ? SoundEvents.NOTE_BLOCK_PLING.value() : switch (nearest.id) {
			case "mob_spawner" -> SoundEvents.NOTE_BLOCK_BELL.value();
			case "hopper", "hopper_minecart" -> SoundEvents.NOTE_BLOCK_BASS.value();
			case "armor_stand" -> SoundEvents.NOTE_BLOCK_CHIME.value();
			case "shulker_box", "ender_chest" -> SoundEvents.NOTE_BLOCK_HARP.value();
			default -> SoundEvents.NOTE_BLOCK_PLING.value();
		};
		mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, urgent ? 1.6f : 0.9f, Config.volume));
	}

	private static boolean isNew(String key, long now) {
		Long last = seen.put(key, now);
		return last == null || now - last > REARM_GAP_MS;
	}
}
