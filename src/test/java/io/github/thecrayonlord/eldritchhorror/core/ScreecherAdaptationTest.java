package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScreecherAdaptationTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static Adaptations driveOff(Adaptations a, Map<DamageKind, Double> damage) {
		return ScreecherAdaptation.afterDriveOff(a, damage, CONFIG);
	}

	@Test
	void aDriveOffAddsResistanceToTheMostDamagingKind() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.MELEE, 100.0, DamageKind.FIRE, 50.0));
		assertEquals(Map.of(DamageKind.MELEE, 1), a.resistStacks());
		assertEquals(1, a.returns());
	}

	@Test
	void tiesGoToTheFirstKind() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.MAGIC, 50.0, DamageKind.PROJECTILE, 50.0));
		assertEquals(Map.of(DamageKind.PROJECTILE, 1), a.resistStacks());
	}

	@Test
	void noDamageCountsAsAReturnWithoutResistance() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.FIRE, 0.0));
		assertEquals(Map.of(), a.resistStacks());
		assertEquals(1, a.returns());
	}

	@Test
	void eachStackMultipliesTheDamage() {
		Adaptations a = driveOff(driveOff(Adaptations.none(), Map.of(DamageKind.MELEE, 1.0)),
				Map.of(DamageKind.MELEE, 1.0));
		assertEquals(0.25, a.damageMultiplier(DamageKind.MELEE, CONFIG));
		assertEquals(1.0, a.damageMultiplier(DamageKind.FIRE, CONFIG));
	}

	@Test
	void stacksStopAtTheCapAcrossAllKinds() {
		Adaptations a = Adaptations.none();
		for (DamageKind kind : DamageKind.values()) {
			a = driveOff(a, Map.of(kind, 10.0));
		}
		assertEquals(4, a.resistStacks().values().stream().mapToInt(Integer::intValue).sum());
		assertEquals(6, a.returns());
	}

	@Test
	void speedBonusGrowsPerReturnUpToTheCap() {
		assertEquals(0.0, Adaptations.none().speedBonus(CONFIG));
		assertEquals(0.1, new Adaptations(Map.of(), 2).speedBonus(CONFIG));
		assertEquals(0.3, new Adaptations(Map.of(), 10).speedBonus(CONFIG));
	}

	@Test
	void adaptationsCannotBeChanged() {
		Map<DamageKind, Integer> stacks = new HashMap<>(Map.of(DamageKind.MELEE, 1));
		Adaptations a = new Adaptations(stacks, 1);
		stacks.put(DamageKind.FIRE, 1);
		assertEquals(Map.of(DamageKind.MELEE, 1), a.resistStacks());
		assertThrows(UnsupportedOperationException.class, () -> a.resistStacks().clear());
	}
}
