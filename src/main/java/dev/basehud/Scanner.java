package dev.basehud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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
		/** Every tracked thing inside proximityRange (nearest first, max 40) for the on-screen markers. */
		public final List<Target> targets = new ArrayList<>();
	}

	/** Center (x, y, z) and half sizes: hw = half width (x and z), hh = half height. */
	public record Target(String id, String name, double dist, double x, double y, double z, double hw, double hh) {}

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

	private Scanner() {}

	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (now - lastScanMs < Config.scanIntervalMs) return;
		lastScanMs = now;

		ClientLevel level = mc.level;
		Player player = mc.player;
		Result r = new Result();
		if (level == null || player == null) { result = r; return; }

		int pcx = player.blockPosition().getX() >> 4;
		int pcz = player.blockPosition().getZ() >> 4;
		int radius = Math.max(2, mc.options.getEffectiveRenderDistance());

		// 1) Block entities from every loaded chunk in render distance
		for (int cx = pcx - radius; cx <= pcx + radius; cx++) {
			for (int cz = pcz - radius; cz <= pcz + radius; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) continue;
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					String id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getPath();
					if (!BLOCK_ENTITIES.contains(id)) continue;
					BlockPos p = be.getBlockPos();
					double dist = Math.sqrt(player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
					add(r.blockEntities, id, dist, p);
					target(r, id, dist, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0.5, 0.5);
				}
			}
		}

		// 2) Entities
		for (Entity e : level.entitiesForRendering()) {
			if (e == player) continue;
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

		r.targets.sort(Comparator.comparingDouble(Target::dist));
		while (r.targets.size() > 40) r.targets.remove(r.targets.size() - 1);
		r.spawners = r.blockEntities.get("mob_spawner");
		r.armorStands = r.entities.get("armor_stand");
		r.hopperMinecarts = r.entities.get("hopper_minecart");
		result = r;
	}

	private static void target(Result r, String id, double dist, double x, double y, double z, double hw, double hh) {
		if (dist > Config.proximityRange) return;
		if (Config.hiddenTypes.contains(id)) return;
		if (!Config.proximityTypes.isEmpty() && !Config.proximityTypes.contains(id)) return;
		r.targets.add(new Target(id, pretty(id), dist, x, y, z, hw, hh));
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
