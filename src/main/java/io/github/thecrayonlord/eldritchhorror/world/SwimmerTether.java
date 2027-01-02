package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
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

	private final ServerLevel level;
	private final HorrorConfig c;
	private final Vec3 start;
	/** Where they came to rest after they heard that they are held. They are put back onto the way from there. */
	private Vec3 rest;
	private int ticks;
	private int ticksPulled;
	/** Where it pulled them to in the last tick. Null before it pulls. */
	private @Nullable Vec3 target;
	/** How long their way is, counted from when it began to pull. */
	private double way;
	/** How much of it may be left by now. */
	private double left;

	SwimmerTether(ServerPlayer p, HorrorConfig c) {
		this.level = p.level();
		this.c = c;
		this.start = p.position();
		this.rest = start;
	}

	/** To be called every tick until it pulls, once they have moved. They only stay where they are. */
	void hold(ServerPlayer p) {
		ticks++;
		Vec3 now = p.position();
		boolean heard = ticks > NOTICE_TICKS;
		if (!now.closerThan(heard ? rest : start, heard ? SLACK : RUN_ON)) {
			putBack(p, rest);
		} else if (!heard && isWellInWater(now)) {
			rest = now;
		}
	}

	/** To be called every tick once it pulls. The beak may go with a boat. */
	void pull(ServerPlayer p, Vec3 to) {
		ticks++;
		if (ticks <= NOTICE_TICKS && p.position().closerThan(start, RUN_ON) && isWellInWater(p.position())) {
			rest = p.position();
		}
		way = Math.max(way + (target == null ? 0 : to.distanceTo(target)), rest.distanceTo(to));
		target = to;
		left = Math.max(0, way - c.krakenPullSpeed() * Math.max(0, ++ticksPulled - NOTICE_TICKS));
		if (!p.position().closerThan(to, left + (ticks > NOTICE_TICKS ? SLACK : RUN_ON) + 1e-6)) {
			putBack(p, onTheWay(left));
		}
	}

	/** Whether they must have come to the end of their way by now, whatever they claim. */
	boolean isAtTheEnd() {
		return target != null && left <= 0;
	}

	/** Whether there still is water where it holds them. They may claim to be out of it for a moment. */
	boolean isInWater(ServerPlayer p) {
		return DeepWater.isWater(level, target == null ? rest : onTheWay(p.position().distanceTo(target)));
	}

	/** Whether they could be held here. Right at the surface they would be out of the water again at the least movement. */
	private boolean isWellInWater(Vec3 feet) {
		return DeepWater.isWater(level, feet) && DeepWater.isWater(level, feet.add(0, 0.25, 0));
	}

	/** The place on their way with this much of it left. */
	private Vec3 onTheWay(double distance) {
		Vec3 back = rest.subtract(target);
		return target.add(back.scale(Math.min(1, distance / Math.max(back.length(), 1e-9))));
	}

	private static void putBack(ServerPlayer p, Vec3 place) {
		p.connection.teleport(new PositionMoveRotation(place, Vec3.ZERO, 0, 0), Relative.ROTATION);
	}
}
