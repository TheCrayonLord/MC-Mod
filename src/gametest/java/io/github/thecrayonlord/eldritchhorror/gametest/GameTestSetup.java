package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Prepares the game test world. The mod's directors run there during every test, so the next visit
 * and each player's next sighting of the stranger, next night-gaunt, next raid of Deep Ones and next encounter with
 * the kraken are put out of reach: only tests of visits bring a visit near, and they put it back, and only tests
 * of the others bring those near.
 */
public class GameTestSetup implements ModInitializer {
	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			WorldHorror world = WorldHorror.get(server);
			// The test world is kept between runs. A visit left on in it would draw a new wait on being ended.
			world.setVisitActive(false);
			world.setVisitDodgeable(false);
			world.setNightsUntilVisit(Integer.MAX_VALUE);
		});
		Set<UUID> joinedBefore = new HashSet<>();
		ServerPlayConnectionEvents.JOIN.register((connection, sender, server) -> {
			// A player who rejoins should have the countdowns that were saved with them.
			if (joinedBefore.add(connection.getPlayer().getUUID())) {
				StrangerDirector.setTicksUntilNext(connection.getPlayer(), Integer.MAX_VALUE);
				GauntDirector.setTicksUntilNext(connection.getPlayer(), Integer.MAX_VALUE);
				DeepOneDirector.setTicksUntilNext(connection.getPlayer(), Integer.MAX_VALUE);
				KrakenDirector.setTicksUntilNext(connection.getPlayer(), Integer.MAX_VALUE);
				KrakenDirector.setTicksUntilTaken(connection.getPlayer(), Integer.MAX_VALUE);
			}
		});
	}
}
