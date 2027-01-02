package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import java.util.Optional;
import java.util.stream.DoubleStream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Holds a swimmer and pulls them to the beak, whatever their client makes of it. It is the client that moves a player,
 * and it is told where to. As it hears of that late on a slow connection, and the server hears of the player later
 * still, they are put back only if they are farther off than one who heard of it a second late would be. So a client that
 * does as told is never corrected, and one that does not gains that second and no more.
 */
final class SwimmerTether {
	/** Within this many ticks they must have heard that they are held. */
	private static final int NOTICE_TICKS = 20;
	/** How far a swimmer may run on until they must have heard of it. */
	private static final double RUN_ON = 3;
	/** How far they may be from where they are to be after that. */
	private static final double SLACK = 0.5;

	/** How tall one is who lies in the water, and so how much room there is at least where anyone is. */
	private static final double LYING = 0.6;
	/** How far apart the places are at which it is looked for room, if there is none where they should be. */
	private static final double STEP = 0.25;
	/** How far beyond the place where it took hold of them it is looked for room. */
	private static final double BEYOND_START = 2;
	/** To touch a block is not to be in it. */
	private static final double TOUCHING = 0.01;

	private final ServerLevel level;
	private final HorrorConfig c;
	/** The room they take, standing if they can stand where it takes hold of them. Whatever they make of themselves later. */
	private final EntityDimensions size;
	private final Vec3 start;
	/** Where they are to be by now: where they came to rest after they heard that they are held, and then on their way. */
	private Vec3 due;
	private int ticks;
	private int ticksPulled;
	/** Where it pulled them to in the last tick. Null before it pulls. */
	private @Nullable Vec3 target;
	/**
	 * How long their way is, counted from when it began to pull. What they swim until they must have heard of it changes
	 * it, and the beak's own moving makes it longer. Nothing else does.
	 */
	private double way;

	SwimmerTether(ServerPlayer p, HorrorConfig c) {
		this.level = p.level();
		this.c = c;
		this.start = p.position();
		this.due = start;
		EntityDimensions standing = p.getDimensions(Pose.STANDING);
		this.size = hasRoom(p, standing, start) ? standing : EntityDimensions.scalable(standing.width(), (float) LYING);
	}

	/** To be called every tick until it pulls, once they have moved. They only stay where they are. */
	void hold(ServerPlayer p) {
		ticks++;
		if (!followWhatTheyDoUnheard(p)) {
			keepWithin(p, due, SLACK);
		}
	}

	/** To be called every tick once it pulls. The beak may go with a boat. */
	void pull(ServerPlayer p, Vec3 to) {
		ticks++;
		boolean follows = followWhatTheyDoUnheard(p);
		way = target == null || follows ? due.distanceTo(to) : way + to.distanceTo(target);
		target = to;
		if (++ticksPulled > NOTICE_TICKS) {
			moveOn(p, to);
		}
		putOutOfRock(p);
		keepWithin(p, to, due.distanceTo(to) + (ticks > NOTICE_TICKS ? SLACK : RUN_ON));
	}

	/**
	 * Whether they must have come to the end of their way by now, whatever they claim. So must those whom something in
	 * the way keeps from it: they are bitten where they are.
	 */
	boolean isAtTheEnd() {
		return target != null && way <= c.kraken().pullSpeed() * (ticksPulled - NOTICE_TICKS);
	}

	/** Whether they may not have heard yet that they are held. Then they are to be wherever they come to, within reason. */
	private boolean followWhatTheyDoUnheard(ServerPlayer p) {
		Vec3 now = p.position();
		boolean follows = ticks <= NOTICE_TICKS && now.closerThan(start, RUN_ON);
		if (follows && isWellInWater(now)) {
			due = now;
		}
		return follows;
	}

	/**
	 * As far as their client would go in a tick, which blocks stop as they would stop it. The game lets one who is in a
	 * block already go on through it, so if one was put there they are first taken back out of it.
	 */
	private void moveOn(ServerPlayer p, Vec3 to) {
		if (!hasRoom(p, size, due) && !findRoom(p)) {
			return;
		}
		Vec3 left = to.subtract(due);
		Vec3 step = left.scale(Math.min(1, c.kraken().pullSpeed() / Math.max(left.length(), 1e-9)));
		AABB box = size.makeBoundingBox(due);
		due = due.add(Entity.collideBoundingBox(p, step, box, level, level.getEntityCollisions(p, box.expandTowards(step))));
	}

	/** One in whom a block was put is taken back to this side of it, or they would come out of it on the other. */
	private void putOutOfRock(ServerPlayer p) {
		if (level.noBlockCollision(p, p.getBoundingBox().deflate(TOUCHING))) {
			return;
		}
		nearestRoom(p, p.position(), wayBack()).ifPresent(place -> teleport(p, place));
	}

	private void keepWithin(ServerPlayer p, Vec3 place, double distance) {
		if (!p.position().closerThan(place, distance + 1e-6) && findRoom(p)) {
			teleport(p, due);
		}
	}

	private static void teleport(ServerPlayer p, Vec3 place) {
		p.connection.teleport(new PositionMoveRotation(place, Vec3.ZERO, 0, 0), Relative.ROTATION);
	}

	/**
	 * Something may have been put where they are to be. Then that is the nearest place with room on the way that they came,
	 * if any is, as nothing may be passed through. Before it pulls them they may be anywhere near.
	 */
	private boolean findRoom(ServerPlayer p) {
		if (hasRoom(p, size, due)) {
			return true;
		}
		Vec3 back = target == null ? p.position() : wayBack();
		Optional<Vec3> place = nearestRoom(p, due, back);
		if (target == null && place.isEmpty()) {
			place = nearestRoom(p, due, start);
		}
		place.ifPresent(found -> due = found);
		return place.isPresent();
	}

	/** Back to where it took hold of them, and some way on, as the block may be right there. */
	private Vec3 wayBack() {
		Vec3 back = start.subtract(target);
		return start.add(back.scale(BEYOND_START / Math.max(back.length(), 1e-9)));
	}

	private Optional<Vec3> nearestRoom(ServerPlayer p, Vec3 from, Vec3 to) {
		double length = from.distanceTo(to);
		return DoubleStream.iterate(STEP, off -> off < length + STEP, off -> off + STEP)
				.mapToObj(off -> from.lerp(to, Math.min(1, off / Math.max(length, 1e-9))))
				.filter(place -> hasRoom(p, size, place)).findFirst();
	}

	private boolean hasRoom(ServerPlayer p, EntityDimensions size, Vec3 feet) {
		return level.noCollision(p, size.makeBoundingBox(feet));
	}

	/** Whether they could be held here. Right at the surface they would be out of the water again at the least movement. */
	private boolean isWellInWater(Vec3 feet) {
		return DeepWater.isWater(level, feet) && DeepWater.isWater(level, feet.add(0, 0.25, 0));
	}
}
