package io.github.thecrayonlord.eldritchhorror.core;

import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** What each setting is called in the settings file, which is flat: it has no groups. */
public final class SettingsFile {
	private static final RecordComponent[] GROUPS = HorrorConfig.class.getRecordComponents();
	/** Each setting under its key, in the order of the file. */
	private static final Map<String, RecordComponent> SETTINGS = settings();

	private SettingsFile() {
	}

	/** Every key of the file with the type of its setting, in the order of the file. */
	public static Map<String, Class<?>> keys() {
		Map<String, Class<?>> keys = new LinkedHashMap<>();
		SETTINGS.forEach((key, setting) -> keys.put(key, setting.getType()));
		return Collections.unmodifiableMap(keys);
	}

	private static Map<String, RecordComponent> settings() {
		Map<String, RecordComponent> settings = new LinkedHashMap<>();
		for (RecordComponent group : GROUPS) {
			for (RecordComponent setting : group.getType().getRecordComponents()) {
				String key = key(group, setting);
				if (settings.put(key, setting) != null) {
					throw new IllegalStateException("Two settings are called " + key);
				}
			}
		}
		return settings;
	}

	private static String key(RecordComponent group, RecordComponent setting) {
		String name = setting.getName();
		String prefix = prefix(group.getName());
		return prefix.isEmpty() ? name : prefix + Character.toUpperCase(name.charAt(0)) + name.substring(1);
	}

	/** What the keys of a group begin with: its name, but for those whose keys are older than the groups. */
	private static String prefix(String group) {
		return switch (group) {
			case "nights", "sanity", "falseSenses" -> "";
			case "krakenFight" -> "kraken";
			default -> group;
		};
	}

	/** Reads and writes the groups as one flat object. A number that is missing or null is read as zero. */
	static final class Adapter implements TypeAdapterFactory {
		@Override
		@SuppressWarnings("unchecked")
		public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
			if (type.getRawType() != HorrorConfig.class) {
				return null;
			}
			Map<String, TypeAdapter<Object>> adapters = new HashMap<>();
			SETTINGS.forEach((key, setting) -> adapters.put(key,
					(TypeAdapter<Object>) gson.getAdapter(TypeToken.get(setting.getGenericType()))));
			return (TypeAdapter<T>) new Flat(adapters);
		}
	}

	private static final class Flat extends TypeAdapter<HorrorConfig> {
		private final Map<String, TypeAdapter<Object>> adapters;

		private Flat(Map<String, TypeAdapter<Object>> adapters) {
			this.adapters = adapters;
		}

		@Override
		public void write(JsonWriter out, HorrorConfig config) throws IOException {
			out.beginObject();
			for (RecordComponent group : GROUPS) {
				Object settings = get(group, config);
				for (RecordComponent setting : group.getType().getRecordComponents()) {
					String key = key(group, setting);
					out.name(key);
					adapters.get(key).write(out, get(setting, settings));
				}
			}
			out.endObject();
		}

		@Override
		public HorrorConfig read(JsonReader in) throws IOException {
			Map<String, Object> values = new HashMap<>();
			in.beginObject();
			while (in.hasNext()) {
				String key = in.nextName();
				TypeAdapter<Object> adapter = adapters.get(key);
				if (adapter == null) {
					in.skipValue();
				} else {
					values.put(key, adapter.read(in));
				}
			}
			in.endObject();
			return create(HorrorConfig.class, Arrays.stream(GROUPS).map(group -> group(group, values)).toArray());
		}

		private static Object group(RecordComponent group, Map<String, Object> values) {
			return create(group.getType(), Arrays.stream(group.getType().getRecordComponents()).map(setting -> {
				Object value = values.get(key(group, setting));
				return value != null ? value : zero(setting.getType());
			}).toArray());
		}

		/** What a field of the type holds if nothing is put in it. */
		private static Object zero(Class<?> type) {
			return Array.get(Array.newInstance(type, 1), 0);
		}

		private static Object get(RecordComponent component, Object of) {
			try {
				return component.getAccessor().invoke(of);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Cannot read the setting " + component.getName(), e);
			}
		}

		private static <R> R create(Class<R> type, Object[] values) {
			Class<?>[] types = Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType)
					.toArray(Class<?>[]::new);
			try {
				return type.getDeclaredConstructor(types).newInstance(values);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Cannot make " + type.getSimpleName(), e);
			}
		}
	}
}
