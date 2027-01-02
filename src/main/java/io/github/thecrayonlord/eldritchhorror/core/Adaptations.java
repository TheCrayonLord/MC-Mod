package io.github.thecrayonlord.eldritchhorror.core;

import java.util.Map;

/** What the screecher has gained from being driven off. */
public record Adaptations(Map<DamageKind, Integer> resistStacks, int returns) {
	public Adaptations {
		resistStacks = Map.copyOf(resistStacks);
	}

	public static Adaptations none() {
		return new Adaptations(Map.of(), 0);
	}

	/** The share of damage of this kind that still gets through. */
	public double damageMultiplier(DamageKind kind, HorrorConfig c) {
		return Math.pow(1 - c.screecher().adaptResist(), resistStacks.getOrDefault(kind, 0));
	}

	/** The fraction by which it is faster than on its first visit. */
	public double speedBonus(HorrorConfig c) {
		return Math.min(returns * c.screecher().speedPerReturn(), c.screecher().maxSpeedBonus());
	}
}
