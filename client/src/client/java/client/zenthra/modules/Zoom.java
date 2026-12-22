package client.zenthra.modules;

import client.zenthra.Zenthra;
import client.zenthra.core.Module;
import client.zenthra.core.Setting;
import net.minecraft.client.Minecraft;

/** Narrows the field of view while its key is held. */
public final class Zoom extends Module {
	private static final double SPEED = 14;

	private final Setting.Slider level = add(new Setting.Slider("level", 4, 1.5, 10, 0.5));
	private final Setting.Toggle smooth = add(new Setting.Toggle("smooth", true));
	private double current = 1;
	private long lastFrame;

	public Zoom() {
		super("zoom", Category.MOVEMENT, true);
	}

	/** Called for every frame: what the field of view is multiplied by. */
	public double factor() {
		if (!enabled()) return 1;
		double target = Zenthra.ZOOM_KEY.isDown() && Minecraft.getInstance().gui.screen() == null ? 1 / level.get() : 1;
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;
		current = smooth.get() ? current + (target - current) * (1 - Math.exp(-seconds * SPEED)) : target;
		if (Math.abs(current - target) < 1e-3) current = target;
		return current;
	}

	@Override
	protected void stopped() {
		current = 1;
	}
}
