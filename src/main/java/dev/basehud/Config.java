package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** config/basehud.properties - created with defaults on first start. */
public final class Config {
	public static double proximityRange = 128, urgentRange = 10;
	public static int legendWarnCount = 20;
	public static long scanIntervalMs = 500, soundCooldownMs = 1500, urgentCooldownMs = 400;
	public static boolean soundEnabled = true, typeSounds = true;
	public static float volume = 0.3f, panelOpacity = 0.7f;
	public static boolean showPies = true, showBars = true, showLookedAt = true;
	public static boolean showWarnBox = true, showMarkers = true, showArrows = true;
	public static boolean showTracers = true, showRadar = true, showBases = true, showChunk = true;
	public static boolean fade = true, groupLabels = true;
	public static boolean autoMine = false, aimLock = false, stopOnBase = true;
	public static int stripLength = 32, stripGap = 3;
	public static int offsetX = 0, offsetY = 4, baseScore = 20, safeRadius = 48, radarRange = 96;
	public static Set<String> hiddenTypes = new HashSet<>();
	/** Empty = all tracked types warn. */
	public static Set<String> proximityTypes = new HashSet<>();
	/** Per type marker colour (RGB). Missing = colour by distance. */
	public static final Map<String, Integer> typeColors = new HashMap<>();

	private Config() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("basehud.properties");
	}

	public static boolean warns(String id) {
		return !hiddenTypes.contains(id) && (proximityTypes.isEmpty() || proximityTypes.contains(id));
	}

	public static void load() {
		Properties p = new Properties();
		if (Files.exists(file())) {
			try (InputStream in = Files.newInputStream(file())) { p.load(in); } catch (IOException ignored) {}
		}
		if (num(p, "configVersion", 1) >= 2) proximityRange = num(p, "proximityRange", proximityRange);
		urgentRange = num(p, "urgentRange", urgentRange);
		legendWarnCount = (int) num(p, "legendWarnCount", legendWarnCount);
		scanIntervalMs = (long) num(p, "scanIntervalMs", scanIntervalMs);
		soundCooldownMs = (long) num(p, "soundCooldownMs", soundCooldownMs);
		urgentCooldownMs = (long) num(p, "urgentCooldownMs", urgentCooldownMs);
		volume = (float) num(p, "volume", volume);
		panelOpacity = (float) num(p, "panelOpacity", panelOpacity);
		offsetX = (int) num(p, "offsetX", offsetX);
		offsetY = (int) num(p, "offsetY", offsetY);
		baseScore = (int) num(p, "baseScore", baseScore);
		safeRadius = (int) num(p, "safeRadius", safeRadius);
		radarRange = (int) num(p, "radarRange", radarRange);
		soundEnabled = bool(p, "soundEnabled", soundEnabled);
		typeSounds = bool(p, "typeSounds", typeSounds);
		showPies = bool(p, "showPies", showPies);
		showBars = bool(p, "showBars", showBars);
		showLookedAt = bool(p, "showLookedAt", showLookedAt);
		showWarnBox = bool(p, "showWarnBox", showWarnBox);
		showMarkers = bool(p, "showMarkers", showMarkers);
		showArrows = bool(p, "showArrows", showArrows);
		showTracers = bool(p, "showTracers", showTracers);
		showRadar = bool(p, "showRadar", showRadar);
		showBases = bool(p, "showBases", showBases);
		showChunk = bool(p, "showChunk", showChunk);
		fade = bool(p, "fade", fade);
		groupLabels = bool(p, "groupLabels", groupLabels);
		autoMine = bool(p, "autoMine", autoMine);
		aimLock = bool(p, "aimLock", aimLock);
		stopOnBase = bool(p, "stopOnBase", stopOnBase);
		stripLength = (int) num(p, "stripLength", stripLength);
		stripGap = (int) num(p, "stripGap", stripGap);
		hiddenTypes = set(p.getProperty("hiddenTypes", ""));
		proximityTypes = set(p.getProperty("proximityTypes", ""));
		typeColors.clear();
		for (String k : p.stringPropertyNames()) {
			if (k.startsWith("color.")) typeColors.put(k.substring(6), (int) num(p, k, 0xFFFFFF));
		}
		save();
	}

	public static void save() {
		Properties p = new Properties();
		p.setProperty("configVersion", "2");
		Object[][] values = {
				{"proximityRange", proximityRange}, {"urgentRange", urgentRange}, {"legendWarnCount", legendWarnCount},
				{"scanIntervalMs", scanIntervalMs}, {"soundCooldownMs", soundCooldownMs},
				{"urgentCooldownMs", urgentCooldownMs}, {"volume", volume}, {"panelOpacity", panelOpacity},
				{"offsetX", offsetX}, {"offsetY", offsetY}, {"baseScore", baseScore}, {"safeRadius", safeRadius},
				{"radarRange", radarRange}, {"soundEnabled", soundEnabled}, {"typeSounds", typeSounds},
				{"showPies", showPies}, {"showBars", showBars}, {"showLookedAt", showLookedAt},
				{"showWarnBox", showWarnBox}, {"showMarkers", showMarkers}, {"showArrows", showArrows},
				{"showTracers", showTracers}, {"showRadar", showRadar}, {"showBases", showBases},
				{"showChunk", showChunk}, {"fade", fade}, {"groupLabels", groupLabels},
				{"autoMine", autoMine}, {"aimLock", aimLock}, {"stopOnBase", stopOnBase},
				{"stripLength", stripLength}, {"stripGap", stripGap},
				{"hiddenTypes", String.join(",", hiddenTypes)}, {"proximityTypes", String.join(",", proximityTypes)}};
		for (Object[] v : values) p.setProperty((String) v[0], String.valueOf(v[1]));
		typeColors.forEach((id, rgb) -> p.setProperty("color." + id, String.valueOf(rgb)));
		try (OutputStream out = Files.newOutputStream(file())) { p.store(out, "Base Hud settings"); } catch (IOException ignored) {}
	}

	private static Set<String> set(String s) {
		Set<String> r = new HashSet<>();
		for (String x : s.split(",")) if (!x.isBlank()) r.add(x.trim());
		return r;
	}

	private static boolean bool(Properties p, String k, boolean def) {
		return Boolean.parseBoolean(p.getProperty(k, String.valueOf(def)));
	}

	private static double num(Properties p, String k, double def) {
		try { return Double.parseDouble(p.getProperty(k, String.valueOf(def))); } catch (NumberFormatException e) { return def; }
	}
}
