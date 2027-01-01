package io.github.thecrayonlord.eldritchhorror.world;

import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Slows or holds a boat, whatever its rider's client makes of it. A boat with a player at the oars is moved by
 * that client, which is told how much to slow. As it hears of it late on a slow connection, and the server hears
 * of the boat later still, a boat may run on a little before it is put back. A client that slows as told never
 * uses that up, and one that does not soon has.
 *
 * <p>No jump is too long to be undone. The game stops those of over 10 blocks, but not if the player is the host of
 * the world. A teleport by an operator looks no different from here, so the encounter must be over by then.
 *
 * <p>Only the way over the water counts. A boat may bob, sink or be lifted a little.
 */
final class BoatTether {
	/** The farthest a boat comes in a tick: rowed as fast as can be, in a current that helps. */
	private static final double TOP_SPEED = 0.55;
	/** How far a slowed boat may run on. Enough for a client that hears of it half a second late. */
	private static final double SLOWED_SLACK = 3;
	/** How far a held boat may run on, and for how many ticks. After that it is held where it is by then. */
	private static final double HELD_SLACK = 2;
	private static final int NOTICE_TICKS = 20;
	/** What a held boat may shift after that, which is nothing that can be seen. */
	private static final double HELD_FAST = 0.05;
	private static final double LIFT = 1;

	/** Where the boat was after the last tick. */
	private Vec3 last;
	/** How far a slowed boat may come now. */
	private double allowance = SLOWED_SLACK;
	/** Where the boat is held, if it is. */
	private @Nullable Vec3 anchor;
	private int ticksHeld;

	BoatTether(AbstractBoat boat) {
		last = boat.position();
	}

	/** Whether the boat is held for good where it is now, and will not run on any more. */
	boolean isFast() {
		return anchor != null && ticksHeld >= NOTICE_TICKS;
	}

	/** To be called every tick, once the boat has moved. */
	void apply(AbstractBoat boat, double factor) {
		if (factor <= 0) {
			hold(boat);
		} else {
			anchor = null;
			if (factor < 1) {
				slow(boat, factor);
			}
		}
		last = boat.position();
	}

	private void slow(AbstractBoat boat, double factor) {
		Vec3 now = boat.position();
		Vec3 moved = now.subtract(last);
		if (!(boat.getControllingPassenger() instanceof ServerPlayer)) {
			// The player who was at the oars may have jumped ahead with it and got out within this tick.
			double share = factor * Math.min(1, TOP_SPEED / Math.max(moved.horizontalDistance(), TOP_SPEED));
			boat.setPos(last.x + moved.x * share, now.y, last.z + moved.z * share);
			return;
		}
		allowance = Math.min(SLOWED_SLACK, allowance + factor * TOP_SPEED);
		if (moved.horizontalDistance() > allowance) {
			putBack(boat, last);
		} else {
			allowance -= moved.horizontalDistance();
		}
	}

	private void hold(AbstractBoat boat) {
		if (anchor == null) {
			anchor = last;
			ticksHeld = 0;
		}
		Vec3 now = boat.position();
		double off = now.subtract(anchor).horizontalDistance();
		if (!(boat.getControllingPassenger() instanceof ServerPlayer)) {
			boat.setDeltaMovement(0, boat.getDeltaMovement().y, 0);
			boat.setPos(anchor.x, now.y, anchor.z);
			return;
		}
		if (off > (ticksHeld < NOTICE_TICKS ? HELD_SLACK : HELD_FAST) || now.y > anchor.y + LIFT) {
			putBack(boat, anchor);
		}
		if (++ticksHeld == NOTICE_TICKS) {
			anchor = boat.position();
		}
	}

	/** As the game does with a vehicle that its rider moved where it cannot go. */
	private static void putBack(AbstractBoat boat, Vec3 place) {
		boat.absSnapTo(place.x, place.y, place.z);
		boat.removeLatestMovementRecording();
		for (Entity passenger : boat.getPassengers()) {
			boat.positionRider(passenger);
		}
		if (boat.getControllingPassenger() instanceof ServerPlayer rower) {
			rower.connection.send(ClientboundMoveVehiclePacket.fromEntity(boat));
		}
	}
}
