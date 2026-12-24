package client.zenthra.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;

/** Turns a file of the player, .glb or .obj with its pictures beside it, into a {@link Model}: fewer triangles when there are too many, and one picture for all. */
public final class ModelReader {
	/** Why a file cannot be used: a key of the texts. */
	public static final class Unusable extends IOException {
		Unusable(String reason) {
			super(reason);
		}
	}

	private static final long BIGGEST = 128L * 1024 * 1024;
	private static final int MOST_READ = 3_000_000, LARGEST_IMAGE = 8192;
	private static final int PICTURE_BYTES = 340 * 1024;

	/** A picture, or null, and the colour over it. */
	private record Paint(BufferedImage image, float red, float green, float blue, float alpha, boolean solid) {}

	private static final Paint PLAIN = new Paint(null, 0.8f, 0.8f, 0.8f, 1, true);

	/** Three corners each, as in {@link Model}, but anywhere and of any size. */
	private float[] corners = new float[3 * Model.CORNER * 1024];
	private int used;
	/** The paint of each triangle. */
	private final List<Integer> painted = new ArrayList<>();
	private final List<Paint> paints = new ArrayList<>();

	private ModelReader() {}

	public static Model read(Path file) throws IOException {
		if (Files.size(file) > BIGGEST) throw new Unusable("too_large");
		var reader = new ModelReader();
		try {
			String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
			if (name.endsWith(".glb")) reader.glb(Files.readAllBytes(file));
			else if (name.endsWith(".obj")) reader.obj(file);
			else throw new Unusable("kind");
			return reader.finish();
		} catch (RuntimeException e) {
			throw new Unusable("unreadable");
		}
	}

	private void triangle(float[] a, float[] b, float[] c, int paint) throws IOException {
		if (painted.size() >= MOST_READ) throw new Unusable("too_large");
		if (used + 3 * Model.CORNER > corners.length) corners = Arrays.copyOf(corners, corners.length * 2);
		boolean bare = a[5] == 0 && a[6] == 0 && a[7] == 0;
		if (bare) {
			float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
			float x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
			for (float[] it : new float[][] {a, b, c}) {
				it[5] = x;
				it[6] = y;
				it[7] = z;
			}
		}
		for (float[] it : new float[][] {a, b, c}) {
			for (float value : it) if (!Float.isFinite(value)) throw new Unusable("unreadable");
			float length = (float) Math.sqrt(it[5] * it[5] + it[6] * it[6] + it[7] * it[7]);
			System.arraycopy(it, 0, corners, used, 5);
			for (int i = 5; i < 8; i++) corners[used + i] = length == 0 ? i == 6 ? 1 : 0 : it[i] / length;
			used += Model.CORNER;
		}
		painted.add(paint);
	}

	// ---- .obj, with its .mtl and pictures in the same folder

	private void obj(Path file) throws IOException {
		List<float[]> places = new ArrayList<>(), pictures = new ArrayList<>(), directions = new ArrayList<>();
		Map<String, Integer> materials = new HashMap<>();
		int paint = -1;
		// Some programs write names in the system's own alphabet: one byte, one letter, never refused.
		for (String line : Files.readAllLines(file, StandardCharsets.ISO_8859_1)) {
			String[] words = line.strip().split("\\s+");
			switch (words[0]) {
				case "v" -> places.add(numbers(words, 3));
				case "vt" -> pictures.add(numbers(words, 2));
				case "vn" -> directions.add(numbers(words, 3));
				case "mtllib" -> materials(file, line.strip().substring(6).strip(), materials);
				case "usemtl" -> paint = materials.getOrDefault(words.length > 1 ? words[1] : "", -1);
				case "f" -> {
					if (paint < 0) paint = lonely(file, materials);
					for (int i = 2; i + 1 < words.length; i++) triangle(corner(words[1], places, pictures, directions), corner(words[i], places, pictures, directions), corner(words[i + 1], places, pictures, directions), paint);
				}
				default -> {}
			}
		}
	}

	/** Without a material: the picture that has the name of the file, if there is one. */
	private int lonely(Path file, Map<String, Integer> materials) {
		Integer known = materials.get("");
		if (known != null) return known;
		String name = file.getFileName().toString();
		BufferedImage image = beside(file, name.substring(0, name.length() - 4) + ".png");
		paints.add(image == null ? PLAIN : new Paint(image, 1, 1, 1, 1, false));
		materials.put("", paints.size() - 1);
		return paints.size() - 1;
	}

	private void materials(Path file, String name, Map<String, Integer> into) throws IOException {
		Path list = sibling(file, name);
		if (list == null) return;
		String material = null;
		float[] colour = {0.8f, 0.8f, 0.8f};
		BufferedImage image = null;
		List<String> lines = new ArrayList<>(Files.readAllLines(list, StandardCharsets.ISO_8859_1));
		lines.add("newmtl");
		for (String line : lines) {
			String[] words = line.strip().split("\\s+");
			switch (words[0]) {
				case "newmtl" -> {
					if (material != null) {
						paints.add(image == null ? new Paint(null, colour[0], colour[1], colour[2], 1, true) : new Paint(image, 1, 1, 1, 1, false));
						into.put(material, paints.size() - 1);
					}
					material = words.length > 1 ? words[1] : null;
					colour = new float[] {0.8f, 0.8f, 0.8f};
					image = null;
				}
				case "Kd" -> colour = numbers(words, 3);
				// Its options come first: the name is what remains, or its last word.
				case "map_Kd" -> {
					String rest = line.strip().substring(6).strip();
					image = beside(file, rest);
					if (image == null) image = beside(file, words[words.length - 1]);
				}
				default -> {}
			}
		}
	}

	/** Only in the same folder or under it, whatever the file says. */
	private static Path sibling(Path file, String name) {
		try {
			Path folder = file.toAbsolutePath().getParent().normalize();
			for (String wanted : new String[] {name, name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)}) {
				Path found = folder.resolve(wanted).normalize();
				if (found.startsWith(folder) && Files.isRegularFile(found) && Files.size(found) <= BIGGEST) return found;
			}
		} catch (IOException | RuntimeException e) {
			// A name this system cannot have.
		}
		return null;
	}

	private static BufferedImage beside(Path file, String name) {
		Path found = sibling(file, name);
		try {
			return found == null ? null : image(Files.readAllBytes(found));
		} catch (IOException e) {
			return null;
		}
	}

	private static float[] corner(String word, List<float[]> places, List<float[]> pictures, List<float[]> directions) {
		String[] parts = word.split("/");
		float[] place = at(places, parts[0]);
		float[] picture = parts.length > 1 && !parts[1].isEmpty() ? at(pictures, parts[1]) : new float[] {0, 1};
		float[] direction = parts.length > 2 ? at(directions, parts[2]) : new float[3];
		return new float[] {place[0], place[1], place[2], picture[0], 1 - picture[1], direction[0], direction[1], direction[2]};
	}

	/** From one, or from the last one read when negative. */
	private static float[] at(List<float[]> all, String number) {
		int index = Integer.parseInt(number);
		return all.get(index < 0 ? all.size() + index : index - 1);
	}

	private static float[] numbers(String[] words, int count) {
		float[] numbers = new float[count];
		for (int i = 0; i < count; i++) numbers[i] = Float.parseFloat(words[i + 1]);
		return numbers;
	}

	// ---- .glb: everything in one file

	private JsonObject scene;
	private ByteBuffer data;

	private void glb(byte[] file) throws IOException {
		ByteBuffer in = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
		if (in.getInt() != 0x46546C67 || in.getInt() != 2) throw new Unusable("unreadable");
		in.getInt();
		while (in.remaining() >= 8) {
			int length = in.getInt(), kind = in.getInt();
			ByteBuffer part = in.slice(in.position(), length).order(ByteOrder.LITTLE_ENDIAN);
			if (kind == 0x4E4F534A) scene = JsonParser.parseString(StandardCharsets.UTF_8.decode(part).toString()).getAsJsonObject();
			else if (kind == 0x004E4942 && data == null) data = part;
			in.position(Math.min(in.position() + length, in.limit()));
		}
		for (JsonElement it : list(scene, "extensionsRequired")) if (it.getAsString().contains("compression") || it.getAsString().contains("meshopt")) throw new Unusable("compressed");
		Map<Integer, BufferedImage> images = new HashMap<>();
		for (JsonElement it : list(scene, "materials")) paints.add(paint(it.getAsJsonObject(), images));
		paints.add(PLAIN);
		JsonArray scenes = list(scene, "scenes");
		if (scenes.isEmpty()) for (int i = 0; i < list(scene, "nodes").size(); i++) node(i, unit(), 0);
		else for (JsonElement root : list(scenes.get(whole(scene, "scene", 0)).getAsJsonObject(), "nodes")) node(root.getAsInt(), unit(), 0);
	}

	private Paint paint(JsonObject material, Map<Integer, BufferedImage> images) throws IOException {
		JsonObject look = material.has("pbrMetallicRoughness") ? material.getAsJsonObject("pbrMetallicRoughness") : new JsonObject();
		float[] colour = {1, 1, 1, 1};
		JsonArray factor = list(look, "baseColorFactor");
		for (int i = 0; i < factor.size() && i < 4; i++) colour[i] = factor.get(i).getAsFloat();
		// Written as light, wanted as what a screen shows.
		for (int i = 0; i < 3; i++) colour[i] = (float) Math.pow(Math.clamp(colour[i], 0f, 1f), 1 / 2.2);
		BufferedImage image = null;
		if (look.has("baseColorTexture")) {
			JsonObject texture = list(scene, "textures").get(whole(look.getAsJsonObject("baseColorTexture"), "index", 0)).getAsJsonObject();
			if (!texture.has("source")) throw new Unusable("picture");
			int source = texture.get("source").getAsInt();
			image = images.get(source);
			if (image == null) {
				JsonObject found = list(scene, "images").get(source).getAsJsonObject();
				byte[] bytes;
				if (found.has("bufferView")) {
					ByteBuffer view = view(found.get("bufferView").getAsInt());
					bytes = new byte[view.remaining()];
					view.get(bytes);
				} else if (found.has("uri") && found.get("uri").getAsString().startsWith("data:")) bytes = Base64.getMimeDecoder().decode(found.get("uri").getAsString().replaceFirst("^[^,]*,", ""));
				else throw new Unusable("picture");
				image = image(bytes);
				images.put(source, image);
			}
		}
		boolean solid = !material.has("alphaMode") || material.get("alphaMode").getAsString().equals("OPAQUE");
		return new Paint(image, colour[0], colour[1], colour[2], colour[3], solid);
	}

	private void node(int index, float[] parent, int depth) throws IOException {
		if (depth > 64) throw new Unusable("unreadable");
		JsonObject node = list(scene, "nodes").get(index).getAsJsonObject();
		float[] own = unit();
		JsonArray matrix = list(node, "matrix");
		if (matrix.size() == 16) for (int i = 0; i < 16; i++) own[i] = matrix.get(i).getAsFloat();
		else {
			float[] move = three(node, "translation", 0), scale = three(node, "scale", 1), turn = {0, 0, 0, 1};
			JsonArray rotation = list(node, "rotation");
			for (int i = 0; i < rotation.size() && i < 4; i++) turn[i] = rotation.get(i).getAsFloat();
			float x = turn[0], y = turn[1], z = turn[2], w = turn[3];
			own = new float[] {
				(1 - 2 * (y * y + z * z)) * scale[0], 2 * (x * y + z * w) * scale[0], 2 * (x * z - y * w) * scale[0], 0,
				2 * (x * y - z * w) * scale[1], (1 - 2 * (x * x + z * z)) * scale[1], 2 * (y * z + x * w) * scale[1], 0,
				2 * (x * z + y * w) * scale[2], 2 * (y * z - x * w) * scale[2], (1 - 2 * (x * x + y * y)) * scale[2], 0,
				move[0], move[1], move[2], 1};
		}
		float[] all = new float[16];
		for (int column = 0; column < 4; column++) for (int row = 0; row < 4; row++) for (int i = 0; i < 4; i++) all[column * 4 + row] += parent[i * 4 + row] * own[column * 4 + i];
		if (node.has("mesh")) for (JsonElement it : list(list(scene, "meshes").get(node.get("mesh").getAsInt()).getAsJsonObject(), "primitives")) shape(it.getAsJsonObject(), all);
		for (JsonElement child : list(node, "children")) node(child.getAsInt(), all, depth + 1);
	}

	private void shape(JsonObject shape, float[] matrix) throws IOException {
		int kind = whole(shape, "mode", 4);
		// Points and lines have nothing to show.
		if (kind < 4 || kind > 6) return;
		JsonObject attributes = shape.getAsJsonObject("attributes");
		float[] places = values(attributes.get("POSITION").getAsInt(), 3);
		float[] directions = attributes.has("NORMAL") ? values(attributes.get("NORMAL").getAsInt(), 3) : null;
		float[] pictures = attributes.has("TEXCOORD_0") ? values(attributes.get("TEXCOORD_0").getAsInt(), 2) : null;
		int[] order;
		if (shape.has("indices")) {
			float[] read = values(shape.get("indices").getAsInt(), 1);
			order = new int[read.length];
			for (int i = 0; i < read.length; i++) order[i] = (int) read[i];
		} else {
			order = new int[places.length / 3];
			for (int i = 0; i < order.length; i++) order[i] = i;
		}
		int paint = whole(shape, "material", paints.size() - 1);
		int count = kind == 4 ? order.length / 3 : order.length - 2;
		for (int i = 0; i < count; i++) {
			int a, b, c;
			if (kind == 4) {
				a = order[i * 3];
				b = order[i * 3 + 1];
				c = order[i * 3 + 2];
			} else {
				a = kind == 6 ? order[0] : order[i];
				b = order[kind == 5 && i % 2 == 1 ? i + 2 : i + 1];
				c = order[kind == 5 && i % 2 == 1 ? i + 1 : i + 2];
			}
			triangle(corner(a, places, pictures, directions, matrix), corner(b, places, pictures, directions, matrix), corner(c, places, pictures, directions, matrix), paint);
		}
	}

	private static float[] corner(int index, float[] places, float[] pictures, float[] directions, float[] m) {
		float x = places[index * 3], y = places[index * 3 + 1], z = places[index * 3 + 2];
		float[] corner = {m[0] * x + m[4] * y + m[8] * z + m[12], m[1] * x + m[5] * y + m[9] * z + m[13], m[2] * x + m[6] * y + m[10] * z + m[14],
			pictures == null ? 0 : pictures[index * 2], pictures == null ? 0 : pictures[index * 2 + 1], 0, 0, 0};
		if (directions != null) {
			x = directions[index * 3];
			y = directions[index * 3 + 1];
			z = directions[index * 3 + 2];
			for (int i = 0; i < 3; i++) corner[5 + i] = m[i] * x + m[4 + i] * y + m[8 + i] * z;
		}
		return corner;
	}

	/** The numbers of an accessor, whatever they are written with. 32-bit indices stay exact up to 16 million, more than what is read. */
	private float[] values(int index, int each) throws IOException {
		JsonObject accessor = list(scene, "accessors").get(index).getAsJsonObject();
		int count = accessor.get("count").getAsInt(), type = accessor.get("componentType").getAsInt();
		if (count < 0 || count > MOST_READ * 3) throw new Unusable("too_large");
		float[] values = new float[count * each];
		if (!accessor.has("bufferView")) return values;
		JsonObject described = list(scene, "bufferViews").get(accessor.get("bufferView").getAsInt()).getAsJsonObject();
		ByteBuffer view = view(accessor.get("bufferView").getAsInt());
		int bytes = switch (type) {
			case 5120, 5121 -> 1;
			case 5122, 5123 -> 2;
			default -> 4;
		};
		int stride = whole(described, "byteStride", bytes * each), start = whole(accessor, "byteOffset", 0);
		boolean normal = accessor.has("normalized") && accessor.get("normalized").getAsBoolean();
		for (int i = 0; i < count; i++) for (int j = 0; j < each; j++) {
			int at = start + i * stride + j * bytes;
			values[i * each + j] = switch (type) {
				case 5120 -> view.get(at) / (normal ? 127f : 1);
				case 5121 -> (view.get(at) & 0xFF) / (normal ? 255f : 1);
				case 5122 -> view.getShort(at) / (normal ? 32767f : 1);
				case 5123 -> (view.getShort(at) & 0xFFFF) / (normal ? 65535f : 1);
				case 5125 -> view.getInt(at) & 0xFFFFFFFFL;
				default -> view.getFloat(at);
			};
		}
		return values;
	}

	private ByteBuffer view(int index) {
		JsonObject view = list(scene, "bufferViews").get(index).getAsJsonObject();
		return data.slice(whole(view, "byteOffset", 0), view.get("byteLength").getAsInt()).order(ByteOrder.LITTLE_ENDIAN);
	}

	private static float[] three(JsonObject from, String key, float otherwise) {
		JsonArray found = list(from, key);
		float[] three = {otherwise, otherwise, otherwise};
		for (int i = 0; i < found.size() && i < 3; i++) three[i] = found.get(i).getAsFloat();
		return three;
	}

	private static float[] unit() {
		return new float[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
	}

	private static JsonArray list(JsonObject from, String key) {
		return from.get(key) instanceof JsonArray found ? found : new JsonArray();
	}

	private static int whole(JsonObject from, String key, int otherwise) {
		return from.has(key) ? from.get(key).getAsInt() : otherwise;
	}

	// ---- What the game gets

	private Model finish() throws IOException {
		if (painted.isEmpty()) throw new Unusable("empty");
		float[] least = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, most = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		for (int i = 0; i < used; i += Model.CORNER) for (int axis = 0; axis < 3; axis++) {
			least[axis] = Math.min(least[axis], corners[i + axis]);
			most[axis] = Math.max(most[axis], corners[i + axis]);
		}
		float longest = Math.max(most[0] - least[0], Math.max(most[1] - least[1], most[2] - least[2]));
		if (!(longest > 0) || !Float.isFinite(longest)) throw new Unusable("empty");
		for (int i = 0; i < used; i += Model.CORNER) for (int axis = 0; axis < 3; axis++) corners[i + axis] = (corners[i + axis] - (least[axis] + most[axis]) / 2) / longest;
		boolean[] kept = lighter();
		// Only the paints still used.
		Map<Integer, Integer> cells = new HashMap<>();
		int triangles = 0;
		for (int i = 0; i < kept.length; i++) if (kept[i]) {
			cells.putIfAbsent(painted.get(i), cells.size());
			triangles++;
		}
		if (triangles == 0) throw new Unusable("empty");
		if (triangles > Model.MOST_TRIANGLES) throw new Unusable("too_large");
		int across = (int) Math.ceil(Math.sqrt(cells.size()));
		int cell = 4;
		for (int paint : cells.keySet()) if (paints.get(paint).image != null) cell = Math.max(cell, Math.max(paints.get(paint).image.getWidth(), paints.get(paint).image.getHeight()));
		cell = Math.max(1, Math.min(cell, Model.BIGGEST_PICTURE / across));
		byte[] picture = picture(cells, across, cell);
		while (picture.length > PICTURE_BYTES && cell > 8) {
			cell /= 2;
			picture = picture(cells, across, cell);
		}
		float[] all = new float[triangles * 3 * Model.CORNER];
		int to = 0;
		for (int i = 0; i < kept.length; i++) {
			if (!kept[i]) continue;
			int from = i * 3 * Model.CORNER;
			System.arraycopy(corners, from, all, to, 3 * Model.CORNER);
			int at = cells.get(painted.get(i));
			boolean plain = paints.get(painted.get(i)).image == null;
			for (int axis = 0; axis < 2; axis++) {
				float a = all[to + 3 + axis], b = all[to + Model.CORNER + 3 + axis], c = all[to + 2 * Model.CORNER + 3 + axis];
				// A picture repeated: the first time it is there. What spans several times is held at its edge.
				float first = (float) Math.floor(Math.min(a, Math.min(b, c)) + 1e-4f), inset = 0.5f / cell;
				int place = axis == 0 ? at % across : at / across;
				for (int corner = 0; corner < 3; corner++) {
					int here = to + corner * Model.CORNER + 3 + axis;
					all[here] = (place + (plain ? 0.5f : Math.clamp(all[here] - first, inset, 1 - inset))) / across;
				}
			}
			to += 3 * Model.CORNER;
		}
		return new Model(new Model.Fit(1, 0, 0, 0, 0, 0, 0), all, picture);
	}

	/** Which triangles are left once there are few enough: the corners that are close to one another become one. */
	private boolean[] lighter() {
		boolean[] all = new boolean[painted.size()];
		Arrays.fill(all, true);
		if (all.length <= Model.MOST_TRIANGLES) return all;
		float[] whole = Arrays.copyOf(corners, used);
		int least = 4, most = 512;
		while (most - least > 1) {
			int middle = (least + most) / 2;
			if (count(join(whole, middle)) <= Model.MOST_TRIANGLES) least = middle;
			else most = middle;
		}
		return join(whole, least);
	}

	private static int count(boolean[] kept) {
		int count = 0;
		for (boolean it : kept) if (it) count++;
		return count;
	}

	private boolean[] join(float[] whole, int cells) {
		Map<Long, float[]> middles = new HashMap<>();
		long[] at = new long[whole.length / Model.CORNER];
		for (int i = 0; i < at.length; i++) {
			int from = i * Model.CORNER;
			long key = 0;
			for (int axis = 0; axis < 3; axis++) key = key * 1024 + Math.round((whole[from + axis] + 0.5f) * cells);
			at[i] = key;
			float[] middle = middles.computeIfAbsent(key, it -> new float[4]);
			for (int axis = 0; axis < 3; axis++) middle[axis] += whole[from + axis];
			middle[3]++;
		}
		boolean[] kept = new boolean[at.length / 3];
		var seen = new java.util.HashSet<List<Long>>();
		for (int i = 0; i < kept.length; i++) {
			long a = at[i * 3], b = at[i * 3 + 1], c = at[i * 3 + 2];
			if (a == b || b == c || a == c) continue;
			long[] sorted = {a, b, c};
			Arrays.sort(sorted);
			kept[i] = seen.add(List.of(sorted[0], sorted[1], sorted[2]));
			for (int corner = 0; corner < 3; corner++) {
				float[] middle = middles.get(at[i * 3 + corner]);
				for (int axis = 0; axis < 3; axis++) corners[(i * 3 + corner) * Model.CORNER + axis] = middle[axis] / middle[3];
			}
		}
		return kept;
	}

	private byte[] picture(Map<Integer, Integer> cells, int across, int cell) throws IOException {
		var all = new BufferedImage(across * cell, across * cell, BufferedImage.TYPE_INT_ARGB);
		for (var it : cells.entrySet()) {
			Paint paint = paints.get(it.getKey());
			int left = it.getValue() % across * cell, top = it.getValue() / across * cell;
			var square = new BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB);
			if (paint.image != null) {
				// Halved step by step: at once, most of its points would be skipped.
				BufferedImage image = paint.image;
				while (image.getWidth() >= cell * 2 && image.getHeight() >= cell * 2) image = scaled(image, image.getWidth() / 2, image.getHeight() / 2);
				square = scaled(image, cell, cell);
			}
			for (int y = 0; y < cell; y++) for (int x = 0; x < cell; x++) {
				int from = paint.image == null ? -1 : square.getRGB(x, y);
				int alpha = paint.solid ? 255 : Math.round((from >>> 24) * paint.alpha);
				all.setRGB(left + x, top + y, alpha << 24 | Math.round((from >> 16 & 255) * paint.red) << 16 | Math.round((from >> 8 & 255) * paint.green) << 8 | Math.round((from & 255) * paint.blue));
			}
		}
		var bytes = new ByteArrayOutputStream();
		ImageIO.write(all, "png", bytes);
		return bytes.toByteArray();
	}

	private static BufferedImage scaled(BufferedImage image, int width, int height) {
		var scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = scaled.createGraphics();
		// The few big points of a Minecraft picture stay sharp.
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, width >= image.getWidth() ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(image, 0, 0, width, height, null);
		g.dispose();
		return scaled;
	}

	private static BufferedImage image(byte[] bytes) throws IOException {
		try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
			var readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) throw new Unusable("picture");
			var reader = readers.next();
			try {
				reader.setInput(in);
				if (reader.getWidth(0) > LARGEST_IMAGE || reader.getHeight(0) > LARGEST_IMAGE) throw new Unusable("too_large");
				return reader.read(0);
			} finally {
				reader.dispose();
			}
		}
	}
}
