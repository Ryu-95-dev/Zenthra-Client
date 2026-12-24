package client.zenthra;

import client.zenthra.chat.BetterChat;
import client.zenthra.chat.ChatTools;
import client.zenthra.core.Config;
import client.zenthra.core.Modules;
import client.zenthra.cosmetics.Cosmetics;
import client.zenthra.cosmetics.Models;
import client.zenthra.emotes.Emotes;
import client.zenthra.hot.HotMods;
import client.zenthra.hud.Hud;
import client.zenthra.ui.HudEditor;
import client.zenthra.ui.ModLibrary;
import client.zenthra.ui.ModulesScreen;
import client.zenthra.visual.Badge;
import client.zenthra.visual.Visuals;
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
//? if >1.21.1 {
	private static final KeyMapping.Category KEYS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("zenthra", "main"));
//?} else {
/*	private static final String KEYS = "key.category.zenthra.main";
*///?}
	public static final KeyMapping MENU_KEY = key("menu", InputConstants.KEY_RSHIFT);
	public static final KeyMapping ZOOM_KEY = key("zoom", InputConstants.KEY_C);
	public static final KeyMapping EMOTES_KEY = key("emotes", InputConstants.KEY_B);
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
		Visuals.register(modules());
		Cosmetics.register();
		modules().add(Emotes.INSTANCE);
		modules().add(BetterChat.CHAT);
		ChatTools.register();
		// The game's options are not read yet: modules may use them once it has started.
		client.zenthra.lobby.Lobby.watch();
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			CONFIG.load();
			HotMods.INSTANCE.start();
			LOG.info("Zenthra prêt : {} modules", modules().all().size());
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			CONFIG.save();
			ModLibrary.INSTANCE.confirm();
			PlayTime.stop();
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (MENU_KEY.consumeClick()) if (client.gui.screen() == null) client.gui.setScreen(UI.hudFirst.get() ? new HudEditor(null) : new ModulesScreen(null, null));
			while (EDITOR_KEY.consumeClick()) if (client.gui.screen() == null) client.gui.setScreen(new HudEditor(null));
			while (EMOTES_KEY.consumeClick()) if (client.gui.screen() == null) Emotes.pressed();
			Emotes.tick();
			while (STOPWATCH_KEY.consumeClick()) Hud.stopwatch.toggle();
			while (STOPWATCH_CLEAR_KEY.consumeClick()) Hud.stopwatch.clear();
			CONFIG.at(Hud.perServer());
			modules().tick();
			PlayTime.tick(client);
			Badge.tick(client);
			Models.tick();
			ModLibrary.INSTANCE.watch(client);
			CONFIG.tick();
		});
	}

	/** Writes the settings a moment later. */
	public static void changed() {
		CONFIG.changed();
	}

	public static Config config() {
		return CONFIG;
	}

	/** The HUD arrangements saved by the player. */
	public static JsonObject presets() {
		return CONFIG.presets();
	}

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("zenthra.key." + name, code, KEYS));
	}
}
