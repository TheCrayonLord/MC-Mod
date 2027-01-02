package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RADIUS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RANGE;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_SEARCH_RADIUS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_SECONDS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_STACK;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.notNegative;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.positive;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;

/** When the screecher comes, what it can do, and what drives it off. */
public record ScreecherSettings(
		/* Nights from the first on which someone can hear it to its first visit, which is best heard only. */
		int firstVisitMinNights,
		int firstVisitMaxNights,
		int minNights,
		int maxNights,
		double dodgedFactor,
		int minNightsFloor,
		int firstScreechSeconds,
		int secondScreechSeconds,
		int arrivalSeconds,
		int spawnDistance,
		/* How far from the ideal place, in blocks, to look for one where it can appear. */
		int spawnSearchRadius,
		/* How many more times to look if there is none, and the time between tries. */
		int spawnRetries,
		int spawnRetrySeconds,
		int sleepBlockRadius,
		double driveOffDamage,
		double adaptResist,
		/* How many resistances it can have at once. The oldest goes when there is one too many. */
		int maxAdaptations,
		double speedPerReturn,
		double maxSpeedBonus,
		/* How far it can see and hear, and be seen, in blocks. */
		int sightRange,
		/* How far it can strike, in blocks, and the time between strikes. */
		double reach,
		double attackDamage,
		/* The share of each strike that armour and enchantments do nothing against, from 0 to 1. */
		double armourPiercingShare,
		/* How long a shield that stops a strike is out of use. */
		double shieldDisableSeconds,
		double attackSeconds,
		double baseSpeed,
		/* The longest it stays in sight once it has begun to leave. */
		int leaveSeconds,
		/* How many strange sinews it drops when driven off. */
		int sinewMin,
		int sinewMax,
		/* The share of the damage done by fire, whoever lit it, that counts towards driving it off. */
		double fireFactor,
		/* The lowest gap that it enters, in blocks. 5 means that it never stoops. */
		int lowestGap,
		/* Its speed stooped or crawling, as a share of its own. */
		double crawlSpeed,
		/* How fast it climbs, in blocks a tick, and how far above where it began. 0 means never. */
		double climbSpeed,
		int climbHeight,
		/* Whether fire, lava and magma keep it off a way to its prey. */
		boolean shunsFire,
		/* How long a way it finds, in blocks from where it is, if it has to go through low places. Less
		 * than sightRange makes no difference, as it always looks that far. */
		int longWay) {

	/* The screecher searches every block in reach for an opening, so the work grows with the cube of this. */
	private static final double MAX_REACH = 16;
	private static final int MAX_ADAPTATIONS = 32;
	private static final double MIN_CRAWL_SPEED = 0.1;
	private static final double MIN_CLIMB_SPEED = 0.05;
	private static final double MAX_CLIMB_SPEED = 1;
	/* The usual sight range. */
	private static final int MIN_LONG_WAY = 48;
	/* The time that a search takes grows with it. */
	private static final int MAX_LONG_WAY = 192;
	/* The whole height of the Overworld. */
	private static final int MAX_CLIMB_HEIGHT = 384;

	public static ScreecherSettings defaults() {
		return new ScreecherSettings(
				1, 3, 8, 15, 0.5, 3, 0, 75, 150, 48, 16, 5, 2, 64, 150, 0.5, 5, 0.05, 0.3, 48, 4.5, 9.0, 0.5, 5,
				1.0, 0.36, 10, 1, 2, 0.25, 1, 0.45, 0.2, 64, false, 96);
	}

	/** These settings with every unusable value replaced by its default. */
	public ScreecherSettings sanitized() {
		ScreecherSettings d = defaults();

		int firstVisitMin = positive(firstVisitMinNights, d.firstVisitMinNights);
		int firstVisitMax = positive(firstVisitMaxNights, d.firstVisitMaxNights);
		if (firstVisitMin > firstVisitMax) {
			firstVisitMin = d.firstVisitMinNights;
			firstVisitMax = d.firstVisitMaxNights;
		}
		int minNights = positive(this.minNights, d.minNights);
		int maxNights = positive(this.maxNights, d.maxNights);
		int floor = positive(minNightsFloor, d.minNightsFloor);
		if (minNights > maxNights) {
			minNights = d.minNights;
			maxNights = d.maxNights;
		}
		if (floor > minNights) {
			minNights = d.minNights;
			maxNights = d.maxNights;
			floor = d.minNightsFloor;
		}

		int firstScreech = notNegative(firstScreechSeconds, d.firstScreechSeconds);
		int secondScreech = notNegative(secondScreechSeconds, d.secondScreechSeconds);
		int arrival = notNegative(arrivalSeconds, MAX_SECONDS, d.arrivalSeconds);
		if (firstScreech > secondScreech || secondScreech > arrival) {
			firstScreech = d.firstScreechSeconds;
			secondScreech = d.secondScreechSeconds;
			arrival = d.arrivalSeconds;
		}

		int spawnDistance = positive(this.spawnDistance, MAX_RANGE, d.spawnDistance);
		int searchRadius = notNegative(spawnSearchRadius, MAX_SEARCH_RADIUS, d.spawnSearchRadius);
		if (searchRadius >= spawnDistance) {
			// It could appear on top of its target.
			spawnDistance = d.spawnDistance;
			searchRadius = d.spawnSearchRadius;
		}

		int sinewMin = notNegative(this.sinewMin, d.sinewMin);
		int sinewMax = notNegative(this.sinewMax, d.sinewMax);
		if (sinewMin > sinewMax || sinewMax > MAX_STACK) {
			sinewMin = d.sinewMin;
			sinewMax = d.sinewMax;
		}

		return new ScreecherSettings(
				firstVisitMin,
				firstVisitMax,
				minNights,
				maxNights,
				dodgedFactor > 0 && dodgedFactor <= 1 ? dodgedFactor : d.dodgedFactor,
				floor,
				firstScreech,
				secondScreech,
				arrival,
				spawnDistance,
				searchRadius,
				notNegative(spawnRetries, d.spawnRetries),
				positive(spawnRetrySeconds, MAX_SECONDS, d.spawnRetrySeconds),
				positive(sleepBlockRadius, MAX_RADIUS, d.sleepBlockRadius),
				positive(driveOffDamage, d.driveOffDamage),
				adaptResist >= 0 && adaptResist <= 1 ? adaptResist : d.adaptResist,
				notNegative(maxAdaptations, MAX_ADAPTATIONS, d.maxAdaptations),
				notNegative(speedPerReturn, d.speedPerReturn),
				notNegative(maxSpeedBonus, d.maxSpeedBonus),
				positive(sightRange, MAX_RANGE, d.sightRange),
				positive(reach, MAX_REACH, d.reach),
				positive(attackDamage, d.attackDamage),
				armourPiercingShare >= 0 && armourPiercingShare <= 1 ? armourPiercingShare : d.armourPiercingShare,
				notNegative(shieldDisableSeconds, MAX_SECONDS, d.shieldDisableSeconds),
				positive(attackSeconds, MAX_SECONDS, d.attackSeconds),
				positive(baseSpeed, d.baseSpeed),
				positive(leaveSeconds, MAX_SECONDS, d.leaveSeconds),
				sinewMin,
				sinewMax,
				notNegative(fireFactor, 1, d.fireFactor),
				between(lowestGap, 1, ScreecherPosture.STANDING_GAP, d.lowestGap),
				between(crawlSpeed, MIN_CRAWL_SPEED, 1, d.crawlSpeed),
				between(climbSpeed, MIN_CLIMB_SPEED, MAX_CLIMB_SPEED, d.climbSpeed),
				notNegative(climbHeight, MAX_CLIMB_HEIGHT, d.climbHeight),
				shunsFire,
				between(longWay, MIN_LONG_WAY, MAX_LONG_WAY, d.longWay));
	}
}
