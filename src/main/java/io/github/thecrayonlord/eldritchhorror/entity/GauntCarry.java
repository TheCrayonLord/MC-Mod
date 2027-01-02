package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.GauntFlight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What a night-gaunt keeps track of during one carry, from the snatch until it lets go. */
final class GauntCarry {
	final ServerPlayer player;
	/** Where the player was when it took them. */
	final Vec3 from;
	GauntFlight.Plan plan;
	GauntFlight.Phase phase = GauntFlight.Phase.CLIMB;
	/** How far over the land it has come. */
	double travelled;
	/** How much of that since it was last where it took the player. */
	double outward;
	/** Whether it is on its way back there, having found nowhere to let go. */
	boolean returning;
	/** Whether it ever was. Then it is no longer as choosy as at first. */
	boolean hasTurnedBack;
	/** How much its rider has hurt it. */
	double damage;

	GauntCarry(ServerPlayer player, GauntFlight.Plan plan) {
		this.player = player;
		this.from = player.position();
		this.plan = plan;
	}

	Vec3 heading() {
		return new Vec3(plan.dirX(), 0, plan.dirZ());
	}

	void addDistance(double blocks) {
		travelled += blocks;
		outward += blocks;
	}

	/** Turns the course a quarter of the way round. */
	void turn() {
		setOut(-plan.dirZ(), plan.dirX());
	}

	/** Turns the course back from the world's border, which allowed only this much of a movement. */
	void turnInwards(Vec3 wanted, Vec3 allowed) {
		setOut(allowed.x == wanted.x ? plan.dirX() : -Math.copySign(plan.dirX(), wanted.x),
				allowed.z == wanted.z ? plan.dirZ() : -Math.copySign(plan.dirZ(), wanted.z));
	}

	/** Takes another way than the one back, if it was on that, and flies it as far as it would at first. */
	private void setOut(double dirX, double dirZ) {
		if (returning) {
			arrive();
		}
		plan = new GauntFlight.Plan(dirX, dirZ, plan.distance());
	}

	/** Turns the course towards where it took the player. */
	void headBack(Vec3 way) {
		Vec3 heading = way.normalize();
		plan = new GauntFlight.Plan(heading.x, heading.z, plan.distance());
	}

	/** To be called once it is back: it then flies on, past there. */
	void arrive() {
		returning = false;
		outward = 0;
	}
}
