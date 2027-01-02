package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RANGE;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_SEARCH_RADIUS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.notNegative;

/** When and where the stranger shows itself, and for how long. */
public record StrangerSettings(
		/* Time between one player's sightings of the stranger, and before trying again where there was no place. */
		int minMinutes,
		int maxMinutes,
		int retrySeconds,
		/* How far from the player, in blocks, it appears behind cover. */
		int minDistance,
		int maxDistance,
		/* How near the player can come before it slips out of sight. */
		int slipDistance,
		/* How near the player can come before it is gone at once. */
		int vanishDistance,
		/* How long the slip takes, and how long it stays if left alone. */
		int slipTicks,
		int lifetimeSeconds,
		/* How many degrees to either side of where the player looks it can appear. */
		int viewAngle,
		/* How many places to try before giving up. */
		int searchTries,
		/* The sanity tier from which it takes its tall form by day. */
		int lowSanityTier,
		/* How long the start of the night counts as dusk, when it looks almost like a villager. */
		int duskTicks,
		/* How near a village, in blocks, a player sees it almost like a villager. */
		int villageDistance,
		/* The chance, from 0 to 1, that it comes to a window, and how far from the player the window may be. */
		double windowChance,
		int windowReach,
		/* How near the player can come before it leaves the window, and how long it waits there. */
		int windowVanishDistance,
		int windowLifetimeSeconds,
		/* How near to it, in degrees, the player must look to have seen it at the window. */
		int seenAngle,
		/* The chance, from 0 to 1, that it leaves something behind. */
		double leaveChance,
		/* How near water, in blocks, a player must be for it to come as the Mourner. */
		int waterDistance) {

	private static final int MAX_STRANGER_MINUTES = 600;
	/* For each of the stranger's times that is counted in seconds. */
	private static final int MAX_STRANGER_SECONDS = 600;
	private static final int MAX_STRANGER_MIN_DISTANCE = 96;
	/* It stands beyond its cover, which must be this much nearer than the farthest that it may be. */
	private static final int STRANGER_DISTANCE_SPREAD = 2;
	/* About half of the night. */
	private static final int MAX_DUSK_TICKS = 6000;
	private static final int MAX_SANITY_TIER = 3;
	private static final int MAX_WATER_DISTANCE = 48;

	public static StrangerSettings defaults() {
		return new StrangerSettings(20, 45, 30, 24, 48, 18, 8, 30, 90, 70, 24, 2, 1200, 48, 0.5, 10, 3, 40, 15, 0.25,
				12);
	}

	/** These settings with every unusable value replaced by its default. */
	public StrangerSettings sanitized() {
		StrangerSettings d = defaults();

		int min = between(minMinutes, 1, MAX_STRANGER_MINUTES, d.minMinutes);
		int max = between(maxMinutes, 1, MAX_STRANGER_MINUTES, d.maxMinutes);
		if (min > max) {
			min = d.minMinutes;
			max = d.maxMinutes;
		}
		int nearest = between(minDistance, 8, MAX_STRANGER_MIN_DISTANCE, d.minDistance);
		int farthest = between(maxDistance, 8 + STRANGER_DISTANCE_SPREAD, MAX_RANGE, d.maxDistance);
		int slip = between(slipDistance, 4, MAX_STRANGER_MIN_DISTANCE, d.slipDistance);
		int vanish = between(vanishDistance, 1, MAX_STRANGER_MIN_DISTANCE, d.vanishDistance);
		if (vanish > slip || slip > nearest || nearest + STRANGER_DISTANCE_SPREAD > farthest) {
			nearest = d.minDistance;
			farthest = d.maxDistance;
			slip = d.slipDistance;
			vanish = d.vanishDistance;
		}
		int windowReach = between(this.windowReach, 3, MAX_SEARCH_RADIUS, d.windowReach);
		int windowVanish = between(windowVanishDistance, 1, MAX_SEARCH_RADIUS, d.windowVanishDistance);
		if (windowVanish > windowReach) {
			windowReach = d.windowReach;
			windowVanish = d.windowVanishDistance;
		}

		return new StrangerSettings(
				min,
				max,
				between(retrySeconds, 5, MAX_STRANGER_SECONDS, d.retrySeconds),
				nearest,
				farthest,
				slip,
				vanish,
				between(slipTicks, 5, 200, d.slipTicks),
				between(lifetimeSeconds, 5, MAX_STRANGER_SECONDS, d.lifetimeSeconds),
				between(viewAngle, 10, 180, d.viewAngle),
				between(searchTries, 1, 200, d.searchTries),
				between(lowSanityTier, 1, MAX_SANITY_TIER, d.lowSanityTier),
				between(duskTicks, 0, MAX_DUSK_TICKS, d.duskTicks),
				between(villageDistance, 8, MAX_RANGE, d.villageDistance),
				notNegative(windowChance, 1, d.windowChance),
				windowReach,
				windowVanish,
				between(windowLifetimeSeconds, 5, MAX_STRANGER_SECONDS, d.windowLifetimeSeconds),
				between(seenAngle, 1, 90, d.seenAngle),
				notNegative(leaveChance, 1, d.leaveChance),
				between(waterDistance, 1, MAX_WATER_DISTANCE, d.waterDistance));
	}
}
