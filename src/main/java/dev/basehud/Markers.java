package dev.basehud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Glowing 3D cubes around nearby targets (through walls), item icons and edge arrows. */
public final class Markers {
	private static final int MAX_ARROWS = 6;
	private static final int CUBE_MAX = 10;
	private static final double NEAR = 0.05;

	private Markers() {}

	/** Camera for this frame. */
	private static final class Cam {
		Vec3 eye;
		double fx, fy, fz, rx, ry, rz, ux, uy, uz, tanHalf, aspect;
		int w, h;
	}

	/** Red when very close, yellow when close, blue otherwise (RGB only). */
	private static int color(double dist) {
		if (dist <= Config.urgentRange) return 0xFF4444;
		if (dist <= Config.urgentRange * 2) return 0xFFD84A;
		return 0x4DA3FF;
	}

	/** The colour chosen for this type, or by distance. */
	static int colorFor(Scanner.Target t) {
		Integer custom = Config.typeColors.get(t.id());
		return custom != null ? custom : color(t.dist());
	}

	/** 1 = close and solid, down to 0.35 for far targets. */
	private static double fade(double dist) {
		if (!Config.fade) return 1;
		return 1 - 0.65 * Math.max(0, Math.min(1, (dist - 16) / Math.max(1, Config.proximityRange - 16)));
	}

	private static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	private static int mix(int a, int b, double t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int gr = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (gr << 8) | bl;
	}

	public static void draw(GuiGraphicsExtractor g, Minecraft mc, Scanner.Result res) {
		if (res.targets.isEmpty() || mc.player == null) return;
		int tracers = 0;
		Font font = mc.font;

		Cam c = new Cam();
		c.w = mc.getWindow().getGuiScaledWidth();
		c.h = mc.getWindow().getGuiScaledHeight();
		net.minecraft.client.Camera view = mc.gameRenderer.getMainCamera();
c.eye = view.position();
double yaw = Math.toRadians(view.yRot());
double pitch = Math.toRadians(view.xRot());
		// forward, right, up vectors (Minecraft: yaw 0 = south, 90 = west)
		c.fx = -Math.sin(yaw) * Math.cos(pitch);
		c.fy = -Math.sin(pitch);
		c.fz = Math.cos(yaw) * Math.cos(pitch);
		c.rx = -Math.cos(yaw);
		c.ry = 0;
		c.rz = -Math.sin(yaw);
		c.ux = c.ry * c.fz - c.rz * c.fy;
		c.uy = c.rz * c.fx - c.rx * c.fz;
		c.uz = c.rx * c.fy - c.ry * c.fx;
		c.tanHalf = Math.tan(Math.toRadians(view.getFov()) / 2.0);
		c.aspect = (double) c.w / c.h;

		long now = System.currentTimeMillis();
		double pulse = 0.65 + 0.35 * Math.sin(now / 200.0);
		double fast = 0.5 + 0.5 * Math.sin(now / 110.0);

		int cubes = 0, arrows = 0;
		for (Scanner.Target t : res.targets) {
			boolean spawner = t.id().equals("mob_spawner");
			int rgb = spawner && !Config.typeColors.containsKey(t.id()) ? mix(0xFF2A2A, 0xFFB020, fast) : colorFor(t);
			double f = spawner ? 1 : fade(t.dist());
			String dist = String.format(Locale.ROOT, spawner ? "! %.0fm !" : "%.0fm", t.dist());

			// tracer from the screen centre to priority targets
			if (Config.showTracers && tracers < 5 && (spawner || t.id().equals("armor_stand") || t.id().equals("hopper_minecart"))) {
				tracers++;
				tracer(g, c, t, rgb);
			}

			// 1) glowing cube around the block / entity
			if (Config.showMarkers && (spawner || cubes < CUBE_MAX)) {
				int[] bb = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
				if (spawner) drawCube(g, c, t, 1.45, rgb, pulse * 0.8, 2, 5, new int[4]); // outer aura
				boolean drawn = drawCube(g, c, t, 1.0, rgb, spawner ? fast : pulse * f, spawner ? 3 : 2, spawner ? 9 : 6, bb);
				if (drawn) {
					cubes++;
					g.fill(bb[0], bb[1], bb[2], bb[3], argb(spawner ? (int) (25 + 45 * fast) : 14, rgb));
					int mx = (bb[0] + bb[2]) / 2;
					float scale = spawner ? 1.5f : (float) (0.5 + 0.5 * f);
					int iconY = Math.max(2, bb[1] - (int) (16 * scale) - 12);
					if (spawner && iconY > 2) beam(g, mx, iconY, rgb, fast);
					label(g, font, t, mx, iconY, scale, dist, rgb, f);
					continue;
				}
			}

			// 2) center of the target in camera space
			double dx = t.x() - c.eye.x, dy = t.y() - c.eye.y, dz = t.z() - c.eye.z;
			double cx = dx * c.rx + dy * c.ry + dz * c.rz;
			double cy = dx * c.ux + dy * c.uy + dz * c.uz;
			double cz = dx * c.fx + dy * c.fy + dz * c.fz;

			// 3) far target that is on screen: dot + icon
			if (cz > 0.1) {
				double nx = cx / (cz * c.tanHalf * c.aspect);
				double ny = cy / (cz * c.tanHalf);
				if (Math.abs(nx) <= 0.98 && Math.abs(ny) <= 0.98) {
					if (!Config.showMarkers) continue;
					int sx = (int) (c.w / 2.0 * (1 + nx));
					int sy = (int) (c.h / 2.0 * (1 - ny));
					g.fill(sx - 1, sy - 1, sx + 2, sy + 2, argb((int) (255 * f), rgb));
					label(g, font, t, sx, sy - 24, (float) (0.5 + 0.5 * f), dist, rgb, f);
					continue;
				}
			}

			// 4) off screen: arrow at the screen edge
			if (Config.showArrows && arrows < MAX_ARROWS) {
				arrows++;
				double ax = cx, ay = -cy;
				double len = Math.hypot(ax, ay);
				if (len < 1e-6) { ax = 0; ay = 1; len = 1; }
				ax /= len;
				ay /= len;
				int m = 24;
				double kx = ax == 0 ? Double.MAX_VALUE : (c.w / 2.0 - m) / Math.abs(ax);
				double ky = ay == 0 ? Double.MAX_VALUE : (c.h / 2.0 - m) / Math.abs(ay);
				double k = Math.min(kx, ky);
				int px = (int) (c.w / 2.0 + ax * k);
				int py = (int) (c.h / 2.0 + ay * k);
				triangle(g, px, py, ax, ay, 12, argb((int) (80 * pulse), rgb));
				triangle(g, px, py, ax, ay, 9, argb(255, rgb));
				int lx = Math.max(12, Math.min(c.w - 12, px - (int) (ax * 30)));
				int ly = Math.max(2, Math.min(c.h - 34, py - (int) (ay * 26) - 14));
				label(g, font, t, lx, ly, 1.0f, dist, rgb, f);
			}
		}
	}

	/** Item picture with the distance under it (or name + distance if icons are not available). */
	private static void label(GuiGraphicsExtractor g, Font font, Scanner.Target t, int mx, int iconY,
							  float scale, String dist, int rgb, double f) {
		boolean icon = Icons.draw(g, t.id(), mx - (int) (8 * scale), iconY, scale);
		String text = t.count() > 1 ? t.name() + " \u00d7" + t.count() + " \u2022 " + dist : icon ? dist : t.name() + " " + dist;
		int ty = iconY + (icon ? (int) (16 * scale) + 1 : 0);
		g.text(font, text, mx - font.width(text) / 2, ty, argb((int) (255 * f), rgb), true);
	}

	private static void tracer(GuiGraphicsExtractor g, Cam c, Scanner.Target t, int rgb) {
		double dx = t.x() - c.eye.x, dy = t.y() - c.eye.y, dz = t.z() - c.eye.z;
		double cz = dx * c.fx + dy * c.fy + dz * c.fz;
		if (cz <= NEAR) return; // behind: the edge arrow already shows it
		double cx = dx * c.rx + dy * c.ry + dz * c.rz;
		double cy = dx * c.ux + dy * c.uy + dz * c.uz;
		double x = c.w / 2.0 * (1 + cx / (cz * c.tanHalf * c.aspect));
		double y = c.h / 2.0 * (1 - cy / (cz * c.tanHalf));
		double[] s = clip(c.w / 2.0, c.h / 2.0, x, y, c.w, c.h);
		if (s != null) line(g, s[0], s[1], s[2], s[3], 1, argb(150, rgb));
	}

	/** Light beam from the top of the screen down to the spawner icon. */
	private static void beam(GuiGraphicsExtractor g, int mx, int iconY, int rgb, double fast) {
		g.fill(mx - 6, 0, mx + 6, iconY, argb(14, rgb));
		g.fill(mx - 2, 0, mx + 3, iconY, argb((int) (50 + 80 * fast), rgb));
	}

	// ---------- 3D cube ----------

	/** Draws the 12 edges of a box around the target. Returns true if any part is on screen. */
	private static boolean drawCube(GuiGraphicsExtractor g, Cam c, Scanner.Target t, double scale, int rgb,
									double pulse, int core, int glow, int[] bbox) {
		double[][] p = new double[8][3];
		for (int i = 0; i < 8; i++) {
			double wx = t.x() + ((i & 4) != 0 ? 1 : -1) * t.hw() * scale;
			double wy = t.y() + ((i & 2) != 0 ? 1 : -1) * t.hh() * scale;
			double wz = t.z() + ((i & 1) != 0 ? 1 : -1) * t.hw() * scale;
			double dx = wx - c.eye.x, dy = wy - c.eye.y, dz = wz - c.eye.z;
			p[i][0] = dx * c.rx + dy * c.ry + dz * c.rz;
			p[i][1] = dx * c.ux + dy * c.uy + dz * c.uz;
			p[i][2] = dx * c.fx + dy * c.fy + dz * c.fz;
		}
		boolean drawn = false;
		for (int i = 0; i < 8; i++) {
			for (int bit = 1; bit <= 4; bit <<= 1) {
				if ((i & bit) != 0) continue;
				drawn |= edge(g, c, p[i], p[i | bit], rgb, pulse, core, glow, bbox);
			}
		}
		return drawn;
	}

	private static boolean edge(GuiGraphicsExtractor g, Cam c, double[] a, double[] b, int rgb, double pulse,
								int core, int glow, int[] bbox) {
		double ax = a[0], ay = a[1], az = a[2], bx = b[0], by = b[1], bz = b[2];
		if (az < NEAR && bz < NEAR) return false;
		if (az < NEAR) {
			double k = (NEAR - az) / (bz - az);
			ax += (bx - ax) * k;
			ay += (by - ay) * k;
			az = NEAR;
		} else if (bz < NEAR) {
			double k = (NEAR - bz) / (az - bz);
			bx += (ax - bx) * k;
			by += (ay - by) * k;
			bz = NEAR;
		}
		double x1 = c.w / 2.0 * (1 + ax / (az * c.tanHalf * c.aspect));
		double y1 = c.h / 2.0 * (1 - ay / (az * c.tanHalf));
		double x2 = c.w / 2.0 * (1 + bx / (bz * c.tanHalf * c.aspect));
		double y2 = c.h / 2.0 * (1 - by / (bz * c.tanHalf));
		double[] s = clip(x1, y1, x2, y2, c.w, c.h);
		if (s == null) return false;

		bbox[0] = Math.min(bbox[0], (int) Math.min(s[0], s[2]));
		bbox[1] = Math.min(bbox[1], (int) Math.min(s[1], s[3]));
		bbox[2] = Math.max(bbox[2], (int) Math.max(s[0], s[2]));
		bbox[3] = Math.max(bbox[3], (int) Math.max(s[1], s[3]));

		line(g, s[0], s[1], s[2], s[3], glow, argb((int) (70 * pulse), rgb));
		line(g, s[0], s[1], s[2], s[3], core, argb(255, rgb));
		return true;
	}

	/** Liang-Barsky clipping of a line to the screen. Returns null if completely outside. */
	private static double[] clip(double x1, double y1, double x2, double y2, int w, int h) {
		double dx = x2 - x1, dy = y2 - y1, t0 = 0, t1 = 1;
		double[] p = {-dx, dx, -dy, dy};
		double[] q = {x1, w - x1, y1, h - y1};
		for (int i = 0; i < 4; i++) {
			if (p[i] == 0) {
				if (q[i] < 0) return null;
			} else {
				double r = q[i] / p[i];
				if (p[i] < 0) {
					if (r > t1) return null;
					if (r > t0) t0 = r;
				} else {
					if (r < t0) return null;
					if (r < t1) t1 = r;
				}
			}
		}
		return new double[]{x1 + t0 * dx, y1 + t0 * dy, x1 + t1 * dx, y1 + t1 * dy};
	}

	/** Line made of small squares. */
	private static void line(GuiGraphicsExtractor g, double x1, double y1, double x2, double y2, int thick, int argb) {
		double dx = x2 - x1, dy = y2 - y1;
		double len = Math.max(Math.abs(dx), Math.abs(dy));
		int steps = Math.min(600, (int) Math.ceil(len / thick));
		int half = thick / 2;
		for (int i = 0; i <= steps; i++) {
			double f = steps == 0 ? 0 : (double) i / steps;
			int x = (int) Math.round(x1 + dx * f) - half;
			int y = (int) Math.round(y1 + dy * f) - half;
			g.fill(x, y, x + thick, y + thick, argb);
		}
	}

	/** Filled triangle pointing along (ax, ay), tip at the front. */
	private static void triangle(GuiGraphicsExtractor g, int px, int py, double ax, double ay, int s, int argb) {
		double sx = -ay, sy = ax;
		for (int y = -s; y <= s; y++) {
			for (int x = -s; x <= s; x++) {
				double u = x * ax + y * ay;
				double v = x * sx + y * sy;
				if (u > s || u < -s * 0.6) continue;
				double t = (s - u) / (1.6 * s);
				if (Math.abs(v) <= 0.7 * s * t) g.fill(px + x, py + y, px + x + 1, py + y + 1, argb);
			}
		}
	}
}
