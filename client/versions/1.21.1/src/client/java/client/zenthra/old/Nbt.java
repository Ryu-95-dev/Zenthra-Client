package client.zenthra.old;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Reads saved data with a value for what is missing, as the newer versions of the game do. */
public final class Nbt {
	private Nbt() {}

	public static ListTag getListOrEmpty(CompoundTag tag, String name) {
		return tag.get(name) instanceof ListTag list ? list : new ListTag();
	}

	public static double getDoubleOr(CompoundTag tag, String name, double other) {
		return number(tag, name) ? tag.getDouble(name) : other;
	}

	public static float getFloatOr(CompoundTag tag, String name, float other) {
		return number(tag, name) ? tag.getFloat(name) : other;
	}

	public static long getLongOr(CompoundTag tag, String name, long other) {
		return number(tag, name) ? tag.getLong(name) : other;
	}

	public static int getIntOr(CompoundTag tag, String name, int other) {
		return number(tag, name) ? tag.getInt(name) : other;
	}

	public static String getStringOr(CompoundTag tag, String name, String other) {
		return tag.contains(name, Tag.TAG_STRING) ? tag.getString(name) : other;
	}

	public static long[] longs(CompoundTag tag, String name) {
		return tag.contains(name, Tag.TAG_LONG_ARRAY) ? tag.getLongArray(name) : null;
	}

	private static boolean number(CompoundTag tag, String name) {
		return tag.contains(name, Tag.TAG_ANY_NUMERIC);
	}
}
