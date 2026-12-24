package client.zenthra.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

/**
 * A 3D model worn as a cosmetic: triangles and one square picture. Centred on zero, its longest side being 1 long.
 * {@code corners}: three per triangle, each as x y z, u v, and the direction it faces.
 * What comes from other players is read here too: everything is checked, and nothing is trusted.
 */
public record Model(Fit fit, float[] corners, byte[] picture) {
	public static final int CORNER = 8;
	public static final int MOST_TRIANGLES = 4000;
	/** The side of the picture, at most. */
	public static final int BIGGEST_PICTURE = 1024;
	public static final int BIGGEST_FILE = 512 * 1024;
	private static final int MAGIC = 0x5A4D310A;
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

	/** How it is worn: how long it is in blocks, where its middle is, and how it is turned, in degrees. */
	public record Fit(float size, float x, float y, float z, float yaw, float pitch, float roll) {
		public static final float SMALLEST = 0.1f, BIGGEST = 2.5f, FAR = 1.5f;

		public Fit {
			size = within(size, SMALLEST, BIGGEST, 1);
			x = within(x, -FAR, FAR, 0);
			y = within(y, -FAR, FAR, 0);
			z = within(z, -FAR, FAR, 0);
			yaw = within(yaw, -180, 180, 0);
			pitch = within(pitch, -180, 180, 0);
			roll = within(roll, -180, 180, 0);
		}

		private static float within(float value, float least, float most, float otherwise) {
			return Float.isFinite(value) ? Math.clamp(value, least, most) : otherwise;
		}
	}

	public Model with(Fit other) {
		return new Model(other, corners, picture);
	}

	public int triangles() {
		return corners.length / CORNER / 3;
	}

	/** How wide, high and deep it is before being turned. */
	public float[] sides() {
		float[] least = {1, 1, 1}, most = {-1, -1, -1};
		for (int i = 0; i < corners.length; i += CORNER) for (int axis = 0; axis < 3; axis++) {
			least[axis] = Math.min(least[axis], corners[i + axis]);
			most[axis] = Math.max(most[axis], corners[i + axis]);
		}
		return new float[] {most[0] - least[0], most[1] - least[1], most[2] - least[2]};
	}

	public byte[] write() {
		var bytes = new ByteArrayOutputStream();
		try (var out = new DataOutputStream(bytes)) {
			out.writeInt(MAGIC);
			for (float it : new float[] {fit.size, fit.x, fit.y, fit.z, fit.yaw, fit.pitch, fit.roll}) out.writeFloat(it);
			out.writeInt(triangles());
			for (int i = 0; i < corners.length; i += CORNER) {
				for (int j = 0; j < 3; j++) out.writeShort(Math.round(Math.clamp(corners[i + j], -0.5f, 0.5f) * 65534));
				for (int j = 3; j < 5; j++) out.writeShort(Math.round(Math.clamp(corners[i + j], 0f, 1f) * 65535));
				for (int j = 5; j < 8; j++) out.writeByte(Math.round(Math.clamp(corners[i + j], -1f, 1f) * 127));
			}
			out.write(picture);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return bytes.toByteArray();
	}

	public static Model read(byte[] file) throws IOException {
		if (file.length > BIGGEST_FILE) throw new IOException("Modèle trop gros");
		try (var in = new DataInputStream(new ByteArrayInputStream(file))) {
			if (in.readInt() != MAGIC) throw new IOException("Pas un modèle");
			Fit fit = new Fit(in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
			int triangles = in.readInt();
			if (triangles < 1 || triangles > MOST_TRIANGLES) throw new IOException("Modèle trop détaillé");
			float[] corners = new float[triangles * 3 * CORNER];
			for (int i = 0; i < corners.length; i += CORNER) {
				for (int j = 0; j < 3; j++) corners[i + j] = Math.clamp(in.readShort() / 65534f, -0.5f, 0.5f);
				for (int j = 3; j < 5; j++) corners[i + j] = in.readUnsignedShort() / 65535f;
				for (int j = 5; j < 8; j++) corners[i + j] = Math.clamp(in.readByte() / 127f, -1f, 1f);
			}
			byte[] picture = in.readAllBytes();
			side(picture);
			return new Model(fit, corners, picture);
		}
	}

	/** The side of a square PNG picture, read before anything is unpacked. */
	public static int side(byte[] png) throws IOException {
		if (png.length < 24 || !Arrays.equals(png, 0, PNG.length, PNG, 0, PNG.length)) throw new IOException("Image illisible");
		var in = new DataInputStream(new ByteArrayInputStream(png, 16, 8));
		int width = in.readInt(), height = in.readInt();
		if (width != height || width < 1 || width > BIGGEST_PICTURE) throw new IOException("Image refusée");
		return width;
	}
}
