package client.zenthra.visual;

import client.zenthra.core.Module;
import client.zenthra.core.Modules;
import client.zenthra.core.Setting;
import client.zenthra.lobby.Lobby;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

/** What the game draws, a little differently. Read by the mixins, for every frame: nothing is computed while a module is off. */
public final class Visuals {
	/** Enough for the darkest cave: the game's own slider stops at 1. */
	private static final double FULL = 15;

	private static final class Plain extends Module {
		Plain(String id) {
			super(id, Category.VISUAL, false);
		}
	}

	private static final class Overlays extends Module {
		final Setting.Slider fire = add(new Setting.Slider("fire", 0.4, 0, 1, 0.05));
		final Setting.Slider fireOpacity = add(new Setting.Slider("fire_opacity", 0.7, 0, 1, 0.05));
		final Setting.Slider shield = add(new Setting.Slider("shield", 0.5, 0, 1, 0.05));

		Overlays() {
			super("overlays", Category.VISUAL, false);
		}
	}

	private static final class Outline extends Module {
		final Setting.Color color = add(new Setting.Color("color", 0xFF8B5CF6));
		final Setting.Slider width = add(new Setting.Slider("width", 2, 1, 6, 0.5));

		Outline() {
			super("block_outline", Category.VISUAL, false);
		}
	}

	private static final class Mount extends Module {
		final Setting.Slider opacity = add(new Setting.Slider("opacity", 0.4, 0, 0.95, 0.05));

		Mount() {
			super("mount_opacity", Category.VISUAL, false);
		}
	}

	static final class Blur extends Module {
		final Setting.Slider strength = add(new Setting.Slider("strength", 0.5, 0.1, 0.9, 0.05));

		Blur() {
			super("motion_blur", Category.VISUAL, false);
		}
	}

	private static final Module BRIGHT = new Plain("full_bright");
	private static final Overlays OVERLAYS = new Overlays();
	private static final Outline OUTLINE = new Outline();
	private static final Mount MOUNT = new Mount();
	static final Blur BLUR = new Blur();

	private Visuals() {}

	public static void register(Modules modules) {
		modules.add(BRIGHT);
		modules.add(OVERLAYS);
		modules.add(OUTLINE);
		modules.add(MOUNT);
		modules.add(BLUR);
	}

	/** The darkness of the Warden stays what it is. */
	public static Object brightness(Object chosen) {
		LocalPlayer player = Minecraft.getInstance().player;
		return BRIGHT.enabled() && !Lobby.active() && player != null && !player.hasEffect(MobEffects.DARKNESS) ? (Object) FULL : chosen;
	}

	/** How much lower the fire is drawn; half the screen hides it all. */
	public static float fireDrop() {
		return OVERLAYS.enabled() ? (float) (1 - OVERLAYS.fire.get()) * 0.5f : 0;
	}

	/** 1: as the game draws it. */
	public static float fireOpacity() {
		return OVERLAYS.enabled() ? OVERLAYS.fireOpacity.get().floatValue() : 1;
	}

	public static float shieldDrop(ItemStack held) {
		return OVERLAYS.enabled() && held.getItem() instanceof ShieldItem ? (float) (1 - OVERLAYS.shield.get()) * 0.5f : 0;
	}

	public static int outlineColor(int color) {
		// None on a photo.
		return PhotoCamera.active() ? 0 : OUTLINE.enabled() ? OUTLINE.color.get() : color;
	}

//? if <1.21.11
//	public static float lineScale = 1;
	public static float outlineWidth(float width) {
		return OUTLINE.enabled() ? width * OUTLINE.width.get().floatValue() : width;
	}

	/** Of what the player rides, seen from its back. 1: as the game draws it. */
	public static float opacity(Entity entity) {
		if (!MOUNT.enabled()) return 1;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.player.getVehicle() == entity ? MOUNT.opacity.get().floatValue() : 1;
	}
}
