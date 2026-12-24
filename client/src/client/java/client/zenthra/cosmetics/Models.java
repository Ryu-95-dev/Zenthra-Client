package client.zenthra.cosmetics;

import client.zenthra.Zenthra;
import client.zenthra.core.BadgeService;
import client.zenthra.core.CapeReader;
import client.zenthra.core.Model;
import client.zenthra.core.ModelArt;
import client.zenthra.core.ModelReader;
import client.zenthra.hud.MapTexture;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/** The player's own 3D models, kept in config/zenthra/models, and those of the players around. Game thread, except {@link #read}. */
public final class Models {
	/** Before the number of a model of this computer, and before the fingerprint of someone else's. */
	public static final String OWN = "own:", THEIRS = "net:";
	private static final int MOST_THEIRS = 48;

	/** Read and drawn, not kept yet. */
	public record Found(Model model, byte[] art, String name) {}

	private static final class Kept {
		String name;
		Cosmetics.Place place;
		Model model;
		String fingerprint;
	}

	/** Ready to be drawn. */
	private static final class Shape {
		Model model;
		float[] corners;
		/** The picture of a model, and the texture of a cape: made once asked for. */
		MapTexture picture, cloth;
		boolean solid, cape, broken;
	}

	private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("zenthra/models");
	private static Map<String, Kept> own;
	private static final Map<String, Shape> shapes = new LinkedHashMap<>(16, 0.75f, true);
	private static int made;

	private Models() {}

	private static Map<String, Kept> own() {
		if (own != null) return own;
		own = new LinkedHashMap<>();
		Path list = FOLDER.resolve("models.json");
		if (!Files.exists(list)) return own;
		try {
			for (var it : JsonParser.parseString(Files.readString(list)).getAsJsonObject().entrySet()) {
				if (!it.getKey().matches("[0-9a-f]{8}")) continue;
				JsonObject about = it.getValue().getAsJsonObject();
				Kept kept = new Kept();
				kept.name = about.get("name").getAsString();
				kept.place = Cosmetics.Place.valueOf(about.get("place").getAsString());
				own.put(it.getKey(), kept);
			}
		} catch (IOException | RuntimeException e) {
			Zenthra.LOG.error("Modèles 3D illisibles", e);
		}
		return own;
	}

	private static void keepList() throws IOException {
		JsonObject all = new JsonObject();
		own().forEach((number, kept) -> {
			JsonObject about = new JsonObject();
			about.addProperty("name", kept.name);
			about.addProperty("place", kept.place.name());
			all.add(number, about);
		});
		put("models.json", all.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
	}

	/** Never half written. */
	private static void put(String name, byte[] bytes) throws IOException {
		Files.createDirectories(FOLDER);
		Path fresh = FOLDER.resolve(name + ".new");
		Files.write(fresh, bytes);
		Files.move(fresh, FOLDER.resolve(name), StandardCopyOption.REPLACE_EXISTING);
	}

	/** What the player has for this place, the last one added first. */
	public static List<String> all(Cosmetics.Place place) {
		return own().entrySet().stream().filter(it -> it.getValue().place == place).map(it -> OWN + it.getKey()).toList().reversed();
	}

	/** Null when it is not one of the player's. */
	public static String name(String id) {
		Kept kept = kept(id);
		return kept == null ? null : kept.name;
	}

	private static Kept kept(String id) {
		return id.startsWith(OWN) ? own().get(id.substring(OWN.length())) : null;
	}

	public static Model model(String id) {
		Kept kept = kept(id);
		if (kept == null) return null;
		if (kept.model == null) {
			try {
				kept.model = Model.read(Files.readAllBytes(FOLDER.resolve(id.substring(OWN.length()) + ".zmodel")));
			} catch (IOException e) {
				Zenthra.LOG.warn("Modèle 3D illisible : {}", e.getMessage());
				own().remove(id.substring(OWN.length()));
			}
		}
		return kept.model;
	}

	public static byte[] art(String id) {
		try {
			return kept(id) == null ? null : Files.readAllBytes(FOLDER.resolve(id.substring(OWN.length()) + ".png"));
		} catch (IOException e) {
			return null;
		}
	}

	/** Any thread: some files take a second or two. */
	public static Found read(Path file, Cosmetics.Place place) throws IOException {
		boolean cape = place == Cosmetics.Place.CAPE;
		Model model = cape ? CapeReader.read(file) : ModelReader.read(file);
		String name = file.getFileName().toString();
		name = name.substring(0, name.lastIndexOf('.')).replaceAll("[\\p{Cntrl}§]", "").strip();
		return new Found(cape ? model : model.with(first(model, place)), cape ? CapeReader.art(model) : ModelArt.draw(model, 128), name.isEmpty() ? "3D" : name.substring(0, Math.min(32, name.length())));
	}

	/** Against the back with its front outwards, or on the head looking where the player looks. */
	public static Model.Fit first(Model model, Cosmetics.Place place) {
		float[] sides = model.sides();
		return place == Cosmetics.Place.HEAD ? new Model.Fit(0.6f, 0, 0.47f + sides[1] * 0.3f, 0, 180, 0, 0) : new Model.Fit(0.9f, 0, -0.38f, 0.14f + sides[2] * 0.45f, 0, 0, 0);
	}

	/** Its id. */
	public static String keep(Found found, Cosmetics.Place place) throws IOException {
		String number = UUID.randomUUID().toString().substring(0, 8);
		put(number + ".zmodel", found.model.write());
		put(number + ".png", found.art);
		Kept kept = new Kept();
		kept.name = found.name;
		kept.place = place;
		own().put(number, kept);
		keepList();
		return OWN + number;
	}

	public static void rename(String id, String name) throws IOException {
		kept(id).name = name;
		keepList();
	}

	/** Shown at once; {@code keep}: written too. */
	public static void adjust(String id, Model.Fit fit, boolean keep) throws IOException {
		Kept kept = kept(id);
		if (kept == null || model(id) == null) return;
		kept.model = kept.model.with(fit);
		kept.fingerprint = null;
		Shape shape = shapes.get(id);
		if (shape != null) shape.model = kept.model;
		if (keep) put(id.substring(OWN.length()) + ".zmodel", kept.model.write());
	}

	public static void remove(String id) throws IOException {
		Kept kept = kept(id);
		if (kept == null) return;
		if (kept.place.setting().get().equals(id)) kept.place.setting().reset();
		own().remove(id.substring(OWN.length()));
		forget(shapes.remove(id));
		keepList();
		for (String kind : List.of(".zmodel", ".png")) Files.deleteIfExists(FOLDER.resolve(id.substring(OWN.length()) + kind));
	}

	/** What the others need to know which one it is, and to get it. */
	public static byte[] file(String id) {
		Model model = model(id);
		return model == null ? null : model.write();
	}

	// ---- Drawn

	/** Another player's, checked before. */
	public static void received(String fingerprint, Model model) {
		Shape shape = new Shape();
		shape.model = model;
		forget(shapes.put(THEIRS + fingerprint, shape));
		// Those not seen for the longest time go first.
		int many = 0;
		for (String id : shapes.keySet()) if (id.startsWith(THEIRS)) many++;
		for (Iterator<Map.Entry<String, Shape>> all = shapes.entrySet().iterator(); many > MOST_THEIRS && all.hasNext(); ) {
			var it = all.next();
			if (!it.getKey().startsWith(THEIRS)) continue;
			forget(it.getValue());
			all.remove();
			many--;
		}
	}

	public static boolean knows(String id) {
		return shapes.containsKey(id);
	}

	private static void forget(Shape shape) {
		if (shape == null) return;
		if (shape.picture != null) shape.picture.close();
		if (shape.cloth != null) shape.cloth.close();
	}

	/** Null while it is not there, or when it cannot be. */
	static Cosmetics.Piece piece(String id) {
		Shape shape = shape(id);
		if (shape == null) return null;
		shape.solid = true;
		return shape.picture == null ? null : new Cosmetics.Piece(shape.picture.id, shape.corners, 0, shape.model.fit());
	}

	/** The texture of a cape, or null in the same cases. */
	static Identifier cape(String id) {
		Shape shape = shape(id);
		if (shape == null) return null;
		shape.cape = true;
		return shape.cloth == null ? null : shape.cloth.id;
	}

	private static Shape shape(String id) {
		Shape shape = shapes.get(id);
		if (shape == null) {
			Model model = model(id);
			if (model == null) return null;
			shape = new Shape();
			shape.model = model;
			shapes.put(id, shape);
		}
		return shape;
	}

	/** Every tick: pictures are never given to the graphics card in the middle of a frame. */
	public static void tick() {
		for (Shape shape : shapes.values()) {
			boolean solid = shape.solid && shape.picture == null, cape = shape.cape && shape.cloth == null;
			if (!solid && !cape || shape.broken) continue;
			try (NativeImage image = NativeImage.read(new ByteArrayInputStream(shape.model.picture()))) {
				int side = image.getWidth(), height = solid ? side : Math.max(1, side / 2);
				MapTexture picture = new MapTexture("model/" + made++, side, height);
				// The upper half only for a cape, see CapeReader.
				image.copyRect(picture.image, 0, 0, 0, 0, side, height, false, false);
				picture.upload();
				if (solid) {
					shape.corners = squares(shape.model.corners());
					shape.picture = picture;
				} else shape.cloth = picture;
			} catch (IOException | RuntimeException e) {
				Zenthra.LOG.warn("Image d'un modèle 3D illisible : {}", e.getMessage());
				shape.broken = true;
			}
			return;
		}
	}

	/** The game draws shapes of four corners: the last of three is given twice. */
	private static float[] squares(float[] triangles) {
		int three = 3 * Model.CORNER;
		float[] squares = new float[triangles.length / 3 * 4];
		for (int i = 0; i < triangles.length / three; i++) {
			System.arraycopy(triangles, i * three, squares, i * 4 * Model.CORNER, three);
			System.arraycopy(triangles, i * three + 2 * Model.CORNER, squares, (i * 4 + 3) * Model.CORNER, Model.CORNER);
		}
		return squares;
	}

	/** {@code id} as the others know it. */
	public static String shared(String id) {
		if (!id.startsWith(OWN)) return id;
		if (model(id) == null) return Cosmetics.NOTHING;
		Kept kept = kept(id);
		if (kept.fingerprint == null) kept.fingerprint = BadgeService.fingerprint(file(id));
		return THEIRS + kept.fingerprint;
	}
}
