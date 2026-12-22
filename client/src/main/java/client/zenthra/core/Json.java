package client.zenthra.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** Reads values from files that may have been edited by hand. */
final class Json {
	static boolean bool(JsonObject json, String key, boolean otherwise) {
		return json.get(key) instanceof JsonPrimitive p && p.isBoolean() ? p.getAsBoolean() : otherwise;
	}

	static String text(JsonObject json, String key, String otherwise) {
		return json.get(key) instanceof JsonPrimitive p && p.isString() ? p.getAsString() : otherwise;
	}

	private Json() {}
}
