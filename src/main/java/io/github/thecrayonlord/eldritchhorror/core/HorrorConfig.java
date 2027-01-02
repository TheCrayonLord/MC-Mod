package io.github.thecrayonlord.eldritchhorror.core;

import com.google.gson.annotations.JsonAdapter;
import io.github.thecrayonlord.eldritchhorror.core.settings.DeepOneSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.FalseSenseSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.GauntSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.KrakenFightSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.KrakenSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.NightSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.SanitySettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.ScreecherSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.StrangerSettings;
import io.github.thecrayonlord.eldritchhorror.core.settings.WardingFloatSettings;

/**
 * Every tunable number in the mod, in groups. The settings file knows nothing of the groups: {@link SettingsFile}
 * says what each setting is called there. It has them in the order of the groups, and of the settings in each.
 */
@JsonAdapter(SettingsFile.Adapter.class)
public record HorrorConfig(
		NightSettings nights,
		SanitySettings sanity,
		FalseSenseSettings falseSenses,
		ScreecherSettings screecher,
		StrangerSettings stranger,
		GauntSettings gaunt,
		DeepOneSettings deepOne,
		KrakenSettings kraken,
		WardingFloatSettings wardingFloat,
		KrakenFightSettings krakenFight) {

	public static HorrorConfig defaults() {
		return new HorrorConfig(
				NightSettings.defaults(),
				SanitySettings.defaults(),
				FalseSenseSettings.defaults(),
				ScreecherSettings.defaults(),
				StrangerSettings.defaults(),
				GauntSettings.defaults(),
				DeepOneSettings.defaults(),
				KrakenSettings.defaults(),
				WardingFloatSettings.defaults(),
				KrakenFightSettings.defaults());
	}

	/** The highest stage: one more than the number of thresholds, as the first stage needs none. */
	public int lastStage() {
		return nights.stageThresholds().size() + 1;
	}

	/** This config with every unusable value replaced by its default. A rule that reaches across groups belongs here. */
	public HorrorConfig sanitized() {
		return new HorrorConfig(
				nights.sanitized(),
				sanity.sanitized(),
				falseSenses.sanitized(),
				screecher.sanitized(),
				stranger.sanitized(),
				gaunt.sanitized(),
				deepOne.sanitized(),
				kraken.sanitized(),
				wardingFloat.sanitized(),
				krakenFight.sanitized());
	}
}
