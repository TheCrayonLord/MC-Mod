package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_STACK;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;
import static io.github.thecrayonlord.eldritchhorror.core.settings.NightSettings.MAX_STAGE;

/** When night-gaunts hunt, how they fly, and where they carry a player. */
public record GauntSettings(
		/* The stage from which night-gaunts hunt, and the time between one player's visits from them. */
		int fromStage,
		int minSeconds,
		int maxSeconds,
		/* The stage from which they come in pairs (8 is never), and how many can be near one player at once. */
		int pairFromStage,
		int maxNearPlayer,
		/* How near one counts towards that, in blocks over the land. */
		int capRadius,
		/* How far off and how high above the player, in blocks, one appears. */
		int spawnDistance,
		int spawnHeight,
		double health,
		/* How fast one flies alone, and with a player, in blocks per tick. */
		double flySpeed,
		double carrySpeed,
		/* How near it must be to take hold of a player, in blocks. */
		double grabReach,
		/* How high above the ground it keeps on its way, and how near the player it swoops. */
		int approachHeight,
		int swoopDistance,
		/* How high above a player whom it cannot take it circles, and how wide. */
		int circleHeight,
		int circleRadius,
		/* How high above the ground it carries, and how far from where it took them, in blocks. */
		int carryHeight,
		int carryMinDistance,
		int carryMaxDistance,
		/* With nowhere safe to let go by this many times the planned distance, it turns back to where it took them. */
		int carryTurnBackFactor,
		/* How high above the ground, in blocks, it lets go. */
		int dropHeight,
		/* How much damage makes it let go early. */
		double releaseDamage,
		/* How long it hunts with nobody to take before it leaves. */
		int patienceSeconds,
		/* Once it leaves, it is gone when no player is this near, in blocks, or after this long. */
		int leaveDistance,
		int leaveSeconds,
		/* How long after one lets go of a player none may take them. */
		int graceSeconds,
		/* How many gaunt hides one drops. */
		int hideMin,
		int hideMax,
		/* How near a warding lantern, in blocks, they will not swoop. */
		int lanternRadius,
		/* How far from where they hung, in blocks, a player who left the game in its grip may be set down. */
		int landingSearch) {

	private static final int MAX_GAUNT_SECONDS = 2 * 60 * 60;
	private static final double MIN_GAUNT_SPEED = 0.05;
	private static final double MAX_GAUNT_SPEED = 3;
	private static final int MAX_GAUNT_CARRY_DISTANCE = 1000;
	/*
	 * A fall takes a point of health for each block beyond the third. From no higher than these, with the little
	 * that a night-gaunt may overshoot, an unarmoured player at full health lives.
	 */
	private static final int MAX_GAUNT_CARRY_HEIGHT = 20;
	private static final int MAX_GAUNT_DROP_HEIGHT = 19;

	public static GauntSettings defaults() {
		return new GauntSettings(
				3, 240, 600, 5, 2, 96, 48, 24, 30.0, 0.5, 0.9, 1.5, 8, 16, 12, 10, 18, 120, 220, 3, 9, 10.0, 30,
				64, 10, 30, 0, 2, 12, 8);
	}

	/** These settings with every unusable value replaced by its default. */
	public GauntSettings sanitized() {
		GauntSettings d = defaults();

		int min = between(minSeconds, 10, MAX_GAUNT_SECONDS, d.minSeconds);
		int max = between(maxSeconds, 10, MAX_GAUNT_SECONDS, d.maxSeconds);
		if (min > max) {
			min = d.minSeconds;
			max = d.maxSeconds;
		}
		int carryNearest = between(carryMinDistance, 8, MAX_GAUNT_CARRY_DISTANCE, d.carryMinDistance);
		int carryFarthest = between(carryMaxDistance, 8, MAX_GAUNT_CARRY_DISTANCE, d.carryMaxDistance);
		if (carryNearest > carryFarthest) {
			carryNearest = d.carryMinDistance;
			carryFarthest = d.carryMaxDistance;
		}
		int carryHeight = between(this.carryHeight, 6, MAX_GAUNT_CARRY_HEIGHT, d.carryHeight);
		int dropHeight = between(this.dropHeight, 0, MAX_GAUNT_DROP_HEIGHT, d.dropHeight);
		if (dropHeight >= carryHeight) {
			carryHeight = d.carryHeight;
			dropHeight = d.dropHeight;
		}
		int hideMin = between(this.hideMin, 0, MAX_STACK, d.hideMin);
		int hideMax = between(this.hideMax, 0, MAX_STACK, d.hideMax);
		if (hideMin > hideMax) {
			hideMin = d.hideMin;
			hideMax = d.hideMax;
		}

		return new GauntSettings(
				between(fromStage, 1, MAX_STAGE, d.fromStage),
				min,
				max,
				between(pairFromStage, 1, MAX_STAGE + 1, d.pairFromStage),
				between(maxNearPlayer, 1, 8, d.maxNearPlayer),
				between(capRadius, 16, 256, d.capRadius),
				between(spawnDistance, 16, 96, d.spawnDistance),
				between(spawnHeight, 8, 64, d.spawnHeight),
				between(health, 1, 1024, d.health),
				between(flySpeed, MIN_GAUNT_SPEED, MAX_GAUNT_SPEED, d.flySpeed),
				between(carrySpeed, MIN_GAUNT_SPEED, MAX_GAUNT_SPEED, d.carrySpeed),
				between(grabReach, 0.5, 6, d.grabReach),
				between(approachHeight, 2, 64, d.approachHeight),
				between(swoopDistance, 4, 64, d.swoopDistance),
				between(circleHeight, 4, 64, d.circleHeight),
				between(circleRadius, 2, 48, d.circleRadius),
				carryHeight,
				carryNearest,
				carryFarthest,
				between(carryTurnBackFactor, 2, 10, d.carryTurnBackFactor),
				dropHeight,
				between(releaseDamage, 1, 1024, d.releaseDamage),
				between(patienceSeconds, 1, 600, d.patienceSeconds),
				between(leaveDistance, 16, 256, d.leaveDistance),
				between(leaveSeconds, 1, 120, d.leaveSeconds),
				between(graceSeconds, 0, 3600, d.graceSeconds),
				hideMin,
				hideMax,
				between(lanternRadius, 1, 48, d.lanternRadius),
				between(landingSearch, 1, 32, d.landingSearch));
	}
}
