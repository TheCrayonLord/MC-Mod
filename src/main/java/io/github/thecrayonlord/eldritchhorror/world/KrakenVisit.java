package io.github.thecrayonlord.eldritchhorror.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * One encounter with the kraken, for a boat or for a swimmer, or what is left of one while its beak is exposed. No other
 * begins near it.
 */
public sealed interface KrakenVisit permits KrakenAttack, SwimmerAttack, KrakenExposed {
	ServerLevel level();

	/** Where the boat or the swimmer is that it is for. */
	Vec3 place();

	/** The body, which has its life in it. */
	KrakenShade shade();

	/** Whether it is for this player, or for the boat that they are in. */
	boolean isFor(ServerPlayer p);

	/** Whether a tentacle has hold of this player as a swimmer. They can get onto nothing then. */
	default boolean holds(ServerPlayer p) {
		return false;
	}

	/** To be called every tick, once everything has moved. */
	void tick();

	/**
	 * To be called every tick while an operator has the game frozen, in place of {@link #tick}. Players go on as ever
	 * then, and so does their air, so nobody is held under water, where no time would pass for them to be freed in.
	 */
	void onFrozen();

	/** Ends it at once, as if its prey had got away. */
	void end();

	boolean isOver();

	/** To be called as a player leaves the game, before they are saved. */
	void onLeave(ServerPlayer p);

	/** To be called as an operator teleports something, before it moves. */
	void onTeleport(Entity entity);

	/** To be called as the server moves a player in any way, before it does. */
	void onMoved(ServerPlayer p);
}
