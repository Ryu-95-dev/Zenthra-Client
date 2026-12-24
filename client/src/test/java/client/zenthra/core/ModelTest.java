package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModelTest {
	@TempDir Path folder;

	private static byte[] picture(int side, int argb) throws IOException {
		var image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) image.setRGB(x, y, argb);
		var bytes = new ByteArrayOutputStream();
		ImageIO.write(image, "png", bytes);
		return bytes.toByteArray();
	}

	private static int colour(Model model, int corner) throws IOException {
		BufferedImage picture = ImageIO.read(new ByteArrayInputStream(model.picture()));
		int at = corner * Model.CORNER + 3;
		return picture.getRGB((int) (model.corners()[at] * picture.getWidth()), (int) (model.corners()[at + 1] * picture.getHeight()));
	}

	/** One triangle, 4 wide and 2 high, moved by its node and twice as big, blue from a picture inside the file. */
	private byte[] glb(String extra) throws IOException {
		byte[] picture = picture(4, 0xFF0000FF);
		var data = ByteBuffer.allocate(36 + 24 + 8 + picture.length + 4).order(ByteOrder.LITTLE_ENDIAN);
		for (float it : new float[] {0, 0, 0, 4, 0, 0, 0, 2, 0, 0, 0, 1, 0, 0, 1}) data.putFloat(it);
		for (short it : new short[] {0, 1, 2, 0}) data.putShort(it);
		data.put(picture);
		String json = """
			{"asset":{"version":"2.0"},%s"scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0,"translation":[50,0,0],"scale":[2,2,2]}],
			"meshes":[{"primitives":[{"attributes":{"POSITION":0,"TEXCOORD_0":1},"indices":2,"material":0}]}],
			"materials":[{"pbrMetallicRoughness":{"baseColorTexture":{"index":0}}}],"textures":[{"source":0}],"images":[{"bufferView":3,"mimeType":"image/png"}],
			"accessors":[{"bufferView":0,"componentType":5126,"count":3,"type":"VEC3"},{"bufferView":1,"componentType":5126,"count":3,"type":"VEC2"},{"bufferView":2,"componentType":5123,"count":3,"type":"SCALAR"}],
			"bufferViews":[{"buffer":0,"byteLength":36},{"buffer":0,"byteOffset":36,"byteLength":24},{"buffer":0,"byteOffset":60,"byteLength":6},{"buffer":0,"byteOffset":68,"byteLength":%d}]}""".formatted(extra, picture.length);
		byte[] text = json.getBytes(StandardCharsets.UTF_8);
		text = Arrays.copyOf(text, (text.length + 3) / 4 * 4);
		for (int i = 0; i < text.length; i++) if (text[i] == 0) text[i] = ' ';
		var file = ByteBuffer.allocate(28 + text.length + data.capacity()).order(ByteOrder.LITTLE_ENDIAN);
		file.putInt(0x46546C67).putInt(2).putInt(file.capacity()).putInt(text.length).putInt(0x4E4F534A).put(text).putInt(data.capacity()).putInt(0x004E4942).put(data.array());
		return file.array();
	}

	private Model read(String name, byte[] bytes) throws IOException {
		return ModelReader.read(Files.write(folder.resolve(name), bytes));
	}

	@Test
	void aGlbBecomesAModelOfTheRightShape() throws IOException {
		Model model = read("Epee.GLB", glb(""));
		assertEquals(1, model.triangles());
		assertArrayEquals(new float[] {1, 0.5f, 0}, model.sides(), 1e-4f);
		assertEquals(0xFF0000FF, colour(model, 0));
		assertEquals(1, Math.abs(model.corners()[7]), 1e-4f);
	}

	@Test
	void anObjFindsItsPictureAndItsColours() throws IOException {
		Files.write(folder.resolve("lame.png"), picture(8, 0xFF00FF00));
		Files.writeString(folder.resolve("a.mtl"), "newmtl lame\nmap_Kd C:\\ailleurs\\lame.png\nnewmtl poignee\nKd 1 0 0\n");
		Model model = read("a.obj", "mtllib a.mtl\nv 0 0 0\nv 1 0 0\nv 1 1 0\nv 0 1 0\nvt 0 0\nvt 1 1\nusemtl lame\nf 1/1 2/1 3/2 4/2\nusemtl poignee\nf -4 -3 -1\n".getBytes(StandardCharsets.UTF_8));
		assertEquals(3, model.triangles());
		assertEquals(0xFF00FF00, colour(model, 0));
		assertEquals(0xFFFF0000, colour(model, 6));
	}

	@Test
	void nothingIsReadOutsideOfTheFolder() throws IOException {
		Path inside = Files.createDirectory(folder.resolve("dedans"));
		Files.write(folder.resolve("secret.png"), picture(8, 0xFF00FF00));
		Files.writeString(inside.resolve("a.mtl"), "newmtl x\nKd 1 0 0\nmap_Kd ../secret.png\n");
		Model model = ModelReader.read(Files.writeString(inside.resolve("a.obj"), "mtllib a.mtl\nv 0 0 0\nv 1 0 0\nv 1 1 0\nusemtl x\nf 1 2 3\n"));
		assertEquals(0xFFFF0000, colour(model, 0));
	}

	@Test
	void aHeavyModelBecomesLightAndKeepsItsShape() throws IOException {
		var text = new StringBuilder();
		int around = 150, high = 150;
		for (int i = 0; i <= high; i++) for (int j = 0; j < around; j++) {
			double up = Math.PI * i / high, turn = 2 * Math.PI * j / around;
			text.append("v ").append(Math.sin(up) * Math.cos(turn)).append(' ').append(2 * Math.cos(up)).append(' ').append(Math.sin(up) * Math.sin(turn)).append('\n');
		}
		for (int i = 0; i < high; i++) for (int j = 0; j < around; j++) text.append("f ").append(i * around + j + 1).append(' ').append(i * around + (j + 1) % around + 1).append(' ').append((i + 1) * around + (j + 1) % around + 1).append(' ').append((i + 1) * around + j + 1).append('\n');
		Model model = read("boule.obj", text.toString().getBytes(StandardCharsets.UTF_8));
		assertTrue(model.triangles() <= Model.MOST_TRIANGLES && model.triangles() > 1500, model.triangles() + " triangles");
		assertArrayEquals(new float[] {0.5f, 1, 0.5f}, model.sides(), 0.05f);
		assertTrue(model.write().length <= Model.BIGGEST_FILE);
	}

	@Test
	void aModelIsTheSameOnceSentAndReceived() throws IOException {
		Model model = read("a.glb", glb("")).with(new Model.Fit(1.5f, 0.1f, -0.4f, 0.2f, 45, -10, 180));
		Model received = Model.read(model.write());
		assertEquals(model.fit(), received.fit());
		assertArrayEquals(model.corners(), received.corners(), 0.01f);
		assertArrayEquals(model.picture(), received.picture());
		assertArrayEquals(model.write(), received.write());
	}

	@Test
	void whatIsReceivedCannotDoHarm() throws IOException {
		byte[] good = read("a.glb", glb("")).with(new Model.Fit(900, Float.NaN, -50, 0, 0, 0, 0)).write();
		assertEquals(new Model.Fit(2.5f, 0, -1.5f, 0, 0, 0, 0), Model.read(good).fit());
		for (int length = 0; length < good.length - 60; length += 7) {
			byte[] cut = Arrays.copyOf(good, length);
			assertThrows(IOException.class, () -> Model.read(cut));
		}
		byte[] many = good.clone();
		many[32] = 0x7F;
		assertThrows(IOException.class, () -> Model.read(many));
		// A picture said to be huge.
		byte[] wide = good.clone();
		wide[36 + 3 * 13 + 16] = 0x40;
		assertThrows(IOException.class, () -> Model.read(wide));
		assertThrows(IOException.class, () -> Model.read(new byte[Model.BIGGEST_FILE + 1]));
	}

	@Test
	void theReasonIsSaid() throws IOException {
		assertEquals("compressed", assertThrows(ModelReader.Unusable.class, () -> read("a.glb", glb("\"extensionsRequired\":[\"KHR_draco_mesh_compression\"],"))).getMessage());
		assertEquals("kind", assertThrows(ModelReader.Unusable.class, () -> read("a.stl", new byte[4])).getMessage());
		assertEquals("empty", assertThrows(ModelReader.Unusable.class, () -> read("a.obj", new byte[0])).getMessage());
		assertEquals("unreadable", assertThrows(ModelReader.Unusable.class, () -> read("a.glb", new byte[30])).getMessage());
		byte[] cut = Arrays.copyOf(glb(""), 700);
		assertEquals("unreadable", assertThrows(ModelReader.Unusable.class, () -> read("a.glb", cut)).getMessage());
	}

	@Test
	void theCardHasItsPicture() throws IOException {
		BufferedImage art = ImageIO.read(new ByteArrayInputStream(ModelArt.draw(read("a.glb", glb("")), 64)));
		assertEquals(64, art.getWidth());
		int filled = 0;
		for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (art.getRGB(x, y) >>> 24 > 0) filled++;
		assertTrue(filled > 200, filled + " points");
	}
}
