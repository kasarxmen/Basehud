package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Saved base coordinates and safe zones (config/basehud-places.txt). */
public final class Places {
	public record Place(boolean safe, String world, int x, int y, int z, int score) {
		public String coords() { return x + " " + y + " " + z; }
	}

	public static final List<Place> all = new ArrayList<>();
	public static String message = "";
	public static long messageUntil = 0;

	private Places() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("basehud-places.txt");
	}

	/** Server (or single player) plus dimension, so places don't leak between worlds. */
	public static String world(Minecraft mc) {
		String server = mc.getCurrentServer() == null ? "singleplayer" : mc.getCurrentServer().ip;
		String dim = mc.level == null ? "" : mc.level.dimension().toString();
		dim = dim.substring(dim.lastIndexOf(' ') + 1).replace("]", "");
		return server.replace(";", "") + "/" + dim;
	}

	public static List<Place> here(Minecraft mc, boolean safe) {
		String w = world(mc);
		return all.stream().filter(p -> p.safe() == safe && p.world().equals(w)).toList();
	}

	/** Saves the nearest detected base, or the player position if there is none. */
	public static void saveBase(Minecraft mc) {
		if (mc.player == null) return;
		Scanner.Base b = Scanner.result.bases.isEmpty() ? null : Scanner.result.bases.get(0);
		BlockPos p = b == null ? mc.player.blockPosition() : b.pos();
		all.add(new Place(false, world(mc), p.getX(), p.getY(), p.getZ(), b == null ? 0 : b.score()));
		save();
		say("Kaydedildi: " + p.getX() + " " + p.getY() + " " + p.getZ());
	}

	/** Removes the safe zone you stand in, otherwise creates one here. */
	public static void toggleSafe(Minecraft mc) {
		if (mc.player == null) return;
		BlockPos p = mc.player.blockPosition();
		String w = world(mc);
		boolean removed = all.removeIf(s -> s.safe() && s.world().equals(w)
				&& Math.hypot(s.x() - p.getX(), s.z() - p.getZ()) <= Config.safeRadius);
		if (!removed) all.add(new Place(true, w, p.getX(), p.getY(), p.getZ(), 0));
		save();
		Scanner.invalidate();
		say(removed ? "G\u00fcvenli b\u00f6lge kald\u0131r\u0131ld\u0131" : "G\u00fcvenli b\u00f6lge: " + Config.safeRadius + " blok");
	}

	public static void say(String text) {
		message = text;
		messageUntil = System.currentTimeMillis() + 3000;
	}

	public static void load() {
		all.clear();
		try {
			if (!Files.exists(file())) return;
			for (String line : Files.readAllLines(file())) {
				String[] a = line.split(";");
				if (a.length != 6) continue;
				try {
					all.add(new Place(a[0].equals("S"), a[1], Integer.parseInt(a[2]), Integer.parseInt(a[3]),
							Integer.parseInt(a[4]), Integer.parseInt(a[5])));
				} catch (NumberFormatException ignored) {}
			}
		} catch (IOException ignored) {}
	}

	public static void save() {
		List<String> lines = new ArrayList<>();
		for (Place p : all) {
			lines.add((p.safe() ? "S" : "B") + ";" + p.world() + ";" + p.x() + ";" + p.y() + ";" + p.z() + ";" + p.score());
		}
		try { Files.write(file(), lines); } catch (IOException ignored) {}
	}
}
