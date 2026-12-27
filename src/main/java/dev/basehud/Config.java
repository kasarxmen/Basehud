package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/** config/basehud.properties - created with defaults on first start. */
public final class Config {
	public static double proximityRange = 128.0;
	public static double urgentRange = 10.0;
	public static int legendWarnCount = 20;
	public static long scanIntervalMs = 500;
	public static long soundCooldownMs = 1500;
	public static long urgentCooldownMs = 400;
	public static boolean soundEnabled = true;
	public static float volume = 0.3f;
	public static boolean showPies = true, showBars = true, showLookedAt = true;
	public static boolean showWarnBox = true, showMarkers = true, showArrows = true;
	public static int offsetX = 0;
	public static int offsetY = 4;
	/** Comma separated type ids hidden from the pies, e.g. "item,painting". */
	public static Set<String> hiddenTypes = new HashSet<>();
	/** Types that trigger the proximity warning. Empty = all tracked types. */
	public static Set<String> proximityTypes = new HashSet<>();

	private Config() {}

	public static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("basehud.properties");
		Properties p = new Properties();
		if (Files.exists(file)) {
			try (InputStream in = Files.newInputStream(file)) { p.load(in); } catch (IOException ignored) {}
		}
		proximityRange = d(p, "proximityRange", proximityRange);
		if (d(p, "configVersion", 1) < 2) proximityRange = 128.0; // old default 32 limited alerts to ~30 blocks
		urgentRange = d(p, "urgentRange", urgentRange);
		legendWarnCount = (int) d(p, "legendWarnCount", legendWarnCount);
		scanIntervalMs = (long) d(p, "scanIntervalMs", scanIntervalMs);
		soundCooldownMs = (long) d(p, "soundCooldownMs", soundCooldownMs);
		urgentCooldownMs = (long) d(p, "urgentCooldownMs", urgentCooldownMs);
		soundEnabled = Boolean.parseBoolean(p.getProperty("soundEnabled", String.valueOf(soundEnabled)));
		offsetX = (int) d(p, "offsetX", offsetX);
		offsetY = (int) d(p, "offsetY", offsetY);
		volume = (float) d(p, "volume", volume);
		showPies = Boolean.parseBoolean(p.getProperty("showPies", "true"));
		showBars = Boolean.parseBoolean(p.getProperty("showBars", "true"));
		showLookedAt = Boolean.parseBoolean(p.getProperty("showLookedAt", "true"));
		showWarnBox = Boolean.parseBoolean(p.getProperty("showWarnBox", "true"));
		showMarkers = Boolean.parseBoolean(p.getProperty("showMarkers", "true"));
		showArrows = Boolean.parseBoolean(p.getProperty("showArrows", "true"));
		hiddenTypes = set(p.getProperty("hiddenTypes", ""));
		proximityTypes = set(p.getProperty("proximityTypes", ""));

		p.setProperty("configVersion", "2");
		p.setProperty("proximityRange", String.valueOf(proximityRange));
		p.setProperty("urgentRange", String.valueOf(urgentRange));
		p.setProperty("legendWarnCount", String.valueOf(legendWarnCount));
		p.setProperty("scanIntervalMs", String.valueOf(scanIntervalMs));
		p.setProperty("soundCooldownMs", String.valueOf(soundCooldownMs));
		p.setProperty("urgentCooldownMs", String.valueOf(urgentCooldownMs));
		p.setProperty("soundEnabled", String.valueOf(soundEnabled));
		p.setProperty("offsetX", String.valueOf(offsetX));
		p.setProperty("offsetY", String.valueOf(offsetY));
		p.setProperty("hiddenTypes", String.join(",", hiddenTypes));
		p.setProperty("proximityTypes", String.join(",", proximityTypes));
		try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "Base Hud settings"); } catch (IOException ignored) {}
	}

	private static Set<String> set(String s) {
		Set<String> r = new HashSet<>();
		for (String x : s.split(",")) if (!x.isBlank()) r.add(x.trim());
		return r;
	}

	private static double d(Properties p, String k, double def) {
		try { return Double.parseDouble(p.getProperty(k, String.valueOf(def))); } catch (NumberFormatException e) { return def; }
	}
}
