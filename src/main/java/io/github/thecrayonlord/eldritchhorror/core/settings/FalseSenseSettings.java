package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RADIUS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_SECONDS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.positive;

/** Sounds that nothing made, and screechers that are not there. */
public record FalseSenseSettings(
		/* Time between small false sounds, and how far away, in blocks, they can seem to be. */
		int falseSoundMinSeconds,
		int falseSoundMaxSeconds,
		int falseSoundDistance,
		/* Time at night between false screeches, and how far away, in blocks, they seem to be. */
		int falseScreechMinSeconds,
		int falseScreechMaxSeconds,
		int falseScreechDistance,
		/* Time at night between phantoms: screechers that only one player sees, and that are not there. */
		int phantomMinSeconds,
		int phantomMaxSeconds,
		/* How far from the player, in blocks, a phantom appears, and how near they can come before it vanishes. */
		int phantomMinDistance,
		int phantomMaxDistance,
		int phantomVanishDistance,
		/* How long the player can look straight at a phantom, and how long one lasts if left alone. */
		int phantomStareSeconds,
		int phantomLifetimeTicks) {

	private static final int MAX_TICKS = MAX_SECONDS * 20;
	/* Places for it to appear are looked for block by block, at any height if underground. */
	private static final int MAX_PHANTOM_DISTANCE = 64;

	public static FalseSenseSettings defaults() {
		return new FalseSenseSettings(60, 180, 8, 240, 600, 48, 180, 480, 16, 32, 6, 2, 400);
	}

	/** These settings with every unusable value replaced by its default. */
	public FalseSenseSettings sanitized() {
		FalseSenseSettings d = defaults();

		int soundMin = positive(falseSoundMinSeconds, d.falseSoundMinSeconds);
		int soundMax = positive(falseSoundMaxSeconds, MAX_SECONDS, d.falseSoundMaxSeconds);
		if (soundMin > soundMax) {
			soundMin = d.falseSoundMinSeconds;
			soundMax = d.falseSoundMaxSeconds;
		}
		int screechMin = positive(falseScreechMinSeconds, d.falseScreechMinSeconds);
		int screechMax = positive(falseScreechMaxSeconds, MAX_SECONDS, d.falseScreechMaxSeconds);
		if (screechMin > screechMax) {
			screechMin = d.falseScreechMinSeconds;
			screechMax = d.falseScreechMaxSeconds;
		}

		int phantomMin = positive(phantomMinSeconds, d.phantomMinSeconds);
		int phantomMax = positive(phantomMaxSeconds, MAX_SECONDS, d.phantomMaxSeconds);
		if (phantomMin > phantomMax) {
			phantomMin = d.phantomMinSeconds;
			phantomMax = d.phantomMaxSeconds;
		}
		int phantomNearest = positive(phantomMinDistance, d.phantomMinDistance);
		int phantomFarthest = positive(phantomMaxDistance, MAX_PHANTOM_DISTANCE, d.phantomMaxDistance);
		int phantomVanish = positive(phantomVanishDistance, d.phantomVanishDistance);
		if (phantomVanish >= phantomNearest || phantomNearest >= phantomFarthest) {
			// It would vanish as it appeared, or have nowhere to appear.
			phantomNearest = d.phantomMinDistance;
			phantomFarthest = d.phantomMaxDistance;
			phantomVanish = d.phantomVanishDistance;
		}

		return new FalseSenseSettings(
				soundMin,
				soundMax,
				positive(falseSoundDistance, MAX_RADIUS, d.falseSoundDistance),
				screechMin,
				screechMax,
				positive(falseScreechDistance, MAX_RADIUS, d.falseScreechDistance),
				phantomMin,
				phantomMax,
				phantomNearest,
				phantomFarthest,
				phantomVanish,
				positive(phantomStareSeconds, MAX_SECONDS, d.phantomStareSeconds),
				positive(phantomLifetimeTicks, MAX_TICKS, d.phantomLifetimeTicks));
	}
}
