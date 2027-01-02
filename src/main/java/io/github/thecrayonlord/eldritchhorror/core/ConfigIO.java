package io.github.thecrayonlord.eldritchhorror.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Reads the settings file. A bad file never stops the game, and is never overwritten. */
public final class ConfigIO {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private ConfigIO() {
	}

	/** Never throws. Writes the defaults if there is no file. Logs at most one warning. */
	public static HorrorConfig load(Path file) {
		return load(file, LoggerFactory.getLogger(ConfigIO.class)::warn);
	}

	static HorrorConfig load(Path file, Consumer<String> warn) {
		HorrorConfig defaults = HorrorConfig.defaults();
		try {
			if (Files.notExists(file)) {
				write(file, defaults);
				return defaults;
			}
			JsonElement parsed = JsonParser.parseString(Files.readString(file));
			if (!parsed.isJsonObject()) {
				warn.accept(file + " does not hold a settings object; using the defaults");
				return defaults;
			}
			return read(file, parsed.getAsJsonObject(), warn);
		} catch (IOException | RuntimeException e) {
			// RuntimeException covers bad JSON, and is the last resort against anything unforeseen.
			warn.accept("Could not use " + file + "; using the defaults (" + e + ")");
			return defaults;
		}
	}

	private static void write(Path file, HorrorConfig config) throws IOException {
		Path parent = file.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		Files.writeString(file, GSON.toJson(config));
	}

	/** Takes each field of the file over the defaults, if it is usable. Unknown keys are ignored. */
	private static HorrorConfig read(Path file, JsonObject json, Consumer<String> warn) {
		JsonObject merged = GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		Set<String> bad = new LinkedHashSet<>();
		for (Map.Entry<String, Class<?>> key : SettingsFile.keys().entrySet()) {
			String name = key.getKey();
			JsonElement value = json.get(name);
			if (value == null) {
				continue;
			}
			if (hasType(value, key.getValue())) {
				merged.add(name, value);
			} else {
				bad.add(name);
			}
		}

		HorrorConfig given = GSON.fromJson(merged, HorrorConfig.class);
		HorrorConfig usable = given.sanitized();
		JsonObject before = GSON.toJsonTree(given).getAsJsonObject();
		JsonObject after = GSON.toJsonTree(usable).getAsJsonObject();
		for (String name : after.keySet()) {
			if (!after.get(name).equals(before.get(name))) {
				bad.add(name);
			}
		}

		if (!bad.isEmpty()) {
			warn.accept("Bad values in " + file + " for " + String.join(", ", bad) + "; using their defaults");
		}
		return usable;
	}

	/** Whether the value can be read as the type without being silently altered. */
	private static boolean hasType(JsonElement value, Class<?> type) {
		if (type == int.class) {
			return isWholeNumber(value);
		}
		if (type == double.class) {
			// 1e999 reads as infinity, which Gson cannot write back out.
			return isNumber(value) && Double.isFinite(value.getAsDouble());
		}
		if (type == boolean.class) {
			return value instanceof JsonPrimitive primitive && primitive.isBoolean();
		}
		// The only other type is the list of stage thresholds.
		return value.isJsonArray() && value.getAsJsonArray().asList().stream().allMatch(ConfigIO::isWholeNumber);
	}

	private static boolean isNumber(JsonElement value) {
		return value instanceof JsonPrimitive primitive && primitive.isNumber();
	}

	private static boolean isWholeNumber(JsonElement value) {
		if (!isNumber(value)) {
			return false;
		}
		try {
			value.getAsBigDecimal().intValueExact();
			return true;
		} catch (ArithmeticException | NumberFormatException e) {
			return false;
		}
	}
}
