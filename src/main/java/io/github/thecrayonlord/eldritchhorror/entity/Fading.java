package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.Approach;
import net.minecraft.util.Mth;

/** How clearly something is seen that comes out of the dark and goes back into it, from 0 to 1. */
final class Fading {
	private float now;
	private float before;

	/** To be called every tick, with how many ticks it takes from one end to the other. */
	void tick(boolean seen, int ticks) {
		before = now;
		now = Approach.value(now, seen ? 1 : 0, 1F / ticks);
	}

	float at(float partialTick) {
		return (float) Mth.smoothstep(Mth.lerp(partialTick, before, now));
	}
}
