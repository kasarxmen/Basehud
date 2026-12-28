package dev.basehud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.RemotePlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Freecam {
	private static RemotePlayer camera;
	private static float yaw, pitch, bodyYaw, bodyPitch;
	private static boolean markers, arrows, tracers;
	private static boolean allowed = load();

	private Freecam() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("basehud-freecam.txt");
	}

	private static boolean load() {
		try { return Files.readString(file()).trim().equals("true"); } catch (IOException e) { return false; }
	}

	public static boolean allowed() {
		return allowed;
	}

	public static void toggleAllowed() {
		allowed = !allowed;
		try { Files.writeString(file(), String.valueOf(allowed)); } catch (IOException ignored) {}
	}

	public static boolean active() {
		return camera != null;
	}

	/** Remembers where the player is looking; call right before toggle. */
	static void remember(Minecraft mc) {
		if (mc.player == null || active()) return;
		bodyYaw = mc.player.getYRot();
		bodyPitch = mc.player.getXRot();
	}

	public static void toggle(Minecraft mc) {
		if (active()) { stop(mc); return; }
		if (!allowed) { Places.say("Free cam ayarlardan kapal\u0131"); return; }
		if (mc.player == null || mc.level == null) return;
		if (!mc.player.onGround()) { Places.say("\u00d6nce yere bas"); return; }

		camera = new RemotePlayer(mc.level, mc.player.getGameProfile());
		camera.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
		yaw = bodyYaw;
		pitch = bodyPitch;
		rotate();
		camera.setOldPosAndRot();

		markers = Config.showMarkers;
		arrows = Config.showArrows;
		tracers = Config.showTracers;
		Config.showMarkers = Config.showArrows = Config.showTracers = false;

		// release keys that auto mining may be holding
		mc.options.keyUp.setDown(false);
		mc.options.keyAttack.setDown(false);

		mc.player.input = new ClientInput();
		mc.setCameraEntity(camera);
		Places.say("Free cam a\u00e7\u0131k");
	}

	public static void stop(Minecraft mc) {
		if (!active()) return;
		camera = null;
		Config.showMarkers = markers;
		Config.showArrows = arrows;
		Config.showTracers = tracers;
		if (mc.player != null) {
			mc.player.input = new KeyboardInput(mc.options);
			mc.setCameraEntity(mc.player);
		}
		Places.say("Free cam kapal\u0131");
	}

	/** Start of each tick: move the camera and block clicks. */
	public static void tick(Minecraft mc) {
		if (!active()) return;
		if (mc.player == null || mc.level != camera.level() || mc.screen != null || mc.player.hurtTime > 0) {
			stop(mc);
			return;
		}
		while (mc.options.keyAttack.consumeClick()) {}
		while (mc.options.keyUse.consumeClick()) {}
		mc.options.keyAttack.setDown(false);
		mc.options.keyUse.setDown(false);

		double speed = mc.options.keySprint.isDown() ? 1.8 : 0.6;
		double forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
		double side = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
		double up = (mc.options.keyJump.isDown() ? 1 : 0) - (mc.options.keyShift.isDown() ? 1 : 0);
		double rad = Math.toRadians(yaw);

		camera.setOldPosAndRot();
		camera.setPos(
				camera.getX() + (-Math.sin(rad) * forward - Math.cos(rad) * side) * speed,
				camera.getY() + up * speed,
				camera.getZ() + (Math.cos(rad) * forward - Math.sin(rad) * side) * speed);
	}

	/** Every frame: mouse movement turns the camera, not the player. */
	public static void frame(Minecraft mc) {
		if (!active() || mc.player == null) return;
		yaw += mc.player.getYRot() - bodyYaw;
		pitch = Math.max(-90, Math.min(90, pitch + mc.player.getXRot() - bodyPitch));
		mc.player.setYRot(bodyYaw);
		mc.player.setXRot(bodyPitch);
		rotate();
	}

	private static void rotate() {
		camera.setYRot(yaw);
		camera.setXRot(pitch);
		camera.setYHeadRot(yaw);
		camera.yRotO = yaw;
		camera.xRotO = pitch;
		camera.yHeadRotO = yaw;
	}
}
