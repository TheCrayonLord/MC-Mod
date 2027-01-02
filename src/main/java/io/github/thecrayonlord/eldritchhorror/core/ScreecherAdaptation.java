package io.github.thecrayonlord.eldritchhorror.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What the screecher gains each time it is driven off. */
public final class ScreecherAdaptation {
	private ScreecherAdaptation() {
	}

	/**
	 * The adaptations for the next visit: one more return, and a resistance to the kind of damage that
	 * hurt most, if anything did. Once there are too many, the oldest go to make room.
	 */
	public static Adaptations afterDriveOff(Adaptations a, Map<DamageKind, Double> damageThisVisit,
			HorrorConfig c) {
		DamageKind worst = null;
		double most = 0;
		for (DamageKind kind : DamageKind.values()) {
			double damage = damageThisVisit.getOrDefault(kind, 0.0);
			if (damage > most) {
				worst = kind;
				most = damage;
			}
		}

		List<DamageKind> resisted = new ArrayList<>(a.resisted());
		if (worst != null) {
			resisted.add(worst);
		}
		int tooMany = Math.max(0, resisted.size() - c.screecher().maxAdaptations());
		return new Adaptations(resisted.subList(tooMany, resisted.size()), a.returns() + 1);
	}
}
