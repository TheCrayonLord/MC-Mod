package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.GauntFlight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What a night-gaunt keeps track of during one carry, from the snatch until it lets go. */
final class GauntCarry {
	final ServerPlayer player;
	GauntFlight.Plan plan;
	GauntFlight.Phase phase = GauntFlight.Phase.CLIMB;
	/** How far over the land it has come. */
	double travelled;
	/** How much its rider has hurt it. */
	double damage;

	GauntCarry(ServerPlayer player, GauntFlight.Plan plan) {
		this.player = player;
		this.plan = plan;
	}

	Vec3 heading() {
		return new Vec3(plan.dirX(), 0, plan.dirZ());
	}

	/** Turns the course a quarter of the way round. */
	void turn() {
		plan = new GauntFlight.Plan(-plan.dirZ(), plan.dirX(), plan.distance());
	}
}
