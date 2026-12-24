package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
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

	@Test
	void aServerHasItsOwnSettings() {
		Config config = new Config(file());
		Sample sample = open(config);
		sample.size.set(1.5);
		config.setOwnSettings("a", true);
		config.at("a");
		assertEquals(1.5, sample.size.get());
		sample.size.set(0.7);
		sample.setEnabled(true);
		sample.setKey("key.keyboard.g");
		config.save();
		// Closed on the server: the usual settings are there at the next start.
		Config again = new Config(file());
		Sample after = open(again);
		assertEquals(1.5, after.size.get());
		assertFalse(after.enabled());
		assertEquals("key.keyboard.g", after.key());
		again.at("a");
		assertEquals(0.7, after.size.get());
		assertTrue(after.enabled());
		again.at("b");
		assertEquals(1.5, after.size.get());
		again.at("a");
		again.setOwnSettings("a", false);
		again.at("a");
		assertEquals(1.5, after.size.get());
		again.setOwnSettings("a", true);
		again.at("a");
		assertEquals(0.7, after.size.get());
		again.forget("a");
		assertEquals(1.5, after.size.get());
		assertTrue(again.servers().isEmpty());
	}

	@Test
	void playTimeIsCountedByPlaceAndByDay(@TempDir Path folder) {
		Path file = folder.resolve("zenthra/play_time.json");
		PlayLog log = new PlayLog(file);
		log.add("me", "world:a", "A", 10, true, 100, 1);
		log.add("me", "world:a", "A bis", 5, false, 101, 2);
		log.add("me", "server:b", "B", 7, true, 100 + PlayLog.KEPT_DAYS, 3);
		PlayLog.Log read = new PlayLog(file).of("me");
		assertEquals(new PlayLog.Spot("A bis", 15, 1, 2), read.spots().get("world:a"));
		assertEquals(Map.of(101L, 5L, 100L + PlayLog.KEPT_DAYS, 7L), read.days());
		assertTrue(log.of("other").spots().isEmpty());
	}

	@Test
	void framesAreMeasured(@TempDir Path folder) {
		PerfLog.Recorder recorder = new PerfLog.Recorder();
		for (int i = 0; i < 990; i++) recorder.frame(10_000_000);
		for (int i = 0; i < 10; i++) {
			recorder.frame(100_000_000);
			recorder.frame(10_000_000);
		}
		recorder.frame(9_000_000_000L);
		assertEquals(10_990, recorder.millis(), 20);
		assertEquals(92, recorder.fps());
		assertEquals(10, recorder.low());
		assertEquals(10, recorder.stutters());
		// Always slow is not a stutter.
		PerfLog.Recorder slow = new PerfLog.Recorder();
		for (int i = 0; i < 100; i++) slow.frame(60_000_000);
		assertEquals(0, slow.stutters());

		long minute = 60_000;
		assertEquals(PerfLog.Cause.WORLD, PerfLog.cause(100, 0, minute, 0, 0, 60, 8));
		assertEquals(PerfLog.Cause.MEMORY, PerfLog.cause(100, 0, minute, 0, 0.1, 5, 8));
		assertEquals(PerfLog.Cause.LIMIT, PerfLog.cause(60, 0, minute, 60, 0, 5, 16));
		assertEquals(PerfLog.Cause.DISTANCE, PerfLog.cause(40, 0, minute, 0, 0, 5, 16));
		assertEquals(PerfLog.Cause.GRAPHICS, PerfLog.cause(40, 0, minute, 0, 0, 5, 8));
		assertEquals(PerfLog.Cause.STUTTERS, PerfLog.cause(200, 30, minute, 0, 0, 5, 8));
		assertEquals(PerfLog.Cause.NONE, PerfLog.cause(200, 3, minute, 0, 0, 5, 8));

		PerfLog log = new PerfLog(folder.resolve("performance.json"));
		for (int i = 0; i < PerfLog.KEPT + 5; i++) log.add(new PerfLog.Session(i, "A", false, minute, i, 1, 0, 1, 0, 8, PerfLog.Cause.NONE));
		assertEquals(PerfLog.KEPT, new PerfLog(folder.resolve("performance.json")).sessions().size());
		assertEquals(PerfLog.KEPT + 4, log.sessions().getFirst().fps());
		log.clear();
		assertTrue(new PerfLog(folder.resolve("performance.json")).sessions().isEmpty());
	}

	@Test
	void anUnreadablePlayTimeIsKeptAside(@TempDir Path folder) throws IOException {
		Path file = folder.resolve("play_time.json");
		Files.writeString(file, "{oops");
		assertTrue(new PlayLog(file).of("me").days().isEmpty());
		assertTrue(Files.exists(folder.resolve("play_time.json.corrupt")));
	}

	@Test
	void worldStatisticsAreAdded() {
		WorldStats stats = new WorldStats();
		String world = "{\"stats\":{\"minecraft:custom\":{\"minecraft:play_time\":40,\"minecraft:walk_one_cm\":3,\"minecraft:sprint_one_cm\":4},"
			+ "\"minecraft:mined\":{\"minecraft:stone\":9,\"minecraft:dirt\":2}}}";
		assertEquals(40, stats.add(world));
		stats.add(world);
		stats.add("{}");
		assertEquals(14, stats.total("walked"));
		assertEquals(22, stats.total("mined"));
		assertEquals("minecraft:stone", stats.mostMined());
		assertNull(stats.mostKilled());
	}

	@Test
	void emojisAreReplacedOnlyWhereTheyAreMeant() {
		assertEquals("bravo 🔥 ♥", Emojis.replace("bravo :fire: :heart:"));
		assertEquals("/msg a :fire:", Emojis.replace("/msg a :fire:"));
		assertEquals("12:30:15 :inconnu:", Emojis.replace("12:30:15 :inconnu:"));
		assertEquals(6, Emojis.typed("salut :hea", 10));
		assertEquals(-1, Emojis.typed("12:30", 5));
		assertEquals(-1, Emojis.typed("/tp :hea", 8));
		assertEquals("heart", Emojis.matching("hea", 6).getFirst());
	}

	@Test
	void whatWouldHideAnotherFindsRoom() {
		Area map = new Area(330, 6, 90, 90);
		Area music = new Area(270, 40, 150, 40);
		Area room = music.apart(List.of(map), List.of(), 427, 240);
		assertEquals(new Area(270, 100, 150, 40), room);
		// Nothing to do, a letter too much, and no room at all.
		assertEquals(room, room.apart(List.of(map), List.of(), 427, 240));
		assertEquals(new Area(0, 0, 80, 16), new Area(0, 0, 80, 16).apart(List.of(new Area(74, 0, 40, 16)), List.of(), 427, 240));
		assertEquals(music, music.apart(List.of(new Area(0, 0, 427, 240)), List.of(), 427, 240));
		// Not over what must stay visible.
		assertNotEquals(room, music.apart(List.of(map), List.of(new Area(200, 100, 150, 40)), 427, 240));
	}

	@Test
	void skyBlockIsReadFromTheScreen() {
		String line = "§c1,240/1,500❤     §a420§a❈ Defense     §b310/600✎ Mana     §3+12.5 Mining";
		assertEquals(new SkyBlock.Stats(1240, 1500, 420, 310, 600), SkyBlock.stats(line, SkyBlock.Stats.NONE));
		assertEquals("§3+12.5 Mining", SkyBlock.without(line));
		// An ability takes the place of the defence for a moment.
		assertEquals(420, SkyBlock.stats("§c1,000/1,500❤     §b-50 Mana (§6Instant§b)     §b260/600✎ Mana", new SkyBlock.Stats(1240, 1500, 420, 310, 600)).defense());
		assertEquals(new SkyBlock.Board("1,234,567", "940", "Village"), SkyBlock.board(List.of("§707/12/26", " §7⏣ §bVillage 🏠", "Purse: §61,234,🍫567", "Bits: §b940", "§ewww.hypixel.net")));
		assertTrue(SkyBlock.here("§e§lSKYBLOCK CO-OP"));
		assertFalse(SkyBlock.here("BED WARS"));
	}
}
