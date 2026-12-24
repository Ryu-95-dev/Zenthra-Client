package client.zenthra.core;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Turns a picture of the player into a cape: one made for Minecraft is kept as it is, any other one is laid on the cape and on the elytra.
 * The cape is a flat {@link Model}, so it is kept and sent as one: its square picture has the cape's texture, twice as wide as high, in its upper half.
 */
public final class CapeReader {
	/** Behind what is see-through: a cape is not. */
	private static final int CLOTH = 0xFF1B1A22;
	private static final long BIGGEST = 32L * 1024 * 1024;

	private CapeReader() {}

	public static Model read(Path file) throws IOException {
		if (Files.size(file) > BIGGEST) throw new ModelReader.Unusable("cape_large");
		BufferedImage image;
		try {
			image = ModelReader.image(Files.readAllBytes(file));
		} catch (ModelReader.Unusable e) {
			throw new ModelReader.Unusable(e.getMessage().equals("too_large") ? "cape_large" : "cape_picture");
		} catch (IOException | RuntimeException e) {
			throw new ModelReader.Unusable("cape_picture");
		}
		// A photograph full of details would be too heavy to be sent: less fine, then.
		for (int side = 1024; side >= 256; side /= 2) {
			var bytes = new ByteArrayOutputStream();
			ImageIO.write(texture(image, side), "png", bytes);
			Model cape = new Model(new Model.Fit(1, 0, 0, 0, 0, 0, 0), flat(), bytes.toByteArray());
			if (cape.write().length <= Model.BIGGEST_FILE) return cape;
		}
		throw new ModelReader.Unusable("cape_large");
	}

	/** Its outside, as it is seen on a card. */
	public static byte[] art(Model cape) throws IOException {
		BufferedImage all = ModelReader.image(cape.picture());
		int unit = all.getWidth() / 64;
		var art = new BufferedImage(80, 128, BufferedImage.TYPE_INT_ARGB);
		lay(all, new double[] {unit, unit, 10 * unit, 16 * unit}, art, 0, 0, 80, 128, false);
		var bytes = new ByteArrayOutputStream();
		ImageIO.write(art, "png", bytes);
		return bytes.toByteArray();
	}

	private static BufferedImage texture(BufferedImage image, int side) {
		var all = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		int unit = side / 64, width = image.getWidth(), height = image.getHeight();
		if (made(image)) {
			// 46 by 22 is the older size, without the empty border.
			boolean old = width * 22 == height * 46;
			int wide = old ? 46 : 64, high = old ? 22 : 32;
			lay(image, new double[] {0, 0, width, height}, all, 0, 0, wide * unit, high * unit, false);
			if (!empty(all, 22 * unit, 0, 24 * unit, 22 * unit)) return all;
			elytra(all, all, new double[] {unit, unit, 10 * unit, 16 * unit}, unit);
			return all;
		}
		double[] cape = middle(width, height, 10 / 16.0);
		lay(image, cape, all, unit, unit, 10 * unit, 16 * unit, false);
		lay(image, cape, all, 12 * unit, unit, 10 * unit, 16 * unit, true);
		// The thin sides go on with the colours of the edges.
		lay(image, new double[] {cape[0], cape[1], cape[2] / 10, cape[3]}, all, 0, unit, unit, 16 * unit, true);
		lay(image, new double[] {cape[0] + cape[2] * 0.9, cape[1], cape[2] / 10, cape[3]}, all, 11 * unit, unit, unit, 16 * unit, true);
		lay(image, new double[] {cape[0], cape[1], cape[2], cape[3] / 16}, all, unit, 0, 10 * unit, unit, false);
		lay(image, new double[] {cape[0], cape[1] + cape[3] * 15 / 16, cape[2], cape[3] / 16}, all, 11 * unit, 0, 10 * unit, unit, false);
		elytra(image, all, middle(width, height, 10 / 20.0), unit);
		return all;
	}

	private static void elytra(BufferedImage image, BufferedImage all, double[] part, int unit) {
		lay(image, part, all, 24 * unit, 2 * unit, 10 * unit, 20 * unit, false);
		lay(image, part, all, 36 * unit, 2 * unit, 10 * unit, 20 * unit, true);
		for (int x : new int[] {22, 34}) lay(image, new double[] {part[0], part[1], part[2] / 5, part[3]}, all, x * unit, 2 * unit, 2 * unit, 20 * unit, true);
		for (int x : new int[] {24, 34}) lay(image, new double[] {part[0], part[1], part[2], part[3] / 10}, all, x * unit, 0, 10 * unit, 2 * unit, false);
	}

	/** Whether it is a cape already: its size, and nothing where the game never looks. */
	private static boolean made(BufferedImage image) {
		int width = image.getWidth(), height = image.getHeight();
		if (width == 64 && height == 32 || width == 46 && height == 22) return true;
		if (width * 22 == height * 46 && width % 46 == 0) return empty(image, 0, 0, width / 46, height / 22);
		int unit = width / 64;
		return width == height * 2 && width % 64 == 0 && empty(image, 48 * unit, 0, 16 * unit, height) && empty(image, 0, 24 * unit, width, 8 * unit);
	}

	private static boolean empty(BufferedImage image, int left, int top, int width, int height) {
		for (int y = top; y < top + height; y++) for (int x = left; x < left + width; x++) if (image.getRGB(x, y) >>> 24 != 0) return false;
		return true;
	}

	/** The largest part in the middle that has these proportions: left, top, width, height. */
	private static double[] middle(int width, int height, double proportions) {
		double wide = Math.min(width, height * proportions), high = Math.min(height, width / proportions);
		return new double[] {(width - wide) / 2, (height - high) / 2, wide, high};
	}

	/** Each point gets the mean of those it covers, or the nearest one when the picture is smaller: pixels stay sharp. */
	private static void lay(BufferedImage from, double[] part, BufferedImage to, int left, int top, int width, int height, boolean mirrored) {
		double across = part[2] / width, down = part[3] / height;
		for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
			int column = mirrored ? width - 1 - x : x;
			int x1 = (int) (part[0] + column * across), y1 = (int) (part[1] + y * down);
			int x2 = Math.max(x1 + 1, (int) (part[0] + (column + 1) * across)), y2 = Math.max(y1 + 1, (int) (part[1] + (y + 1) * down));
			long red = 0, green = 0, blue = 0, seen = 0, all = 0;
			for (int v = Math.min(y1, from.getHeight() - 1); v < Math.min(y2, from.getHeight()); v++) for (int u = Math.min(x1, from.getWidth() - 1); u < Math.min(x2, from.getWidth()); u++) {
				int colour = from.getRGB(u, v), alpha = colour >>> 24;
				red += (long) (colour >> 16 & 255) * alpha;
				green += (long) (colour >> 8 & 255) * alpha;
				blue += (long) (colour & 255) * alpha;
				seen += alpha;
				all += 255;
			}
			if (all == 0) continue;
			long rest = all - seen;
			int painted = 0xFF000000 | (int) ((red + (CLOTH >> 16 & 255) * rest) / all) << 16 | (int) ((green + (CLOTH >> 8 & 255) * rest) / all) << 8 | (int) ((blue + (CLOTH & 255) * rest) / all);
			// What a real cape leaves empty stays so.
			to.setRGB(left + x, top + y, seen == 0 ? 0 : painted);
		}
	}

	private static float[] flat() {
		float[][] at = {{-0.3125f, 0.5f, 1, 1}, {-0.3125f, -0.5f, 1, 17}, {0.3125f, -0.5f, 11, 17}, {0.3125f, 0.5f, 11, 1}};
		float[] corners = new float[6 * Model.CORNER];
		int i = 0;
		for (int corner : new int[] {0, 1, 2, 0, 2, 3}) {
			float[] it = at[corner];
			for (float value : new float[] {it[0], it[1], 0, it[2] / 64, it[3] / 64, 0, 0, 1}) corners[i++] = value;
		}
		return corners;
	}
}
