package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab;
import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;

/**
 * Holds a swimmer and pulls them down, whatever their client makes of it. It is the client that moves a player, and it
 * is told where to. As it hears of that late on a slow connection, and the server hears of the player later still,
 * they are put back only if they are higher than one who heard of it a second late would be. So a client that does as
 * told is never corrected, and one that does not gains that second and no more.
 */
final class SwimmerTether {
	private static final int NOTICE_TICKS = 20;
	/** How far a swimmer may run on until they must have heard of it. */
	private static final double RUN_ON = 3;
	/** How far they may be from where they are to be after that. */
	private static final double SLACK = 0.5;
	/** Half the width of a player. */
	private static final double HALF_WIDTH = 0.3;

	private final ServerLevel level;
	private final HorrorConfig c;
	private final double surface;
	/** Where their feet were when it took hold of them. */
	private final Vec3 start;
	/** As far down as they have come by themselves since, as nobody is lifted. */
	private double sunk;
	/** How high they are, or as high as they may be if they claim to be higher. */
	private double height;
	private double bottom;
	private int ticks;
	private int ticksPulled;

	SwimmerTether(ServerPlayer p, double surface, HorrorConfig c) {
		this.level = p.level();
		this.c = c;
		this.surface = surface;
		this.start = p.position();
		this.sunk = start.y;
		this.height = start.y;
		this.bottom = start.y;
	}

	/** Where it pulls them to. */
	Vec3 end() {
		return new Vec3(start.x, KrakenGrab.bottom(sunk, surface, floor(), c), start.z);
	}

	/** What their client is to be told now. */
	SwimmerHoldPayload hold() {
		return new SwimmerHoldPayload(new Vec3(start.x, bottom, start.z), c.krakenPullSpeed());
	}

	/** To be called every tick, once they have moved. */
	void apply(ServerPlayer p, boolean pulls) {
		ticks++;
		if (pulls) {
			ticksPulled++;
		}
		Vec3 now = p.position();
		if (ticks <= NOTICE_TICKS && now.y > start.y - c.krakenPullSpeed() * ticksPulled - RUN_ON) {
			sunk = Math.min(sunk, now.y);
		}
		bottom = pulls ? end().y : sunk;
		double highest = Math.max(bottom, start.y - c.krakenPullSpeed() * Math.max(0, ticksPulled - NOTICE_TICKS));
		double slack = ticks > NOTICE_TICKS ? SLACK : RUN_ON;
		if (now.subtract(start).horizontalDistance() > slack || now.y > highest + slack || now.y < bottom - slack) {
			Vec3 place = new Vec3(start.x, Math.clamp(now.y, bottom, highest), start.z);
			p.connection.teleport(new PositionMoveRotation(place, Vec3.ZERO, 0, 0), Relative.ROTATION);
		}
		height = Math.clamp(p.getY(), bottom, highest);
	}

	/** Whether there still is water where it holds them. They may claim to be out of it for a moment. */
	boolean isInWater() {
		return DeepWater.isWater(level, new Vec3(start.x, height, start.z));
	}

	/** The top of the highest floor below any part of them. Looked for from where they are, wherever they claim to be. */
	private double floor() {
		int limit = c.krakenPullDepth() + 2;
		int depth = limit;
		for (int corner = 0; corner < 4; corner++) {
			depth = Math.min(depth, DeepWater.depthBelow(level, start.x + (corner % 2 == 0 ? -HALF_WIDTH : HALF_WIDTH),
					height, start.z + (corner < 2 ? -HALF_WIDTH : HALF_WIDTH), limit));
		}
		return Mth.floor(height) - depth;
	}
}
