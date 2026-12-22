package client.zenthra;

import client.zenthra.core.Config;
import client.zenthra.core.Modules;
import client.zenthra.hud.Hud;
import client.zenthra.ui.HudEditor;
import client.zenthra.ui.ModulesScreen;
import client.zenthra.modules.HeldKey;
import client.zenthra.modules.Interface;
import client.zenthra.modules.Zoom;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Zenthra implements ClientModInitializer {
	public static final String VERSION = FabricLoader.getInstance().getModContainer("zenthra").orElseThrow().getMetadata().getVersion().getFriendlyString().split("\\+")[0];
	public static final Logger LOG = LoggerFactory.getLogger("Zenthra");

	private static final Config CONFIG = new Config(FabricLoader.getInstance().getConfigDir().resolve("zenthra/config.json"));
	private static final KeyMapping.Category KEYS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("zenthra", "main"));
	public static final KeyMapping MENU_KEY = key("menu", InputConstants.KEY_RSHIFT);
	public static final KeyMapping ZOOM_KEY = key("zoom", InputConstants.KEY_C);
	/** Without a key at first, as for every rarely used function. */
	private static final KeyMapping EDITOR_KEY = key("hud", InputConstants.UNKNOWN.getValue());
	private static final KeyMapping STOPWATCH_KEY = key("stopwatch", InputConstants.UNKNOWN.getValue());
	private static final KeyMapping STOPWATCH_CLEAR_KEY = key("stopwatch_clear", InputConstants.UNKNOWN.getValue());

	public static final Interface UI = modules().add(new Interface());
	public static final Zoom ZOOM = modules().add(new Zoom());

	public static Modules modules() {
		return CONFIG.modules();
	}

	@Override
	public void onInitializeClient() {
		Minecraft mc = Minecraft.getInstance();
		modules().add(new HeldKey("toggle_sprint", () -> mc.options.keySprint));
		modules().add(new HeldKey("toggle_sneak", () -> mc.options.keyShift));
		Hud.register(modules());
		// The game's options are not read yet: modules may use them once it has started.
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			CONFIG.load();
			LOG.info("Zenthra prêt : {} modules", modules().all().size());
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			CONFIG.save();
			PlayTime.stop();
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (MENU_KEY.consumeClick()) if (client.gui.screen() == null) client.gui.setScreen(new ModulesScreen(null, null));
			while (EDITOR_KEY.consumeClick()) if (client.gui.screen() == null) client.gui.setScreen(new HudEditor(null));
			while (STOPWATCH_KEY.consumeClick()) Hud.stopwatch.toggle();
			while (STOPWATCH_CLEAR_KEY.consumeClick()) Hud.stopwatch.clear();
			modules().tick();
			PlayTime.tick(client);
			CONFIG.tick();
		});
	}

	/** Writes the settings a moment later. */
	public static void changed() {
		CONFIG.changed();
	}

	/** The HUD arrangements saved by the player. */
	public static JsonObject presets() {
		return CONFIG.presets();
	}

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("zenthra.key." + name, code, KEYS));
	}
}
