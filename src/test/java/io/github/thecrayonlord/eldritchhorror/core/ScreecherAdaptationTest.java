package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ScreecherAdaptationTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static Adaptations driveOff(Adaptations a, Map<DamageKind, Double> damage) {
		return ScreecherAdaptation.afterDriveOff(a, damage, CONFIG);
	}

	private static Adaptations driveOffBy(Adaptations a, DamageKind... kinds) {
		for (DamageKind kind : kinds) {
			a = driveOff(a, Map.of(kind, 10.0));
		}
		return a;
	}

	@Test
	void aDriveOffAddsResistanceToTheMostDamagingKind() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.MELEE, 100.0, DamageKind.FIRE, 50.0));
		assertEquals(List.of(DamageKind.MELEE), a.resisted());
		assertEquals(1, a.returns());
	}

	@Test
	void tiesGoToTheFirstKind() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.MAGIC, 50.0, DamageKind.PROJECTILE, 50.0));
		assertEquals(List.of(DamageKind.PROJECTILE), a.resisted());
	}

	@Test
	void noDamageCountsAsAReturnWithoutResistance() {
		Adaptations a = driveOff(Adaptations.none(), Map.of(DamageKind.FIRE, 0.0));
		assertEquals(List.of(), a.resisted());
		assertEquals(1, a.returns());
	}

	@Test
	void eachStackMultipliesTheDamage() {
		Adaptations a = driveOffBy(Adaptations.none(), DamageKind.MELEE, DamageKind.MELEE);
		assertEquals(2, a.stacks(DamageKind.MELEE));
		assertEquals(0, a.stacks(DamageKind.FIRE));
		assertEquals(0.25, a.damageMultiplier(DamageKind.MELEE, CONFIG));
		assertEquals(1.0, a.damageMultiplier(DamageKind.FIRE, CONFIG));
	}

	@Test
	void aSixthPushesOutTheOldest() {
		Adaptations a = driveOffBy(Adaptations.none(), DamageKind.MAGIC, DamageKind.MELEE, DamageKind.FIRE,
				DamageKind.EXPLOSION, DamageKind.PROJECTILE);
		assertEquals(List.of(DamageKind.MAGIC, DamageKind.MELEE, DamageKind.FIRE, DamageKind.EXPLOSION,
				DamageKind.PROJECTILE), a.resisted());
		a = driveOffBy(a, DamageKind.OTHER);
		assertEquals(List.of(DamageKind.MELEE, DamageKind.FIRE, DamageKind.EXPLOSION, DamageKind.PROJECTILE,
				DamageKind.OTHER), a.resisted());
		assertEquals(6, a.returns());
	}

	@Test
	void fiveDriveOffsByAnotherKindUndoFiveByTheFirst() {
		Adaptations a = driveOffBy(Adaptations.none(), Collections.nCopies(5, DamageKind.MELEE).toArray(DamageKind[]::new));
		assertEquals(Math.pow(0.5, 5), a.damageMultiplier(DamageKind.MELEE, CONFIG));
		a = driveOffBy(a, Collections.nCopies(5, DamageKind.FIRE).toArray(DamageKind[]::new));
		assertEquals(1.0, a.damageMultiplier(DamageKind.MELEE, CONFIG));
		assertEquals(Math.pow(0.5, 5), a.damageMultiplier(DamageKind.FIRE, CONFIG));
	}

	@Test
	void aLoweredLimitKeepsTheNewest() {
		Adaptations a = driveOffBy(Adaptations.none(), DamageKind.MAGIC, DamageKind.MELEE, DamageKind.FIRE,
				DamageKind.EXPLOSION, DamageKind.PROJECTILE);
		HorrorConfig two = TestConfigs.with("screecherMaxAdaptations", 2);
		assertEquals(List.of(DamageKind.PROJECTILE, DamageKind.MELEE),
				ScreecherAdaptation.afterDriveOff(a, Map.of(DamageKind.MELEE, 1.0), two).resisted());
	}

	@Test
	void onlyTheNewestWithinTheLimitCount() {
		Adaptations a = new Adaptations(List.of(DamageKind.MAGIC, DamageKind.MELEE, DamageKind.FIRE), 7);
		assertEquals(new Adaptations(List.of(DamageKind.MELEE, DamageKind.FIRE), 7),
				a.limited(TestConfigs.with("screecherMaxAdaptations", 2)));
		assertEquals(a, a.limited(TestConfigs.with("screecherMaxAdaptations", 3)));
		assertEquals(new Adaptations(List.of(), 7), a.limited(TestConfigs.with("screecherMaxAdaptations", 0)));
	}

	@Test
	void aLimitOfZeroKeepsNone() {
		Adaptations a = ScreecherAdaptation.afterDriveOff(new Adaptations(List.of(DamageKind.FIRE), 1),
				Map.of(DamageKind.MELEE, 1.0), TestConfigs.with("screecherMaxAdaptations", 0));
		assertEquals(new Adaptations(List.of(), 2), a);
	}

	@Test
	void speedBonusGrowsPerReturnUpToTheCap() {
		assertEquals(0.0, Adaptations.none().speedBonus(CONFIG));
		assertEquals(0.1, new Adaptations(List.of(), 2).speedBonus(CONFIG));
		assertEquals(0.3, new Adaptations(List.of(), 10).speedBonus(CONFIG));
	}

	@Test
	void adaptationsCannotBeChanged() {
		List<DamageKind> kinds = new ArrayList<>(List.of(DamageKind.MELEE));
		Adaptations a = new Adaptations(kinds, 1);
		kinds.add(DamageKind.FIRE);
		assertEquals(List.of(DamageKind.MELEE), a.resisted());
		assertThrows(UnsupportedOperationException.class, () -> a.resisted().clear());
	}
}
