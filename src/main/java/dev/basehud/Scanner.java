package dev.basehud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.function.Predicate;

/** Scans loaded chunks / entities for base-related things. Runs on the client thread. */
public final class Scanner {

	public static final class Group {
		public final String id;
		public final String name;
		public int count;
		public double nearest = Double.MAX_VALUE;
		public BlockPos nearestPos = BlockPos.ZERO;

		Group(String id) {
			this.id = id;
			this.name = pretty(id);
		}
	}

	public static final class Result {
		public final Map<String, Group> blockEntities = new HashMap<>();
		public final Map<String, Group> entities = new HashMap<>();
		public Group spawners, armorStands, hopperMinecarts;
		public final List<Base> bases = new ArrayList<>();
		/** Counts in the chunk the player stands in. */
		public final Map<String, Integer> chunk = new HashMap<>();
		/** Tracked things inside proximityRange (priority, then nearest) for markers and radar. */
		public final List<Target> targets = new ArrayList<>();
	}

	/** Center (x, y, z) and half sizes: hw = half width (x and z), hh = half height. */
	public record Target(String id, String name, double dist, double x, double y, double z, double hw, double hh, int count) {}

	/** A cluster of storage blocks / spawners that looks like a base. */
	public record Base(BlockPos pos, int score, int size, double dist) {}

	private static final Map<String, Double> WEIGHT = Map.of("shulker_box", 5.0, "mob_spawner", 4.0,
			"ender_chest", 3.0, "chest", 2.0, "trapped_chest", 2.0, "barrel", 2.0, "hopper", 1.5,
			"beacon", 5.0, "brewing_stand", 1.0, "furnace", 0.5);

	/** Block entity registry paths we care about. trial_spawner and vault are deliberately NOT here. */
	private static final Set<String> BLOCK_ENTITIES = Set.of(
			"chest", "trapped_chest", "ender_chest", "barrel", "hopper", "dropper", "dispenser",
			"furnace", "blast_furnace", "smoker", "brewing_stand", "enchanting_table", "beacon", "bed",
			"shulker_box", "mob_spawner", "sign", "hanging_sign", "banner", "lectern", "crafter",
			"decorated_pot", "bell", "conduit", "comparator", "daylight_detector");

	private static final Set<String> ENTITIES = Set.of(
			"hopper_minecart", "chest_minecart", "tnt_minecart", "furnace_minecart", "armor_stand",
			"item_frame", "glow_item_frame", "painting", "end_crystal", "villager", "zombie_villager",
			"iron_golem");

	private static final Set<String> PETS = Set.of("wolf", "cat", "parrot");

	public static Result result = new Result();
	private static long lastScanMs = 0;

	private static boolean showPlayers = readPlayers();

	private static java.nio.file.Path playersFile() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("basehud-players.txt");
	}

	private static boolean readPlayers() {
		try { return java.nio.file.Files.readString(playersFile()).trim().equals("true"); }
		catch (java.io.IOException e) { return false; }
	}

	public static boolean showPlayers() { return showPlayers; }

	public static void togglePlayers() {
		showPlayers = !showPlayers;
		invalidate();
		try { java.nio.file.Files.writeString(playersFile(), String.valueOf(showPlayers)); }
		catch (java.io.IOException ignored) {}
	}

	private Scanner() {}

	private static List<Places.Place> safeZones = List.of();

	/** Rescan on the next frame. */
	public static void invalidate() { lastScanMs = 0; }

	private static boolean safe(double x, double z) {
		for (Places.Place s : safeZones) {
			if (Math.hypot(s.x() - x, s.z() - z) <= Config.safeRadius) return true;
		}
		return false;
	}

	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (now - lastScanMs < Config.scanIntervalMs) return;
		lastScanMs = now;

		ClientLevel level = mc.level;
		Player player = mc.player;
		Result r = new Result();
		if (level == null || player == null) { result = r; return; }
		safeZones = Places.here(mc, true);
		List<BlockHit> found = new ArrayList<>();

		int pcx = player.blockPosition().getX() >> 4;
		int pcz = player.blockPosition().getZ() >> 4;
		int radius = Math.max(2, mc.options.getEffectiveRenderDistance());

		Set<Long> seen = new HashSet<>();
		// 1) Block entities from every loaded chunk in render distance
		for (int cx = pcx - radius; cx <= pcx + radius; cx++) {
			for (int cz = pcz - radius; cz <= pcz + radius; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) continue;
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					String id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getPath();
					if (!BLOCK_ENTITIES.contains(id)) continue;
					BlockPos p = be.getBlockPos();
					seen.add(p.asLong());
					if (safe(p.getX(), p.getZ())) continue;
					found.add(new BlockHit(id, p));
					double dist = Math.sqrt(player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
					add(r.blockEntities, id, dist, p);
					target(r, id, dist, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0.5, 0.5);
				}
			}
		}

		// 1b) Block-state results, filled a few chunks per tick by scanStep
		if (level != scanLevel) chunkHits.clear();
		for (List<BlockHit> hits : chunkHits.values()) for (BlockHit h : hits) {
			BlockPos p = h.pos();
			if (seen.contains(p.asLong()) || safe(p.getX(), p.getZ())) continue;
			found.add(h);
			double dist = Math.sqrt(player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
			add(r.blockEntities, h.id(), dist, p);
			target(r, h.id(), dist, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0.5, 0.5);
		}

		// 2) Entities
		for (Entity e : level.entitiesForRendering()) {
			if (e == player || safe(e.getX(), e.getZ())) continue;
			if (e instanceof Player other) {
				if (showPlayers && !other.isSpectator()) {
					r.targets.add(new Target("player", other.getName().getString(), other.distanceTo(player),
							other.getX(), other.getY() + other.getBbHeight() / 2.0, other.getZ(),
							other.getBbWidth() / 2.0, other.getBbHeight() / 2.0, 1));
				}
				continue;
			}
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
			String group = null;
			if (ENTITIES.contains(id) || id.endsWith("_chest_boat") || id.endsWith("_chest_raft")) {
				group = id.endsWith("_chest_boat") || id.endsWith("_chest_raft") ? "chest_boat" : id;
			} else if (PETS.contains(id) && e instanceof TamableAnimal t && t.isTame()) {
				group = "tamed_" + id;
			} else if (e.hasCustomName()) {
				group = "named_mob";
			}
			if (group == null) continue;
			double ed = e.distanceTo(player);
			add(r.entities, group, ed, e.blockPosition());
			target(r, group, ed, e.getX(), e.getY() + e.getBbHeight() / 2.0, e.getZ(),
					Math.max(0.2, e.getBbWidth() / 2.0), Math.max(0.2, e.getBbHeight() / 2.0));
		}

		for (BlockHit h : found) {
			if (h.pos().getX() >> 4 == pcx && h.pos().getZ() >> 4 == pcz) r.chunk.merge(h.id(), 1, Integer::sum);
		}
		findBases(r, found, player);

		r.targets.sort(Comparator.comparingInt((Target t) -> isPriority(t.id()) ? 0 : 1).thenComparingDouble(Target::dist));
		if (Config.groupLabels) group(r.targets);
		while (r.targets.size() > 80) r.targets.remove(r.targets.size() - 1);
		r.spawners = r.blockEntities.get("mob_spawner");
		r.armorStands = r.entities.get("armor_stand");
		r.hopperMinecarts = r.entities.get("hopper_minecart");
		result = r;
	}


	// ---------- block-state scan (works even if the server does not send block entity data) ----------

	private record BlockHit(String id, BlockPos pos) {}

	private static Map<Block, String> blockIds;
	private static final int CHUNKS_PER_TICK = 24;
	private static final Map<Long, List<BlockHit>> chunkHits = new HashMap<>();
	private static ClientLevel scanLevel;
	private static int cursor = 0;

	private static String classify(String p) {
		if (p.equals("spawner")) return "mob_spawner";
		if (p.endsWith("_shulker_box") || p.equals("shulker_box")) return "shulker_box";
		if (p.endsWith("_bed")) return "bed";
		if (p.endsWith("_hanging_sign")) return "hanging_sign";
		if (p.endsWith("_sign")) return "sign";
		if (p.endsWith("_banner")) return "banner";
		return BLOCK_ENTITIES.contains(p) ? p : null;
	}

	private static Map<Block, String> blockIds() {
		if (blockIds == null) {
			Map<Block, String> m = new HashMap<>();
			for (Block b : BuiltInRegistries.BLOCK) {
				String id = classify(BuiltInRegistries.BLOCK.getKey(b).getPath());
				if (id != null) m.put(b, id);
			}
			blockIds = m;
		}
		return blockIds;
	}

	/** Call once per client tick: scans the next few chunks instead of all of them at once. */
	public static void scanStep(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		if (level != scanLevel) { scanLevel = level; chunkHits.clear(); cursor = 0; }

		int pcx = mc.player.blockPosition().getX() >> 4;
		int pcz = mc.player.blockPosition().getZ() >> 4;
		int radius = Math.max(2, mc.options.getEffectiveRenderDistance());
		int side = radius * 2 + 1;

		for (int n = 0; n < CHUNKS_PER_TICK; n++) {
			if (cursor >= side * side) {
				cursor = 0;
				// forget chunks that are now out of range
				chunkHits.keySet().removeIf(k -> Math.abs((int) (k >> 32) - pcx) > radius
						|| Math.abs((int) k.longValue() - pcz) > radius);
			}
			int cx = pcx - radius + cursor % side;
			int cz = pcz - radius + cursor / side;
			cursor++;
			long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
			LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
			List<BlockHit> hits = chunk == null ? List.of() : scanChunk(level, chunk, cx, cz);
			if (hits.isEmpty()) chunkHits.remove(key);
			else chunkHits.put(key, hits);
		}
	}

	private static List<BlockHit> scanChunk(ClientLevel level, LevelChunk chunk, int cx, int cz) {
		Map<Block, String> ids = blockIds();
		Predicate<BlockState> tracked = st -> ids.containsKey(st.getBlock());
		List<BlockHit> out = new ArrayList<>();
		int minY = level.getMinY();
		LevelChunkSection[] secs = chunk.getSections();
		for (int i = 0; i < secs.length; i++) {
			LevelChunkSection sec = secs[i];
			if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(tracked)) continue;
			int baseY = minY + i * 16;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						String id = ids.get(sec.getBlockState(x, y, z).getBlock());
						if (id != null && out.size() < 500) out.add(new BlockHit(id, new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z)));
					}
				}
			}
		}
		return out;
	}

	/** Merges targets of one type within 8 blocks into the first (nearest) one. */
	private static void group(List<Target> list) {
		List<Target> out = new ArrayList<>();
		for (Target t : list) {
			boolean merged = false;
			for (int i = 0; i < out.size() && !merged; i++) {
				Target o = out.get(i);
				double dx = o.x() - t.x(), dy = o.y() - t.y(), dz = o.z() - t.z();
				if (o.id().equals(t.id()) && !t.id().equals("player") && dx * dx + dy * dy + dz * dz <= 64) {
					out.set(i, new Target(o.id(), o.name(), o.dist(), o.x(), o.y(), o.z(), o.hw(), o.hh(), o.count() + 1));
					merged = true;
				}
			}
			if (!merged) out.add(t);
		}
		list.clear();
		list.addAll(out);
	}

	/** Joins neighbouring 16-block cells that contain weighted blocks and scores each cluster. */
	private static void findBases(Result r, List<BlockHit> found, Player player) {
		Map<BlockPos, List<BlockHit>> cells = new HashMap<>();
		for (BlockHit h : found) {
			if (!WEIGHT.containsKey(h.id())) continue;
			BlockPos p = h.pos();
			cells.computeIfAbsent(new BlockPos(p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4), k -> new ArrayList<>()).add(h);
		}
		Set<BlockPos> done = new HashSet<>();
		for (BlockPos start : cells.keySet()) {
			if (!done.add(start)) continue;
			List<BlockPos> queue = new ArrayList<>(List.of(start));
			double score = 0, x = 0, y = 0, z = 0;
			int n = 0;
			for (int i = 0; i < queue.size(); i++) {
				BlockPos c = queue.get(i);
				for (BlockHit h : cells.get(c)) {
					score += WEIGHT.get(h.id());
					x += h.pos().getX(); y += h.pos().getY(); z += h.pos().getZ();
					n++;
				}
				for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
					BlockPos next = c.offset(dx, dy, dz);
					if (cells.containsKey(next) && done.add(next)) queue.add(next);
				}
			}
			if (n < 3 || score < Config.baseScore) continue;
			BlockPos center = new BlockPos((int) Math.floor(x / n), (int) Math.floor(y / n), (int) Math.floor(z / n));
			double dist = Math.sqrt(player.distanceToSqr(center.getX(), center.getY(), center.getZ()));
			r.bases.add(new Base(center, (int) Math.round(score), n, dist));
		}
		r.bases.sort(Comparator.comparingDouble(Base::dist));
	}

	private static boolean isPriority(String id) {
		return id.equals("player") || id.equals("mob_spawner") || id.equals("armor_stand") || id.equals("hopper_minecart");
	}

	private static void target(Result r, String id, double dist, double x, double y, double z, double hw, double hh) {
		if (dist > Config.proximityRange) return;
		if (!Config.warns(id)) return;
		r.targets.add(new Target(id, pretty(id), dist, x, y, z, hw, hh, 1));
	}

	private static void add(Map<String, Group> map, String id, double dist, BlockPos pos) {
		Group g = map.computeIfAbsent(id, Group::new);
		g.count++;
		if (dist < g.nearest) { g.nearest = dist; g.nearestPos = pos; }
	}

	/** Visible groups sorted by count (highest first), hidden types removed. */
	public static List<Group> sorted(Map<String, Group> map) {
		List<Group> l = new ArrayList<>();
		for (Group g : map.values()) if (!Config.hiddenTypes.contains(g.id)) l.add(g);
		l.sort(Comparator.comparingInt((Group g) -> g.count).reversed());
		return l;
	}

	public static String pretty(String id) {
		if (id.equals("mob_spawner")) return "Spawner";
		StringBuilder sb = new StringBuilder();
		for (String w : id.split("_")) {
			if (w.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
		}
		return sb.toString();
	}

	/** For the looked-at box: the group for a registry path (or null). */
	public static Group find(Map<String, Group> map, String id) {
		return map.get(id);
	}
}
