package dev.basehud;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Optional auto strip mining and crosshair lock on detected bases. */
public final class AutoPilot {
	private static boolean mining = false;
	private static Direction longDir, sideDir;
	private static boolean shifting;
	private static int steps;
	private static BlockPos lastFeet;
	private static float startHealth;
	private static final List<BlockPos> knownBases = new ArrayList<>();
	private static BlockPos lock;

	private AutoPilot() {}

	public static void toggleMine(Minecraft mc) {
		if (mining) { stop(mc, "Kaz\u0131 durdu"); return; }
		if (!Config.autoMine) { Places.say("Oto kaz\u0131 ayarlardan kapal\u0131"); return; }
		if (mc.player == null) return;
		mining = true;
		lock = null;
		longDir = mc.player.getDirection();
		sideDir = longDir.getClockWise();
		shifting = false;
		steps = 0;
		lastFeet = mc.player.blockPosition();
		startHealth = mc.player.getHealth();
		knownBases.clear();
		for (Scanner.Base b : Scanner.result.bases) knownBases.add(b.pos());
		Places.say("Kaz\u0131 ba\u015flad\u0131");
	}

	public static void toggleLock() {
		if (lock != null) { lock = null; Places.say("Kilit b\u0131rak\u0131ld\u0131"); return; }
		if (!Config.aimLock) { Places.say("Base kilidi ayarlardan kapal\u0131"); return; }
		if (Scanner.result.bases.isEmpty()) { Places.say("Base bulunamad\u0131"); return; }
		lock = Scanner.result.bases.get(0).pos();
		Places.say("Base'e kilitlendi");
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			if (mining) stop(mc, "Kaz\u0131 durdu");
			lock = null;
			return;
		}
		if (mining) {
			if (!Config.autoMine) stop(mc, "Kaz\u0131 kapat\u0131ld\u0131");
			else if (mc.screen != null) release(mc);
			else mine(mc);
		} else if (lock != null && mc.screen == null) {
			if (!Config.aimLock) { lock = null; return; }
			// follow the same base as its centre shifts while chunks load
			for (Scanner.Base b : Scanner.result.bases) {
				if (b.pos().distSqr(lock) < 24 * 24) { lock = b.pos(); break; }
			}
			look(mc.player, Vec3.atCenterOf(lock), 0.35f);
		}
	}

	private static void mine(Minecraft mc) {
		Player p = mc.player;
		ItemStack tool = p.getMainHandItem();
		if (p.getHealth() < startHealth - 3 || p.getHealth() < 10) { stop(mc, "Can azald\u0131, durdu"); return; }
		if (!tool.isDamageableItem() || tool.getMaxDamage() - tool.getDamageValue() < 15) {
			stop(mc, "Elinde sa\u011flam bir kazma yok"); return;
		}
		if (Config.stopOnBase) {
			for (Scanner.Base b : Scanner.result.bases) {
				if (knownBases.stream().noneMatch(k -> k.distSqr(b.pos()) < 32 * 32)) {
					stop(mc, "Base bulundu!"); return;
				}
			}
		}

		BlockPos feet = p.blockPosition();
		if (feet.getY() != lastFeet.getY()) { stop(mc, "Y\u00fckseklik de\u011fi\u015fti, durdu"); return; }
		if (!feet.equals(lastFeet)) {
			lastFeet = feet;
			steps++;
			if (steps >= (shifting ? Config.stripGap : Config.stripLength)) {
				steps = 0;
				if (shifting) longDir = longDir.getOpposite();
				shifting = !shifting;
			}
		}

		Direction dir = shifting ? sideDir : longDir;
		BlockPos low = feet.relative(dir), high = low.above();
		String danger = danger(mc, low, high, dir);
		if (danger != null) { stop(mc, danger); return; }

		BlockPos dig = solid(mc, high) ? high : solid(mc, low) ? low : null;
		if (dig != null) {
			look(p, Vec3.atCenterOf(dig), 1f);
			mc.options.keyUp.setDown(false);
			mc.options.keyAttack.setDown(true);
		} else {
			Vec3 ahead = Vec3.atCenterOf(low);
			look(p, new Vec3(ahead.x, p.getEyeY(), ahead.z), 1f);
			mc.options.keyAttack.setDown(false);
			mc.options.keyUp.setDown(true);
		}
	}

	/** Lava, water, a drop or an unbreakable block around the next step. */
	private static String danger(Minecraft mc, BlockPos low, BlockPos high, Direction dir) {
		Direction l = dir.getCounterClockWise(), r = dir.getClockWise();
		BlockPos[] around = {low, high, high.above(), low.below(), low.relative(dir), high.relative(dir),
				low.relative(l), high.relative(l), low.relative(r), high.relative(r)};
		for (BlockPos b : around) {
			if (!mc.level.getBlockState(b).getFluidState().isEmpty()) return "Lav/su var, durdu";
		}
		if (!solid(mc, low.below())) return "\u00d6n\u00fcnde bo\u015fluk var, durdu";
		for (BlockPos b : new BlockPos[]{low, high}) {
			if (mc.level.getBlockState(b).getDestroySpeed(mc.level, b) < 0) return "K\u0131r\u0131lamayan blok, durdu";
		}
		return null;
	}

	private static boolean solid(Minecraft mc, BlockPos pos) {
		BlockState state = mc.level.getBlockState(pos);
		return !state.getCollisionShape(mc.level, pos).isEmpty();
	}

	/** Turns the view towards a point; speed 1 = instantly. */
	private static void look(Player p, Vec3 to, float speed) {
		Vec3 d = to.subtract(p.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
		float diff = ((yaw - p.getYRot()) % 360 + 540) % 360 - 180;
		p.setYRot(p.getYRot() + diff * speed);
		p.setXRot(p.getXRot() + (pitch - p.getXRot()) * speed);
	}

	private static void release(Minecraft mc) {
		mc.options.keyUp.setDown(false);
		mc.options.keyAttack.setDown(false);
	}

	private static void stop(Minecraft mc, String why) {
		mining = false;
		release(mc);
		Places.say(why);
	}
}
