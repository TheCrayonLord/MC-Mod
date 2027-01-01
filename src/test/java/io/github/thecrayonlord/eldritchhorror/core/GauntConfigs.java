package io.github.thecrayonlord.eldritchhorror.core;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/** The default settings with one of them changed, for tests of the night-gaunts' rules. */
final class GauntConfigs {
	private static final Gson GSON = new Gson();

	private GauntConfigs() {
	}

	static HorrorConfig with(String field, Number value) {
		JsonObject json = GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		json.addProperty(field, value);
		return GSON.fromJson(json, HorrorConfig.class).sanitized();
	}
}
