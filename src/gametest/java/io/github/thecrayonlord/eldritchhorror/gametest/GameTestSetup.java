package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/**
 * Prepares the game test world. The mod's director runs there during every test, so the next visit
 * is put out of reach: only tests of visits bring it near, and they put it back.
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
	}
}
