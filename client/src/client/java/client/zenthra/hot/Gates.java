package client.zenthra.hot;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/**
 * A mod is loaded once and for all, but what it adds to the game can be told to do nothing. Each piece of code that a mod of this list
 * put in the game (see GateExtension), each event it listens to and each thing it draws over the game asks here first.
 */
public final class Gates {
	/** Only those tried in both states, in a game that runs: see ModsPageTest. */
	private static final List<String> MODS = List.of("appleskin", "zoomify", "entityculling");

	/** Read from every thread, by code of the game itself: a plain array costs nothing. */
	public static final boolean[] OFF = new boolean[MODS.size()];
	/** Pieces of code with a gate. */
	private static final int[] GATED = new int[MODS.size()];
	/** A piece of code that cannot be told to do nothing: the mod waits for the next start. */
	private static final boolean[] STUCK = new boolean[MODS.size()];

	private static final ClassValue<Integer> OWNERS = new ClassValue<>() {
		@Override
		protected Integer computeValue(Class<?> type) {
			// The class around a lambda
			String file = type.getNestHost().getName().replace('.', '/') + ".class";
			for (int at = 0; at < MODS.size(); at++) {
				ModContainer mod = FabricLoader.getInstance().getModContainer(MODS.get(at)).orElse(null);
				if (mod != null && mod.findPath(file).isPresent()) return at;
			}
			return -1;
		}
	};

	private Gates() {}

	/** -1 when it is not in the list. */
	static int index(String mod) {
		return MODS.indexOf(mod);
	}

	static void gated(int at) {
		GATED[at]++;
	}

	static void stuck(int at) {
		STUCK[at] = true;
	}

	public static boolean has(String mod) {
		return MODS.contains(mod) && !STUCK[index(mod)] && GATED[index(mod)] > 0;
	}

	public static int count(String mod) {
		return GATED[index(mod)];
	}

	public static void set(String mod, boolean off) {
		OFF[index(mod)] = off;
	}

	/** The same array when nobody is told to be silent. */
	public static Object[] listening(Object[] listeners) {
		for (Object listener : listeners) if (silent(listener)) return Arrays.stream(listeners).filter(it -> !silent(it)).toArray(size -> (Object[]) java.lang.reflect.Array.newInstance(listeners.getClass().getComponentType(), size));
		return listeners;
	}

	private static boolean silent(Object listener) {
		int at = anyOff() ? owner(listener) : -1;
		return at >= 0 && OFF[at];
	}

	private static boolean anyOff() {
		for (boolean off : OFF) if (off) return true;
		return false;
	}

	/** Which mod of the list this object comes from, or -1. */
	public static int owner(Object object) {
		return OWNERS.get(object.getClass());
	}
}
