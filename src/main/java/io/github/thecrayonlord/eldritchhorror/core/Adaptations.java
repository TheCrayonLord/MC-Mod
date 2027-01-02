package io.github.thecrayonlord.eldritchhorror.core;

import java.util.Collections;
import java.util.List;

/**
 * What the screecher has gained from being driven off.
 *
 * @param resisted the kinds of damage that it resists, the oldest first. One can be there more than once.
 * @param returns how many times it has been driven off
 */
public record Adaptations(List<DamageKind> resisted, int returns) {
	public Adaptations {
		resisted = List.copyOf(resisted);
	}

	public static Adaptations none() {
		return new Adaptations(List.of(), 0);
	}

	/** How many times over it resists this kind. */
	public int stacks(DamageKind kind) {
		return Collections.frequency(resisted, kind);
	}

	/** The share of damage of this kind that still gets through. */
	public double damageMultiplier(DamageKind kind, HorrorConfig c) {
		return Math.pow(1 - c.screecher().adaptResist(), stacks(kind));
	}

	/** The fraction by which it is faster than on its first visit. */
	public double speedBonus(HorrorConfig c) {
		return Math.min(returns * c.screecher().speedPerReturn(), c.screecher().maxSpeedBonus());
	}
}
