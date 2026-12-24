package client.zenthra.core;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** The small picture of a model for its card, drawn once without the game: seen from its front, a little from the side and from above. */
public final class ModelArt {
	private static final double TURN = Math.toRadians(-28), TILT = Math.toRadians(16);

	private ModelArt() {}

	public static byte[] draw(Model model, int side) throws IOException {
		BufferedImage picture = ImageIO.read(new ByteArrayInputStream(model.picture()));
		// Twice as big, then halved: smooth edges.
		int big = side * 2;
		int[] colours = new int[big * big];
		float[] depths = new float[big * big];
		Arrays.fill(depths, -Float.MAX_VALUE);
		float[] all = model.corners();
		float[][] at = new float[3][];
		for (int i = 0; i < all.length; i += 3 * Model.CORNER) {
			for (int corner = 0; corner < 3; corner++) at[corner] = turned(all, i + corner * Model.CORNER, big);
			float[] a = at[0], b = at[1], c = at[2];
			float whole = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
			if (whole == 0) continue;
			int left = (int) Math.max(0, Math.min(a[0], Math.min(b[0], c[0]))), right = (int) Math.min(big - 1, Math.max(a[0], Math.max(b[0], c[0])) + 1);
			int top = (int) Math.max(0, Math.min(a[1], Math.min(b[1], c[1]))), bottom = (int) Math.min(big - 1, Math.max(a[1], Math.max(b[1], c[1])) + 1);
			for (int y = top; y <= bottom; y++) for (int x = left; x <= right; x++) {
				float px = x + 0.5f, py = y + 0.5f;
				float forB = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / whole, forC = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / whole, forA = 1 - forB - forC;
				if (forA < -1e-4f || forB < -1e-4f || forC < -1e-4f) continue;
				float depth = a[2] * forA + b[2] * forB + c[2] * forC;
				if (depth <= depths[y * big + x]) continue;
				int u = Math.clamp((int) ((a[3] * forA + b[3] * forB + c[3] * forC) * picture.getWidth()), 0, picture.getWidth() - 1), v = Math.clamp((int) ((a[4] * forA + b[4] * forB + c[4] * forC) * picture.getHeight()), 0, picture.getHeight() - 1);
				int colour = picture.getRGB(u, v);
				if (colour >>> 24 < 26) continue;
				float light = Math.min(1, 0.55f + 0.45f * Math.abs(a[5] * forA + b[5] * forB + c[5] * forC));
				depths[y * big + x] = depth;
				colours[y * big + x] = 0xFF000000 | (int) ((colour >> 16 & 255) * light) << 16 | (int) ((colour >> 8 & 255) * light) << 8 | (int) ((colour & 255) * light);
			}
		}
		var art = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
			int red = 0, green = 0, blue = 0, filled = 0;
			for (int i = 0; i < 4; i++) {
				int colour = colours[(y * 2 + i / 2) * big + x * 2 + i % 2];
				if (colour == 0) continue;
				red += colour >> 16 & 255;
				green += colour >> 8 & 255;
				blue += colour & 255;
				filled++;
			}
			if (filled > 0) art.setRGB(x, y, filled * 255 / 4 << 24 | red / filled << 16 | green / filled << 8 | blue / filled);
		}
		var bytes = new ByteArrayOutputStream();
		ImageIO.write(art, "png", bytes);
		return bytes.toByteArray();
	}

	/** Where a corner is on the picture and how near, where its colour is, and how much light it gets. */
	private static float[] turned(float[] all, int from, int side) {
		float[] place = turned(all[from], all[from + 1], all[from + 2]), direction = turned(all[from + 5], all[from + 6], all[from + 7]);
		float scale = side * 0.72f;
		return new float[] {side / 2f + place[0] * scale, side / 2f - place[1] * scale, place[2], all[from + 3], all[from + 4], direction[0] * 0.3f + direction[1] * 0.45f + direction[2] * 0.84f};
	}

	private static float[] turned(float x, float y, float z) {
		double across = x * Math.cos(TURN) + z * Math.sin(TURN), near = z * Math.cos(TURN) - x * Math.sin(TURN);
		return new float[] {(float) across, (float) (y * Math.cos(TILT) - near * Math.sin(TILT)), (float) (near * Math.cos(TILT) + y * Math.sin(TILT))};
	}
}
