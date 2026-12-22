package client.zenthra.modules;

import client.zenthra.core.Module;
import client.zenthra.core.Modules;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Keeps one of the game's own keys held, as a finger would. The game still decides what it allows. */
public final class HeldKey extends Module implements Modules.Ticking {
	private final Supplier<KeyMapping> key;

	public HeldKey(String id, Supplier<KeyMapping> key) {
		super(id, Category.MOVEMENT, false);
		this.key = key;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		// Only when it is up: with the game's "toggle" option, each press reverses the state.
		if (mc.player != null && mc.gui.screen() == null && !key.get().isDown()) key.get().setDown(true);
	}

	@Override
	protected void stopped() {
		KeyMapping held = key.get();
		if (held.isDown()) held.setDown(false);
		if (held.isDown()) held.setDown(true);
	}
}
