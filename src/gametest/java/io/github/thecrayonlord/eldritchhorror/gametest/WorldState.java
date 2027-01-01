package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;

/** What the world remembered of the screecher before a test, so that the test can put it back. */
record WorldState(int nightsUntilVisit, Adaptations adaptations, boolean visitActive, boolean lastVisitDodged,
		long lastTickedNight) {
	static WorldState of(WorldHorror world) {
		return new WorldState(world.nightsUntilVisit(), world.adaptations(), world.visitActive(),
				world.lastVisitDodged(), world.lastTickedNight());
	}

	void restore(WorldHorror world) {
		world.setNightsUntilVisit(nightsUntilVisit);
		world.setAdaptations(adaptations);
		world.setVisitActive(visitActive);
		world.setLastVisitDodged(lastVisitDodged);
		world.setLastTickedNight(lastTickedNight);
	}
}
