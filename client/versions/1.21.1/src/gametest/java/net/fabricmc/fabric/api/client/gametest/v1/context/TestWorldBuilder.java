package net.fabricmc.fabric.api.client.gametest.v1.context;

import client.zenthra.test.driver.Driver;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** A flat and quiet world, or an ordinary one. */
public final class TestWorldBuilder {
	private boolean flat = true;
	private final Settings settings = new Settings();

	public static final class Settings {
		private String seed = "1";

		public void setSeed(String seed) {
			this.seed = seed;
		}
	}

	public TestWorldBuilder setUseConsistentSettings(boolean flat) {
		this.flat = flat;
		return this;
	}

	public TestWorldBuilder adjustSettings(Consumer<Settings> change) {
		change.accept(settings);
		return this;
	}

	public TestSingleplayerContext create() {
		Driver.run(mc -> {
			var rules = new GameRules();
			if (flat) for (var rule : java.util.List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING)) rules.getRule(rule).set(false, null);
			var preset = flat ? WorldPresets.FLAT : WorldPresets.NORMAL;
			mc.createWorldOpenFlows().createFreshLevel("essai-" + System.currentTimeMillis(), new LevelSettings("Essai", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(WorldOptions.parseSeed(settings.seed).orElse(1), !flat, false), all -> all.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(preset).value().createWorldDimensions(), mc.screen);
			return null;
		});
		new ClientGameTestContext().waitFor(mc -> mc.level != null && mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null, 1200);
		Driver.waitTicks(20);
		return new TestSingleplayerContext();
	}
}
