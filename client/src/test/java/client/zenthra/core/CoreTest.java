package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoreTest {
	static class Sample extends Module implements Modules.Ticking {
		final Setting.Slider size = add(new Setting.Slider("size", 1, 0.5, 2, 0.1));
		final Setting.Choice side = add(new Setting.Choice("side", "left", "right"));
		final Setting.Color color = add(new Setting.Color("color", 0xFF8B5CF6));
		final Setting.Toggle shadow = add(new Setting.Toggle("shadow", true));
		int ticks;
		boolean broken;

		Sample(String id) {
			super(id, Category.HUD, false);
		}

		@Override
		public void tick() {
			if (broken) throw new IllegalStateException("test");
			ticks++;
		}
	}

	@TempDir
	Path dir;

	private Path file() {
		return dir.resolve("zenthra/config.json");
	}

	private Sample open(Config config) {
		Sample sample = config.modules().add(new Sample("sample"));
		config.load();
		return sample;
	}

	@Test
	void settingsSurviveARestart() {
		Config config = new Config(file());
		Sample before = open(config);
		before.setEnabled(true);
		before.setFavorite(true);
		before.setKey("key.keyboard.g");
		before.size.set(1.3);
		before.side.set("right");
		before.color.set(0x80FFFFFF);
		before.shadow.set(false);
		for (int i = 0; i <= 20; i++) config.tick();

		Sample after = open(new Config(file()));
		assertTrue(after.enabled() && after.favorite());
		assertEquals("key.keyboard.g", after.key());
		assertEquals(1.3, after.size.get());
		assertEquals("right", after.side.get());
		assertEquals(0x80FFFFFF, after.color.get());
		assertFalse(after.shadow.get());
	}

	@Test
	void wrongValuesAreCorrected() throws IOException {
		Files.createDirectories(file().getParent());
		Files.writeString(file(), """
			{"modules": {"sample": {"enabled": "yes", "key": [], "settings":
			{"size": 99, "side": "up", "color": "red", "shadow": 3}}}}""");
		Sample sample = open(new Config(file()));
		assertFalse(sample.enabled());
		assertEquals(Module.NO_KEY, sample.key());
		assertEquals(2, sample.size.get());
		assertEquals("left", sample.side.get());
		assertEquals(0xFF8B5CF6, sample.color.get());
		assertTrue(sample.shadow.get());
	}

	@Test
	void aDamagedFileFallsBackToTheCopy() throws IOException {
		Config config = new Config(file());
		Sample sample = open(config);
		sample.setEnabled(true);
		config.save();
		config.save();
		Files.writeString(file(), "{\"modules\": {");
		assertTrue(open(new Config(file())).enabled());
		assertTrue(Files.exists(dir.resolve("zenthra/config.json.corrupt")));
	}

	@Test
	void unknownModulesAreKept() throws IOException {
		Files.createDirectories(file().getParent());
		Files.writeString(file(), "{\"later\": 1, \"modules\": {\"future\": {\"enabled\": true}}}");
		Config config = new Config(file());
		open(config);
		config.save();
		String text = Files.readString(file());
		assertTrue(text.contains("future") && text.contains("later") && text.contains("sample"));
	}

	@Test
	void onlyEnabledModulesRunAndAFailingOneIsSwitchedOff() {
		Modules modules = new Modules(() -> {});
		Sample on = modules.add(new Sample("on"));
		Sample off = modules.add(new Sample("off"));
		Sample broken = modules.add(new Sample("broken"));
		on.setEnabled(true);
		broken.setEnabled(true);
		broken.broken = true;
		modules.tick();
		modules.tick();
		assertEquals(2, on.ticks);
		assertEquals(0, off.ticks);
		assertFalse(broken.enabled());
	}

	@Test
	void aKeySwitchesItsModule() {
		Modules modules = new Modules(() -> {});
		Sample sample = modules.add(new Sample("sample"));
		modules.keyPressed(Module.NO_KEY);
		assertFalse(sample.enabled());
		sample.setKey("key.keyboard.g");
		modules.keyPressed("key.keyboard.g");
		assertTrue(sample.enabled());
	}

	@Test
	void slidersFollowTheirSteps() {
		Setting.Slider slider = new Setting.Slider("s", 1, 0, 1, 0.1);
		slider.set(0.32);
		assertEquals(0.3, slider.get());
		slider.set(Double.NaN);
		assertEquals(0.3, slider.get());
	}

	@Test
	void coloursSurviveTheTripThroughHsv() {
		for (int rgb : new int[] {0, 0xFFFFFF, 0x8B5CF6, 0xFF0000, 0x00FF00, 0x0000FF, 0x123456, 0x808080, 0xFFFF00})
			assertEquals(Integer.toHexString(rgb), Integer.toHexString(Hsv.of(rgb).rgb()));
	}

	@Test
	void aPlaceHoldsToItsSide() {
		Place place = Place.of(300, 4, 96, 20, 400, 240);
		assertEquals(new Place(2, 0, -4, 4), place);
		// Longer text, larger window: still 4 from the right.
		assertEquals(400 - 4 - 120, place.left(120, 400));
		assertEquals(640 - 4 - 96, place.left(96, 640));
		assertEquals(place, Place.parse(place.toString()));
		assertEquals(new Place(1, 1, 0, 0), Place.of(150, 100, 100, 40, 400, 240));
		// A window too small for its distance: never out of the screen.
		assertEquals(0, new Place(2, 0, -300, 0).left(50, 200));
		assertEquals(150, new Place(0, 0, 900, 0).left(50, 200));
		assertThrows(IllegalArgumentException.class, () -> Place.parse("3 0 1 1"));
		assertThrows(IllegalArgumentException.class, () -> Place.parse("0 0 NaN 1"));
	}

	@Test
	void snappingFindsTheNearestLine() {
		var others = java.util.List.of(new Snap.Span(50, 90));
		assertEquals(new Snap(4, 4), Snap.to(6, 30, 400, others, 5, 0));
		assertEquals(new Snap(185, 200), Snap.to(183, 30, 400, others, 5, 0));
		assertEquals(new Snap(50, 50), Snap.to(51, 30, 400, others, 5, 0));
		assertEquals(new Snap(92, 90), Snap.to(93, 30, 400, others, 5, 0));
		Snap free = Snap.to(131, 30, 400, others, 5, 0);
		assertTrue(free.start() == 131 && Double.isNaN(free.guide()));
		assertEquals(128, Snap.to(131, 30, 400, others, 5, 8).start());
	}

	@Test
	void presetsKeepTheKeyAndSurviveARestart() {
		Config config = new Config(file());
		Sample sample = open(config);
		sample.setKey("key.keyboard.g");
		sample.size.set(1.5);
		config.presets().add("mine", sample.snapshot());
		config.changed();
		sample.reset();
		config.save();

		Config again = new Config(file());
		Sample after = open(again);
		assertEquals(1.0, after.size.get());
		after.restore(again.presets().getAsJsonObject("mine"));
		assertEquals(1.5, after.size.get());
		assertEquals("key.keyboard.g", after.key());
	}
}
