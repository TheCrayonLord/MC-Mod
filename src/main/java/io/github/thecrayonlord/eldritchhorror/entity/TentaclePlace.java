package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import net.minecraft.world.phys.Vec3;

/** Where a tentacle that holds a swimmer is. What can be struck of it and what is drawn of it both go by this. */
public final class TentaclePlace {
	/** How high above a swimmer's feet it lies on them. */
	public static final double WAIST = 0.8;

	private TentaclePlace() {
	}

	/** Where a tentacle grows that is on this side of the crown. */
	public static Vec3 rim(Vec3 beak, double side) {
		return beak.add(Math.cos(side) * KrakenBody.RIM, 0, Math.sin(side) * KrakenBody.RIM);
	}

	/** Where it passes a swimmer: as far to one side of them as it is when they are at the beak. */
	public static Vec3 beside(Vec3 swimmer, Vec3 rim) {
		Vec3 way = swimmer.subtract(rim).multiply(1, 0, 1);
		return rim.add(way.scale(Math.max(0, 1 - KrakenBody.RIM / Math.max(way.length(), 1e-9))));
	}
}
