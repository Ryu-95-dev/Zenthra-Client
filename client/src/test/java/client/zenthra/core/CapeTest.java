package client.zenthra.core;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.function.IntBinaryOperator;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CapeTest {
	@TempDir
	Path folder;

	private Path file(int width, int height, String kind, IntBinaryOperator colour) throws IOException {
		var image = new BufferedImage(width, height, kind.equals("jpg") ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) image.setRGB(x, y, colour.applyAsInt(x, y));
		Path file = folder.resolve("cape." + kind);
		ImageIO.write(image, kind, file.toFile());
		return file;
	}

	private static BufferedImage picture(Model cape) throws IOException {
		// As the others receive it.
		return ImageIO.read(new ByteArrayInputStream(Model.read(cape.write()).picture()));
	}

	@Test
	void anyPictureIsLaidOnTheCapeAndTheElytra() throws IOException {
		// Red on the left, blue on the right.
		Model cape = CapeReader.read(file(900, 700, "png", (x, y) -> x < 450 ? 0xFFFF0000 : 0xFF0000FF));
		BufferedImage all = picture(cape);
		int unit = all.getWidth() / 64;
		assertEquals(0xFFFF0000, all.getRGB(2 * unit, 8 * unit));
		assertEquals(0xFF0000FF, all.getRGB(10 * unit, 8 * unit));
		// The inside is seen from the other side.
		assertEquals(0xFF0000FF, all.getRGB(13 * unit, 8 * unit));
		assertEquals(0xFFFF0000, all.getRGB(25 * unit, 12 * unit));
		assertEquals(0, all.getRGB(60 * unit, 8 * unit));
		assertEquals(0, all.getRGB(5 * unit, 40 * unit));
		assertEquals(80, ImageIO.read(new ByteArrayInputStream(CapeReader.art(cape))).getWidth());
	}

	@Test
	void aRealCapeIsKeptAsItIs() throws IOException {
		for (int unit : new int[] {1, 2, 8}) {
			BufferedImage all = picture(CapeReader.read(file(64 * unit, 32 * unit, "png", (x, y) -> x / unit < 22 && y / unit < 17 ? 0xFF000000 | x / unit << 16 | y / unit : 0)));
			int big = all.getWidth() / 64;
			assertEquals(0xFF050009, all.getRGB(5 * big, 9 * big), "" + unit);
			assertEquals(0xFF150010, all.getRGB(21 * big, 16 * big));
			// Without an elytra of its own, it gets the cape's.
			assertNotEquals(0, all.getRGB(28 * big, 10 * big));
		}
		BufferedImage old = picture(CapeReader.read(file(46, 22, "png", (x, y) -> 0xFF000000 | x << 16 | y)));
		int big = old.getWidth() / 64;
		assertEquals(0xFF1E000A, old.getRGB(30 * big, 10 * big));
	}

	@Test
	void aWidePictureIsNotTakenForACape() throws IOException {
		BufferedImage all = picture(CapeReader.read(file(1024, 512, "jpg", (x, y) -> 0x20A040)));
		assertNotEquals(0, all.getRGB(all.getWidth() * 30 / 64, all.getWidth() * 10 / 64));
		assertEquals(0, all.getRGB(all.getWidth() * 60 / 64, 5));
	}

	@Test
	void evenTheHeaviestPictureCanBeSent() throws IOException {
		var random = new Random(1);
		assertTrue(CapeReader.read(file(2000, 3000, "png", (x, y) -> 0xFF000000 | random.nextInt())).write().length <= Model.BIGGEST_FILE);
	}

	@Test
	void whatIsNotAPictureSaysSo() throws IOException {
		Path file = Files.writeString(folder.resolve("cape.png"), "not a picture");
		assertEquals("cape_picture", assertThrows(ModelReader.Unusable.class, () -> CapeReader.read(file)).getMessage());
		assertEquals("cape_large", assertThrows(ModelReader.Unusable.class, () -> CapeReader.read(file(9000, 2, "png", (x, y) -> -1))).getMessage());
	}
}
