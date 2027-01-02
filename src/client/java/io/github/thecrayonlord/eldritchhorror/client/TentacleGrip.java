package io.github.thecrayonlord.eldritchhorror.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the end of a tentacle has to lie that holds a boat or a swimmer, in blocks from where the tentacle stands.
 *
 * @param forward how far towards what it holds
 * @param height how high
 * @param aside how far it is turned away from what it holds, in degrees
 */
record TentacleGrip(double forward, double height, double aside) {
	/**
	 * Where it lies on the boat: on the side nearest to it, this far from the boat's middle and this high above the
	 * boat's own place. Any nearer, and its tip would be in the rider.
	 */
	static final double BOAT_SIDE = 0.95;
	static final double BOAT_RIM = 0.8;
	/**
	 * Where it lies on a swimmer: this far to one side of them, and this high above their feet. It would be all that
	 * they saw if it came down in front of them, and would go through their head if it came down behind.
	 */
	static final double BESIDE_SWIMMER = 0.6;
	static final double SWIMMER_WAIST = 0.8;

	/**
	 * @param toSwimmer where the swimmer is from where it stands, or null if it is there for a boat
	 * @param share how much of the way its end has come from the boat to the swimmer, from 0 to 1
	 */
	static TentacleGrip on(Vec3 toBoat, @Nullable Vec3 toSwimmer, double share) {
		TentacleGrip boat = new TentacleGrip(toBoat.horizontalDistance() - BOAT_SIDE, toBoat.y + BOAT_RIM, 0);
		if (toSwimmer == null) {
			return boat;
		}
		double off = toSwimmer.horizontalDistance();
		return new TentacleGrip(Mth.lerp(share, boat.forward, Math.hypot(off, BESIDE_SWIMMER)),
				Mth.lerp(share, boat.height, toSwimmer.y + SWIMMER_WAIST),
				Mth.lerp(share, boat.aside, Math.toDegrees(Math.atan2(BESIDE_SWIMMER, off))));
	}
}
