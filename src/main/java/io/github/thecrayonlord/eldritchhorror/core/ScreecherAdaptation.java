package io.github.thecrayonlord.eldritchhorror.core;

import java.util.EnumMap;
import java.util.Map;

/** What the screecher gains each time it is driven off. */
public final class ScreecherAdaptation {
	private ScreecherAdaptation() {
	}

	/**
	 * The adaptations for the next visit: one more return, and one more stack of resistance to
	 * the kind of damage that hurt most, unless the stacks are full or nothing hurt it.
	 */
	public static Adaptations afterDriveOff(Adaptations a, Map<DamageKind, Double> damageThisVisit,
			HorrorConfig c) {
		Map<DamageKind, Integer> stacks = new EnumMap<>(DamageKind.class);
		stacks.putAll(a.resistStacks());

		DamageKind worst = null;
		double most = 0;
		for (DamageKind kind : DamageKind.values()) {
			double damage = damageThisVisit.getOrDefault(kind, 0.0);
			if (damage > most) {
				worst = kind;
				most = damage;
			}
		}

		int total = stacks.values().stream().mapToInt(Integer::intValue).sum();
		if (worst != null && total < c.screecher().maxAdaptations()) {
			stacks.merge(worst, 1, Integer::sum);
		}
		return new Adaptations(stacks, a.returns() + 1);
	}
}
