package dev.basehud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Draws the item picture of a tracked block / entity type (e.g. a chest icon for "chest"). */
public final class Icons {
	/** Registry paths whose item has a different name. Everything else uses the same name. */
	private static final Map<String, String> ITEM_FOR = Map.ofEntries(
			Map.entry("mob_spawner", "spawner"),
			Map.entry("bed", "red_bed"),
			Map.entry("sign", "oak_sign"),
			Map.entry("hanging_sign", "oak_hanging_sign"),
			Map.entry("banner", "white_banner"),
			Map.entry("villager", "villager_spawn_egg"),
			Map.entry("zombie_villager", "zombie_villager_spawn_egg"),
			Map.entry("iron_golem", "iron_golem_spawn_egg"),
			Map.entry("chest_boat", "oak_chest_boat"),
			Map.entry("tamed_wolf", "wolf_spawn_egg"),
			Map.entry("tamed_cat", "cat_spawn_egg"),
			Map.entry("tamed_parrot", "parrot_spawn_egg"),
			Map.entry("named_mob", "name_tag"));

	private static final Map<String, ItemStack> CACHE = new HashMap<>();
	private static Method drawMethod;
	private static boolean searched = false;
	private static boolean broken = false;

	private Icons() {}

	/** Returns true if the icon was drawn (false = caller should show the name instead). */
	public static boolean draw(GuiGraphicsExtractor g, String id, int x, int y, float scale) {
		Method m = method(g);
		if (m == null) return false;
		try {
			ItemStack stack = CACHE.computeIfAbsent(id, Icons::makeStack);
			g.pose().pushMatrix();
			g.pose().translate((float) x, (float) y);
			g.pose().scale(scale, scale);
			m.invoke(g, stack, 0, 0);
			g.pose().popMatrix();
			return true;
		} catch (Throwable t) {
			try { g.pose().popMatrix(); } catch (Throwable ignored) {}
			broken = true;
			return false;
		}
	}

	/** Finds the GUI method that draws an item, whatever it is called in this version. */
	private static Method method(GuiGraphicsExtractor g) {
		if (broken) return null;
		if (!searched) {
			searched = true;
			for (String name : new String[]{"item", "renderItem", "fakeItem", "renderFakeItem"}) {
				try {
					drawMethod = g.getClass().getMethod(name, ItemStack.class, int.class, int.class);
					break;
				} catch (NoSuchMethodException ignored) {}
			}
		}
		return drawMethod;
	}

	private static ItemStack makeStack(String id) {
		String name = ITEM_FOR.getOrDefault(id, id);
		Item item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft", name));
		if (item == null || item == Items.AIR) item = Items.NAME_TAG;
		return new ItemStack(item);
	}
}
