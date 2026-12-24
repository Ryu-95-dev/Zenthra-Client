package client.zenthra.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Objects;

/** One value the player can change. A value read from a file is checked before being used. */
public abstract sealed class Setting<T> {
	private final String id;
	private final T initial;
	private T value;
	Runnable onChange = () -> {};

	private Setting(String id, T initial) {
		this.id = id;
		this.initial = initial;
		this.value = initial;
	}

	public final String id() {
		return id;
	}

	public final T get() {
		return value;
	}

	public final void set(T wanted) {
		T checked = check(wanted);
		if (Objects.equals(checked, value)) return;
		value = checked;
		onChange.run();
	}

	public final void reset() {
		set(initial);
	}

	public final boolean isInitial() {
		return Objects.equals(value, initial);
	}

	/** The closest accepted value. */
	protected abstract T check(T wanted);

	/** Throws when the element has another type. */
	protected abstract T parse(JsonElement json);

	protected JsonElement write() {
		return switch (value) {
			case Boolean b -> new JsonPrimitive(b);
			case Number n -> new JsonPrimitive(n);
			default -> new JsonPrimitive(value.toString());
		};
	}

	final void read(JsonElement json) {
		try {
			if (json != null) set(parse(json));
		} catch (RuntimeException wrongType) {
			reset();
		}
	}

	public static final class Toggle extends Setting<Boolean> {
		public Toggle(String id, boolean initial) {
			super(id, initial);
		}

		@Override
		protected Boolean check(Boolean wanted) {
			return wanted;
		}

		@Override
		protected Boolean parse(JsonElement json) {
			if (!json.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException(id());
			return json.getAsBoolean();
		}
	}

	public static final class Slider extends Setting<Double> {
		public final double min;
		public final double max;
		public final double step;

		public Slider(String id, double initial, double min, double max, double step) {
			super(id, initial);
			this.min = min;
			this.max = max;
			this.step = step;
		}

		@Override
		protected Double check(Double wanted) {
			if (!Double.isFinite(wanted)) return get();
			double stepped = min + Math.round((wanted - min) / step) * step;
			// Hides binary leftovers such as 0.30000000000000004.
			return Math.round(Math.clamp(stepped, min, max) * 1e6) / 1e6;
		}

		@Override
		protected Double parse(JsonElement json) {
			return json.getAsDouble();
		}
	}

	public static final class Choice extends Setting<String> {
		public final List<String> options;
		private final java.util.function.Predicate<String> others;

		/** The first option is the initial one. */
		public Choice(String id, String... options) {
			this(id, other -> false, options);
		}

		/** {@code others}: what else may be chosen, which is not known in advance. */
		public Choice(String id, java.util.function.Predicate<String> others, String... options) {
			super(id, options[0]);
			this.options = List.of(options);
			this.others = others;
		}

		@Override
		protected String check(String wanted) {
			return options.contains(wanted) || others.test(wanted) ? wanted : get();
		}

		@Override
		protected String parse(JsonElement json) {
			return json.getAsString();
		}
	}

	/** Moved with the mouse, not from a list of settings. */
	public static final class Spot extends Setting<Place> {
		public Spot(String id, Place initial) {
			super(id, initial);
		}

		@Override
		protected Place check(Place wanted) {
			return wanted;
		}

		@Override
		protected Place parse(JsonElement json) {
			return Place.parse(json.getAsString());
		}
	}

	/** A square of small dots, row after row: # is filled, . is empty. */
	public static final class Drawing extends Setting<String> {
		public final int side;

		public Drawing(String id, int side, String initial) {
			super(id, initial);
			this.side = side;
		}

		public boolean filled(int column, int row) {
			return get().charAt(row * side + column) == '#';
		}

		public void fill(int column, int row, boolean filled) {
			if (column < 0 || row < 0 || column >= side || row >= side) return;
			StringBuilder drawing = new StringBuilder(get());
			drawing.setCharAt(row * side + column, filled ? '#' : '.');
			set(drawing.toString());
		}

		@Override
		protected String check(String wanted) {
			return wanted.length() == side * side && wanted.matches("[#.]*") ? wanted : get();
		}

		@Override
		protected String parse(JsonElement json) {
			return json.getAsString();
		}
	}

	/** ARGB, written as #AARRGGBB. */
	public static final class Color extends Setting<Integer> {
		public Color(String id, int argb) {
			super(id, argb);
		}

		@Override
		protected Integer check(Integer wanted) {
			return wanted;
		}

		@Override
		protected Integer parse(JsonElement json) {
			String text = json.getAsString();
			if (!text.matches("#[0-9a-fA-F]{8}")) throw new IllegalArgumentException(text);
			return Integer.parseUnsignedInt(text.substring(1), 16);
		}

		@Override
		protected JsonElement write() {
			return new JsonPrimitive("#%08X".formatted(get()));
		}
	}
}
