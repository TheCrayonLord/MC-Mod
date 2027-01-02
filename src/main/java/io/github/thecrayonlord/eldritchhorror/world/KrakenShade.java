package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Moves the body of the kraken in one encounter: under its prey from one side to the other as a warning, mantle first,
 * and then back until its beak is right below them. It is there by the time the tentacles rise, as they grow from the
 * crown round the beak. Where it is always means where its beak is.
 */
final class KrakenShade {
	private static final int TICKS_PER_SECOND = 20;
	/** How far off its beak comes from, and how far past its prey it goes, in blocks. Its mantle goes ahead of it. */
	private static final double FROM = 20;
	private static final double BEYOND = 8;
	/** How much of the warning it takes to pass. The rest is for it to come about. */
	private static final double PASSING = 0.5;
	/** How long it takes to turn round and to come back from as far beyond its prey as it goes, in ticks. */
	private static final int TURNING = 50;
	private static final int COMING_BACK = 25;
	/** The farthest it goes to pass in a tick, which a short warning leaves it less way for. */
	private static final double PASSING_SPEED = 0.5;
	/** How often it is looked at again how high the bed is that it passes over, and which way its mantle has room to lie. */
	private static final int LOOK_INTERVAL = 20;
	/** How far apart the ways are that it may lie, in degrees. */
	private static final float WAYS_APART = 45;
	/** Half the width of a player. */
	private static final double HALF_WIDTH = 0.3;

	private final ServerLevel level;
	private final HorrorConfig c;
	private final KrakenLife life;
	private final float yaw;
	/** The way the prey points at first, along which the body passes. */
	private final Vec3 heading;
	private @Nullable KrakenShadowEntity shadow;
	private double surface;
	/** How high the sea bed is where it is the highest under any part of it on its way past. */
	private double passedOver;
	/** Where its beak is to be. Null before it ever came. */
	private @Nullable Vec3 beak;
	/** Which way its mantle is to lie, or null if there is room for it to lie the way it comes back. */
	private @Nullable Float lie;
	private boolean settled;
	private boolean below;

	/** @param prey whom it comes for, of whom it has the wounds of the one who last hurt it the most */
	KrakenShade(ServerLevel level, float yaw, List<? extends Entity> prey, HorrorConfig c) {
		this.level = level;
		this.c = c;
		this.life = new KrakenLife(level, prey.stream().filter(ServerPlayer.class::isInstance)
				.mapToDouble(one -> KrakenDirector.harmOwed((ServerPlayer) one, c)).max().orElse(0), c);
		this.yaw = yaw;
		this.heading = Vec3.directionFromRotation(0, yaw);
	}

	/** To be called every tick with where the prey is. It comes, and is heard, in the first phase only. */
	void passUnder(Vec3 prey, Phase phase, int ticksInPhase) {
		surface = DeepWater.openSurfaceOver(level, prey).orElse(beak == null ? prey.y : surface);
		double stir = c.kraken().stirSeconds() * TICKS_PER_SECOND;
		double passing = PASSING * stir;
		double passed = ticksInPhase / passing;
		if (phase == Phase.STIRRING && passed <= 1) {
			double beyond = BEYOND * Math.clamp((stir - passing - TURNING) / COMING_BACK, 0, 1);
			double from = Math.min(FROM, PASSING_SPEED * passing - beyond);
			Vec3 under = prey.add(heading.scale(-from + (from + beyond) * passed));
			if (beak == null || ticksInPhase % LOOK_INTERVAL == 0) {
				passedOver = bedOnTheWayPast(prey, -from, beyond + KrakenBody.LENGTH);
			}
			beak = new Vec3(under.x, KrakenBody.passingHeight(prey.y, surface, passedOver, c), under.z);
			come(beak);
			glide(null);
			return;
		}
		if (phase == Phase.STIRRING) {
			if (beak == null || (ticksInPhase - (int) passing) % LOOK_INTERVAL == 1) {
				lie = wayToLie(prey);
			}
			settle(prey);
			come(beak);
		} else if (!settled) {
			// From now on it keeps its depth, as it has hold of its prey.
			settle(prey);
			settled = true;
			if (shadow != null) {
				shadow.setStrikable();
			}
		} else {
			beak = new Vec3(prey.x, beak.y, prey.z);
		}
		stay();
	}

	/** To be called every tick in which the prey has no say any more in where it is. */
	void stay() {
		glide(lie);
		if (shadow != null) {
			shadow.reach(below ? KrakenShadowEntity.Crown.REACHING_DOWN : KrakenShadowEntity.Crown.REACHING_UP);
		}
	}

	/** The way that it comes back to its prey, if that has not moved. */
	private float back() {
		return Mth.wrapDegrees(yaw + 180);
	}

	private void settle(Vec3 prey) {
		double alone = bedUnder(prey);
		double bed = Math.max(alone, bedAlong(prey, lie == null ? back() : lie));
		// With rock on all sides there is no way for it to lie, and its beak comes all the same.
		beak = new Vec3(prey.x, KrakenBody.beakHeight(surface, KrakenBody.hasRoom(surface, bed) ? bed : alone, c), prey.z);
		below = prey.y < beak.y;
	}

	private void come(Vec3 place) {
		if (shadow == null && level.isPositionEntityTicking(BlockPos.containing(place))) {
			shadow = ModEntities.KRAKEN_SHADOW.create(level, EntitySpawnReason.EVENT);
			if (shadow != null) {
				shadow.snapTo(place, yaw, 0);
				KrakenShadowEntity body = shadow;
				shadow.whenStruck((source, damage) -> life.strike(source, damage, body.tickCount));
				level.addFreshEntity(shadow);
				KrakenAttack.playRumble(level, place);
			}
		}
	}

	private void glide(@Nullable Float way) {
		if (shadow != null) {
			shadow.glideTo(beak, way);
		}
	}

	/** Where its beak comes to lie, which is where it is once it has come about. */
	Vec3 beak() {
		return beak;
	}

	/** Whether its prey is below it, as a diver can be, and its beak opens down to them. */
	boolean isAbovePrey() {
		return below;
	}

	/** Its id among the entities, or 0 if it is not to be seen. */
	int id() {
		return shadow == null ? 0 : shadow.getId();
	}

	/** Has the beak open this far, from 0 to 1, for someone who comes near to it. */
	void open(double share) {
		if (shadow != null) {
			shadow.open((float) share);
		}
	}

	void bite() {
		if (shadow != null) {
			shadow.bite();
		}
	}

	/** Whether no part of its prey is over a reef or a ledge, which its body would be in. */
	boolean isOverDeepWater(Vec3 prey) {
		return Mth.floor(surface - 0.01) - bedUnder(prey) >= Math.min(c.kraken().minDepth(), lookedAt());
	}

	/**
	 * Whether one whose feet are here is under the surface of deep water, whether or not there is a roof over them, or
	 * even water round them just there. Else they are in the shallows, on land or above the sea.
	 */
	boolean isDeepUnder(Vec3 feet) {
		int top = Mth.floor(surface - 0.01);
		int under = Mth.floor(feet.y);
		return under <= top && DeepWater.isOcean(level, BlockPos.containing(feet.x, top, feet.z))
				&& top - under + DeepWater.depthBelow(level, feet.x, feet.y, feet.z, c.kraken().minDepth())
					>= c.kraken().minDepth();
	}

	/* The sea bed */

	/** How high the bed is below someone here, under any part of them. */
	private double bedUnder(Vec3 prey) {
		double bed = Double.NEGATIVE_INFINITY;
		for (int corner = 0; corner < 4; corner++) {
			bed = Math.max(bed, bedAt(prey.add(corner % 2 == 0 ? -HALF_WIDTH : HALF_WIDTH, 0,
					corner < 2 ? -HALF_WIDTH : HALF_WIDTH)));
		}
		return bed;
	}

	/** How high the bed is where it is the highest under its mantle, if that lies this way. */
	private double bedAlong(Vec3 prey, float way) {
		Vec3 ahead = Vec3.directionFromRotation(0, way);
		double bed = Double.NEGATIVE_INFINITY;
		for (int off = 1; off <= KrakenBody.LENGTH; off++) {
			for (double aside = -KrakenBody.HALF_WIDTH; aside <= KrakenBody.HALF_WIDTH; aside++) {
				bed = Math.max(bed, bedAt(beside(prey, ahead, off, aside)));
			}
		}
		return bed;
	}

	/**
	 * How high the bed is where it is the highest under its breadth, from so far short of its prey to so far past it. What
	 * it cannot pass over, as a reef that comes near to the surface, does not count: it goes through that out of sight.
	 */
	private double bedOnTheWayPast(Vec3 prey, double from, double to) {
		double bed = bedUnder(prey);
		for (double off = from; off <= to; off++) {
			for (double aside = -KrakenBody.HALF_WIDTH; aside <= KrakenBody.HALF_WIDTH; aside++) {
				double here = bedAt(beside(prey, heading, off, aside));
				if (KrakenBody.canPassOver(surface, here)) {
					bed = Math.max(bed, here);
				}
			}
		}
		return bed;
	}

	/** The place this far ahead of another, and this far to one side of that way. */
	private static Vec3 beside(Vec3 place, Vec3 ahead, double off, double aside) {
		return place.add(ahead.x * off - ahead.z * aside, 0, ahead.z * off + ahead.x * aside);
	}

	/** How high the bed is here, or as high as makes no difference if that is lower. */
	private double bedAt(Vec3 place) {
		double top = surface - 0.01;
		return Mth.floor(top) - DeepWater.depthBelow(level, place.x, top, place.z, lookedAt());
	}

	/** How far down it is looked at how deep the water is: so far that it makes no difference how deep it is below. */
	private int lookedAt() {
		return Mth.ceil(Math.max(c.kraken().beakDepth(), c.kraken().shadowDepth()) + KrakenBody.BELOW) + 2;
	}

	/** The way to lie with the most room that is the nearest to the way that it comes back. Null if that is this. */
	private @Nullable Float wayToLie(Vec3 prey) {
		Float best = null;
		double lowest = bedAlong(prey, back());
		double enough = surface - c.kraken().beakDepth() - KrakenBody.lowestOver(0, KrakenBody.BELOW);
		for (int i = 1; i < 360 / WAYS_APART && lowest > enough; i++) {
			// To one side and the other in turn, and ever farther.
			float way = Mth.wrapDegrees(back() + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * WAYS_APART);
			double bed = bedAlong(prey, way);
			if (bed < lowest) {
				lowest = bed;
				best = way;
			}
		}
		return best;
	}

	/* Its life */

	KrakenLife life() {
		return life;
	}

	/** Where its beak is just now. */
	Vec3 place() {
		return shadow == null ? beak : shadow.position();
	}

	/** To be called every tick once the tentacles have risen, for as long as one is not cut. */
	void guard(Predicate<ServerPlayer> held) {
		if (shadow != null && settled && !life.isDead()) {
			life.guard(shadow, held);
		}
	}

	/** Has it lie there with its arms slack and its beak open. */
	void expose() {
		life.expose();
		if (shadow != null) {
			shadow.expose();
		}
	}

	/** Has it go down and be gone, or die if there is no life left in it. */
	void sink() {
		if (shadow == null) {
			return;
		}
		if (life.isDead()) {
			shadow.die();
		} else {
			shadow.sink();
		}
	}
}
