package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_STACK;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;

/** How the kraken is killed, and what that brings. */
public record KrakenFightSettings(
		/* Health of the kraken, which it has again in full each time it comes. Only its beak can be hurt. */
		int health,
		/* The share of a blow on the beak that counts while it still has a tentacle that is not cut. */
		double guardedFactor,
		/* How long it lies there with its beak exposed once they are cut. With 0 it sinks away at once. */
		int exposedSeconds,
		/* What it leaves when it is killed, besides its beak. */
		int inkMin,
		int inkMax,
		int killTendonMin,
		int killTendonMax,
		int killExperience,
		/* Those within this many blocks of it as it dies have killed it, and are left alone for so many days. */
		int killRadius,
		int killQuietDays) {

	public static KrakenFightSettings defaults() {
		return new KrakenFightSettings(430, 0.15, 20, 2, 4, 4, 8, 100, 64, 5);
	}

	/** These settings with every unusable value replaced by its default. */
	public KrakenFightSettings sanitized() {
		KrakenFightSettings d = defaults();

		int inkMin = between(this.inkMin, 0, MAX_STACK, d.inkMin);
		int inkMax = between(this.inkMax, 0, MAX_STACK, d.inkMax);
		if (inkMin > inkMax) {
			inkMin = d.inkMin;
			inkMax = d.inkMax;
		}
		int killTendonMin = between(this.killTendonMin, 0, MAX_STACK, d.killTendonMin);
		int killTendonMax = between(this.killTendonMax, 0, MAX_STACK, d.killTendonMax);
		if (killTendonMin > killTendonMax) {
			killTendonMin = d.killTendonMin;
			killTendonMax = d.killTendonMax;
		}

		return new KrakenFightSettings(
				between(health, 20, 5000, d.health),
				between(guardedFactor, 0, 1, d.guardedFactor),
				between(exposedSeconds, 0, 120, d.exposedSeconds),
				inkMin,
				inkMax,
				killTendonMin,
				killTendonMax,
				between(killExperience, 0, 10000, d.killExperience),
				between(killRadius, 8, 512, d.killRadius),
				between(killQuietDays, 0, 100, d.killQuietDays));
	}
}
