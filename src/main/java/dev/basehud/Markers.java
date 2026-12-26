package dev.basehud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Glowing on-screen markers (through walls) and edge arrows for tracked things that are nearby. */
public final class Markers {
	private static final int MAX_ARROWS = 6;

	private Markers() {}

	/** Red when very close, yellow when close, blue otherwise (RGB only). */
	private static int color(double dist) {
		if (dist <= Config.urgentRange) return 0xFF4444;
		if (dist <= Config.urgentRange * 2) return 0xFFD84A;
		return 0x4DA3FF;
	}

	private static int argb(int alpha, int rgb) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
	}

	public static void draw(GuiGraphicsExtractor g, Minecraft mc, Scanner.Result res) {
		if (res.targets.isEmpty() || mc.player == null) return;
		Font font = mc.font;
		int w = mc.getWindow().getGuiScaledWidth();
		int h = mc.getWindow().getGuiScaledHeight();

		Vec3 eye = mc.player.getEyePosition();
		double yaw = Math.toRadians(mc.player.getYRot());
		double pitch = Math.toRadians(mc.player.getXRot());
		// forward, right, up vectors of the camera (Minecraft: yaw 0 = south, 90 = west)
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
		double aspect = (double) w / h;
		double pulse = 0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 200.0);

		int arrows = 0;
		for (Scanner.Target t : res.targets) {
			double dx = t.x() - eye.x, dy = t.y() - eye.y, dz = t.z() - eye.z;
			double cx = dx * rx + dy * ry + dz * rz;
			double cy = dx * ux + dy * uy + dz * uz;
			double cz = dx * fx + dy * fy + dz * fz;
			int rgb = color(t.dist());
			String label = String.format(Locale.ROOT, "%s %.0fm", t.name(), t.dist());

			boolean visible = false;
			if (cz > 0.1) {
				double nx = cx / (cz * tanHalf * aspect);
				double ny = cy / (cz * tanHalf);
				if (Math.abs(nx) <= 0.98 && Math.abs(ny) <= 0.98) {
					int sx = (int) (w / 2.0 * (1 + nx));
					int sy = (int) (h / 2.0 * (1 - ny));
					int half = Math.max(4, Math.min(16, (int) (90 / Math.max(t.dist(), 3)) + 3));
					glowBox(g, sx, sy, half, rgb, pulse);
					g.text(font, label, sx - font.width(label) / 2, sy + half + 6, argb(255, rgb), true);
					visible = true;
				}
			}
			if (!visible && arrows < MAX_ARROWS) {
				arrows++;
				double ax = cx, ay = -cy; // screen direction, y grows downwards
				double len = Math.hypot(ax, ay);
				if (len < 1e-6) { ax = 0; ay = 1; len = 1; }
				ax /= len;
				ay /= len;
				int m = 24;
				double kx = ax == 0 ? Double.MAX_VALUE : (w / 2.0 - m) / Math.abs(ax);
				double ky = ay == 0 ? Double.MAX_VALUE : (h / 2.0 - m) / Math.abs(ay);
				double k = Math.min(kx, ky);
				int px = (int) (w / 2.0 + ax * k);
				int py = (int) (h / 2.0 + ay * k);
				triangle(g, px, py, ax, ay, 12, argb((int) (80 * pulse), rgb));
				triangle(g, px, py, ax, ay, 9, argb(255, rgb));
				int lw = font.width(label);
				int lx = Math.max(2, Math.min(w - lw - 2, px - (int) (ax * 26) - lw / 2));
				int ly = Math.max(2, Math.min(h - 10, py - (int) (ay * 20) - 4));
				g.text(font, label, lx, ly, argb(255, rgb), true);
			}
		}
	}

	private static void glowBox(GuiGraphicsExtractor g, int cx, int cy, int half, int rgb, double pulse) {
		g.fill(cx - half, cy - half, cx + half, cy + half, argb(40, rgb));
		for (int i = 3; i >= 1; i--) {
			int e = i * 2;
			outline(g, cx - half - e, cy - half - e, cx + half + e, cy + half + e, 2, argb((int) (90 * pulse / i), rgb));
		}
		outline(g, cx - half, cy - half, cx + half, cy + half, 1, argb(255, rgb));
	}

	private static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int t, int argb) {
		g.fill(x1, y1, x2, y1 + t, argb);
		g.fill(x1, y2 - t, x2, y2, argb);
		g.fill(x1, y1 + t, x1 + t, y2 - t, argb);
		g.fill(x2 - t, y1 + t, x2, y2 - t, argb);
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
