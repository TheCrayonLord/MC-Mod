package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenVisit;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tests of killing the kraken, on the same pools as for the rest of it. */
public class KrakenKillGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger(KrakenKillGameTest.class);
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig DEFAULTS = EldritchHorror.config();
	private static final int DEEP = 21;
	/** How high the beak is in this pool, from the place that the player stands in at first. */
	private static final double BEAK_HIGH = SURFACE - DEEP + 2 + KrakenBody.BELOW;
	private static final int WINDOW = DEFAULTS.krakenFight().exposedSeconds() * TICKS_PER_SECOND;

	static int health(KrakenScene sea) {
		return KrakenDirector.health(sea.player).orElseThrow(() -> sea.helper.assertionException("there should be one")).left();
	}

	private static KrakenShadowEntity body(KrakenScene sea) {
		return sea.shadows().getFirst();
	}

	static boolean strike(KrakenScene sea, ServerPlayer by, float damage) {
		return body(sea).hurtServer(sea.level, by.damageSources().playerAttack(by), damage);
	}

	static void breatheWater(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100_000));
	}

	/** Has the tentacles that are up be cut. */
	static void cutAll(KrakenScene sea) {
		sea.tentacles().forEach(tentacle -> KrakenGameTest.cut(sea, tentacle));
		sea.tick();
	}

	/* What can be hurt, and when */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsBeakCanBeHurtFromTheMomentTheTentaclesRise(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			sea.rise(DEFAULTS);
			for (int i = 0; i < DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1; i++) {
				sea.tick();
				helper.assertFalse(strike(sea, sea.player, 5) || body(sea).isPickable() || body(sea).isAttackable(),
						"nothing should tell after " + i + " ticks of the warning");
			}
			helper.assertValueEqual(health(sea), DEFAULTS.krakenFight().health(), "health after the warning");
			sea.pass(1);
			helper.assertValueEqual(sea.tentacles().size(), DEFAULTS.kraken().tentacles(), "tentacles that rise");
			helper.assertTrue(body(sea).isPickable() && body(sea).canBeHitByProjectile(), "now it can be aimed at");
			helper.assertTrue(strike(sea, sea.player, 40), "now a blow should tell");
			helper.assertValueEqual(health(sea), DEFAULTS.krakenFight().health() - 6, "health after a guarded blow");
			helper.assertValueEqual(body(sea).hurts(), 1, "how often it was seen to flinch");

			var sources = sea.level.damageSources();
			for (var source : List.of(sources.fall(), sources.drown(), sources.lightningBolt(), sources.genericKill(),
					sources.explosion(null, null), sources.mobAttack(sea.tentacles().getFirst()))) {
				helper.assertFalse(body(sea).hurtServer(sea.level, source, 50), "it should not be hurt by " + source);
			}
			sea.pass(10);
			Arrow arrow = new Arrow(sea.level, sea.player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			helper.assertTrue(body(sea).hurtServer(sea.level, sources.arrow(arrow, sea.player), 20), "an arrow should tell");
			helper.assertValueEqual(health(sea), DEFAULTS.krakenFight().health() - 9, "health after the arrow");
		});
	}

	/** A box round the beak as it is drawn, turned as that is, and for clients as well. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void whatCanBeHitIsRoundItsBeak(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.pull(DEFAULTS);
			assertBox(sea, 0.6, 1.8);
			KrakenDirector.end(sea.player);
			sea.stop(sea.client);
			sea.pass(60);
			breatheWater(sea.player);
			sea.dive(sea.player, 0, SURFACE - DEEP + 1, 0);
			helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "it should come for a diver");
			sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND + 1);
			assertBox(sea, 1.8, 0.6);
		});
	}

	private static void assertBox(KrakenScene sea, double below, double above) {
		Vec3 at = body(sea).position();
		AABB box = new AABB(at.x - 1.3, at.y - below, at.z - 1.3, at.x + 1.3, at.y + above, at.z + 1.3);
		AABB is = body(sea).getBoundingBox();
		sea.helper.assertTrue(is.getMinPosition().closerThan(box.getMinPosition(), 1e-6)
				&& is.getMaxPosition().closerThan(box.getMaxPosition(), 1e-6), "it is " + is + " and not " + box);
	}

	/* While it is guarded */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itBitesWhoeverComesNearUntilItIsExposed(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer near = diver(sea, 0, BEAK_HIGH + 3, 0);
			ServerPlayer striker = diver(sea, 0, BEAK_HIGH - 1, 3.4);
			ServerPlayer aside = diver(sea, -3.4, BEAK_HIGH - 1, 0);
			sea.riseToTheSurface(DEFAULTS);
			sea.pass(10);
			helper.assertTrue(near.getHealth() == 20 && striker.getHealth() == 20, "not before the time");
			for (int i = 0; i < 2 * TICKS_PER_SECOND; i++) {
				if (i % 13 == 0) {
					helper.assertTrue(sea.aimAndStrike(striker, body(sea)), "they should find it where they aim");
				}
				sea.tick();
			}
			helper.assertTrue(near.getHealth() < 14, "one who comes near should be bitten twice, not to " + near.getHealth());
			helper.assertTrue(striker.getHealth() < 20, "so should one who strikes it by hand from as far as they can");
			helper.assertValueEqual(aside.getHealth(), 20F, "health of one who keeps off and does nothing");
			helper.assertValueEqual(sea.player.getHealth(), 20F, "health of the one in the boat");
			helper.assertTrue(body(sea).hurts() > 0, "the blows should tell");

			cutAll(sea);
			near.setHealth(20);
			striker.setHealth(20);
			for (int i = 0; i < WINDOW - 5; i++) {
				sea.aimAndStrike(striker, body(sea));
				sea.tick();
			}
			helper.assertValueEqual(near.getHealth() + striker.getHealth(), 40F, "health while it is exposed");
		});
	}

	/** In shallow water it lies right below the boat. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void bitesARiderOnlyOnceTheyHaveStruckIt(GameTestHelper helper) {
		KrakenScene.run(helper, 9, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer friend = sea.scene.join(sea.scene.start, 1);
			sea.board(friend, boat);
			sea.riseToTheSurface(StrangerScene.configWith("{\"krakenMinDepth\": 6, \"krakenBiteReach\": 4, \"krakenCrushSeconds\": 120}"));
			sea.pass(3 * TICKS_PER_SECOND);
			helper.assertValueEqual(sea.player.getHealth() + friend.getHealth(), 40F, "health of riders who leave it alone");
			strike(sea, sea.player, 5);
			sea.pass(3 * TICKS_PER_SECOND);
			helper.assertTrue(sea.player.getHealth() < 20, "one who struck it should be bitten");
			helper.assertValueEqual(friend.getHealth(), 20F, "health of the one beside them");
		});
	}

	private static ServerPlayer diver(KrakenScene sea, double x, double y, double z) {
		ServerPlayer diver = sea.scene.join(sea.scene.start, 1);
		sea.dive(diver, x, y, z);
		breatheWater(diver);
		return diver;
	}

	/* Exposed */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void liesExposedForATimeOnceAllIsCut(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(DEFAULTS);
			sea.pass(30);
			sea.tentacles().stream().skip(1).forEach(tentacle -> KrakenGameTest.cut(sea, tentacle));
			sea.tick();
			strike(sea, sea.player, 40);
			helper.assertValueEqual(health(sea), DEFAULTS.krakenFight().health() - 6, "health with one tentacle left");
			cutAll(sea);
			helper.assertTrue(KrakenDirector.graceLeft(sea.player) > 0, "the grace should begin at once");
			assertExposedFor(sea, WINDOW);
			helper.assertFalse(boat.isRemoved(), "the boat should be there");
			sea.assertNothingLeft("after that");
		});
	}

	private static void assertExposedFor(KrakenScene sea, int ticks) {
		GameTestHelper helper = sea.helper;
		helper.assertTrue(body(sea).isExposed() && body(sea).opens() == 1, "it should be seen to be exposed");
		int before = health(sea);
		ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
		strike(sea, other, 40);
		helper.assertValueEqual(health(sea), before - 40, "health after a blow that counts in full");
		Vec3 at = body(sea).position();
		sea.pass(ticks - 1);
		helper.assertTrue(body(sea).isStrikable(), "it should still lie there");
		helper.assertTrue(body(sea).position().closerThan(at, 0.01), "where it was");
		sea.pass(2);
		helper.assertFalse(body(sea).isStrikable(), "then it should sink");
		helper.assertTrue(KrakenDirector.visits(sea.level).isEmpty(), "and be over");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void liesExposedOnceASwimmerIsCutFree(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(DEFAULTS);
			cutAll(sea);
			helper.assertValueEqual(grab.state().end(), End.CUT, "how it ended");
			helper.assertTrue(KrakenDirector.graceLeft(sea.player) > 0, "the grace should begin at once");
			assertExposedFor(sea, WINDOW);
			sea.stop(sea.client);
			sea.pass(60);

			// With the setting at 0 it goes as it did before there was this.
			sea.pull(StrangerScene.configWith("{\"krakenExposedSeconds\": 0}"));
			cutAll(sea);
			helper.assertTrue(KrakenDirector.visits(sea.level).isEmpty(), "it should be over at once");
			helper.assertFalse(body(sea).isExposed(), "and not be exposed");
			helper.assertFalse(body(sea).isStrikable() || strike(sea, sea.player, 5), "nor be there to be struck");
			sea.assertNothingLeft("without that time");
		});
	}

	/** The boat is crushed, and then the one who jumped out of it is cut free. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void liesExposedOnceTheLastWhoJumpedIsCutFree(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(StrangerScene.configWith("{\"krakenBiteDamage\": 1}"));
			sea.pass(20);
			breatheWater(sea.player);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.5, 0);
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			helper.assertValueEqual(sea.attack().swimmers().size(), 1, "those who are held");
			KrakenTentacleEntity holding = sea.tentacles().stream().filter(KrakenTentacleEntity::isForSwimmer).findFirst()
					.orElseThrow();
			sea.pass(30);
			int before = health(sea);
			strike(sea, sea.player, 40);
			helper.assertValueEqual(health(sea), before - 6, "health while it holds on");
			KrakenGameTest.cut(sea, holding);
			sea.tick();
			assertExposedFor(sea, WINDOW);
		});
	}

	/** The boat is crushed already, and then the last one whom it held is lost to it in another way than by being cut free. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void cannotBeStruckOnceTheLastWhoJumpedIsGone(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			HorrorConfig c = StrangerScene.configWith("{\"krakenBiteDamage\": 1, \"krakenGraceSeconds\": 0}");
			HorrorConfig notExposed = StrangerScene.configWith("{\"krakenBiteDamage\": 1, \"krakenGraceSeconds\": 0, \"krakenExposedSeconds\": 0}");
			Map<String, Runnable> ends = new LinkedHashMap<>();
			ends.put("carried off", () -> sea.player.teleportTo(sea.scene.start.x, sea.scene.start.y + 30, sea.scene.start.z));
			ends.put("the game is frozen", () -> KrakenDirector.visits(sea.level).forEach(KrakenVisit::onFrozen));
			ends.put("cut free", () -> KrakenGameTest.cut(sea, sea.tentacles().stream()
					.filter(KrakenTentacleEntity::isForSwimmer).findFirst().orElseThrow()));
			ends.put("eaten", () -> sea.player.kill(sea.level));
			ends.forEach((how, end) -> {
				AbstractBoat boat = sea.boatWithPlayer();
				sea.riseToTheSurface(how.equals("cut free") ? notExposed : c);
				sea.pass(20);
				breatheWater(sea.player);
				sea.player.stopRiding();
				sea.swim(sea.player, 1.5, 0);
				helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
				helper.assertValueEqual(sea.attack().swimmers().size(), 1, "those who are held");
				end.run();
				sea.tick();
				helper.assertTrue(KrakenDirector.visits(sea.level).isEmpty(), "it should be over once they are " + how);
				helper.assertFalse(body(sea).isStrikable(), "and its beak not be there to strike once they are " + how);
				sea.pass(200);
			});
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leavesNothingBehindHoweverThatEnds(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			for (Runnable end : List.<Runnable>of(() -> KrakenDirector.end(other),
					() -> KrakenGameTest.inPeaceful(sea, sea::tick), () -> TestPlayers.leave(sea.player))) {
				AbstractBoat boat = sea.boatWithPlayer();
				sea.riseToTheSurface(DEFAULTS);
				cutAll(sea);
				end.run();
				sea.assertNothingLeft("with its beak exposed");
				helper.assertValueEqual(KrakenGameTest.items(sea, ModItems.KRAKEN_BEAK), 0, "beaks");
				boat.discard();
			}
		});
	}

	/* Its death */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void killingItWhileItHoldsABoatFreesThatAndLeavesItsRemains(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer diver = diver(sea, 7, -3, 7);
			sea.riseToTheSurface(DEFAULTS);
			sea.pass(6 * TICKS_PER_SECOND);
			Vec3 beak = body(sea).position();
			helper.assertTrue(strike(sea, diver, 10 * DEFAULTS.krakenFight().health()), "the last blow");
			sea.tick();
			helper.assertTrue(KrakenDirector.visits(sea.level).isEmpty(), "it should be over");
			helper.assertTrue(body(sea).isDying() && !body(sea).isStrikable(), "it should be seen to die");
			helper.assertTrue(sea.tentacles().stream().noneMatch(KrakenTentacleEntity::isPickable), "its arms should sink");
			helper.assertFalse(boat.isRemoved(), "the boat should be free");
			helper.assertTrue(sea.player.getVehicle() == boat, "and its rider in it");
			sea.tick();
			helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what their client was told last");

			assertRemains(sea, beak);
			for (ServerPlayer there : List.of(sea.player, diver)) {
				helper.assertTrue(isHonoured(there), "they should have the advancement");
				helper.assertValueEqual(KrakenDirector.quietLeft(there), 5 * 24000L, "ticks of quiet");
			}
			double high = body(sea).getY();
			sea.pass(60);
			helper.assertTrue(body(sea).getY() < high - 2, "it should go down");
			sea.pass(40);
			helper.assertValueEqual(sea.shadows().size() + sea.tentacles().size(), 0, "what is left of it");
		});
	}

	/** What the game drops leaps up first, and then plunges for many blocks and is a minute or more in coming back. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsRemainsStayAtTheSurface(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer diver = diver(sea, 7, -3, 7);
			sea.riseToTheSurface(DEFAULTS);
			sea.pass(6 * TICKS_PER_SECOND);
			helper.assertTrue(strike(sea, diver, 10 * DEFAULTS.krakenFight().health()), "the last blow");
			sea.tick();
			// Nobody is there to pick them up.
			sea.player.stopRiding();
			sea.player.setPos(sea.player.position().add(0, 40, 0));
			List<Entity> remains = new ArrayList<>(sea.entities(ItemEntity.class));
			remains.addAll(sea.entities(ExperienceOrb.class));
			helper.assertTrue(remains.size() >= 4, "things: " + remains.size());
			for (int i = 0; i < 10 * TICKS_PER_SECOND; i++) {
				for (Entity left : remains) {
					sea.level.tickNonPassenger(left);
					double under = sea.scene.start.y - left.getY();
					// Some come to lie on the boat.
					helper.assertTrue(left.isRemoved() || under < 1.5 && under > -1, left + " is " + under + " under the surface");
				}
			}
		});
	}

	private static void assertRemains(KrakenScene sea, Vec3 beak) {
		GameTestHelper helper = sea.helper;
		helper.assertValueEqual(KrakenGameTest.items(sea, ModItems.KRAKEN_BEAK), 1, "beaks");
		int ink = KrakenGameTest.items(sea, ModItems.KRAKEN_INK);
		helper.assertTrue(ink >= 2 && ink <= 4, ink + " ink");
		int tendons = KrakenGameTest.items(sea, ModItems.KRAKEN_TENDON);
		helper.assertTrue(tendons >= 4 && tendons <= 8, tendons + " tendons");
		for (ItemEntity item : sea.entities(ItemEntity.class)) {
			double y = item.getY() - sea.scene.start.y;
			helper.assertTrue(item.position().subtract(beak).horizontalDistance() < 1 && y > SURFACE && y < 0,
					"they should be at the surface above it, not at " + item.position());
		}
		// One in a boat above it has some at once.
		helper.assertValueEqual(sea.player.totalExperience + sea.entities(ExperienceOrb.class).stream()
				.mapToInt(orb -> orb.getValue()).sum(), DEFAULTS.krakenFight().killExperience(), "experience");
	}

	private static boolean isHonoured(ServerPlayer p) {
		var kill = p.level().getServer().getAdvancements().get(EldritchHorror.id("kill_kraken"));
		return p.getAdvancements().getOrStartProgress(kill).isDone();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void killingItFreesASwimmer(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(DEFAULTS);
			sea.pass(20);
			strike(sea, sea.player, 10 * DEFAULTS.krakenFight().health());
			sea.tick();
			helper.assertTrue(grab.isOver(), "they should be free");
			float health = sea.player.getHealth();
			sea.pass(1);
			helper.assertFalse(sea.client.hold.holds(), "their client should be told");
			sea.pass(100);
			helper.assertTrue(sea.player.getHealth() >= health, "it should bite no more");
			helper.assertTrue(isHonoured(sea.player), "they should have the advancement");
			sea.assertNothingLeft("once it is dead");
		});
	}

	/** Only those who were near it are left alone, also after they died, and only for as long as it says. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noneComesForThoseWhoWereThereForSomeDays(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			HorrorConfig near = StrangerScene.configWith("{\"krakenKillRadius\": 30, \"krakenGraceSeconds\": 0}");
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer away = sea.scene.join(sea.scene.start.add(0, 0, 32), 1);
			sea.riseToTheSurface(near);
			cutAll(sea);
			strike(sea, sea.player, DEFAULTS.krakenFight().health());
			sea.tick();
			helper.assertValueEqual(KrakenDirector.quietLeft(away), 0L, "quiet for one who was far off");
			helper.assertFalse(isHonoured(away), "nor should they be honoured");

			assertRuns(sea, sea.player, false, "after the kill");
			sea.player.stopRiding();
			sea.board(away, boat);
			assertRuns(sea, away, true, "for the other");
			away.stopRiding();
			sea.board(sea.player, boat);
			ServerLevelData data = (ServerLevelData) sea.level.getLevelData();
			long now = data.getGameTime();
			try {
				data.setGameTime(now + 5 * 24000L - 1);
				assertRuns(sea, sea.player, false, "to the last tick of it");
				String status = CommandGameTest.statusOfKraken(helper, sea.player.getPlainTextName());
				helper.assertTrue(status.contains("no kraken for 1 more days"), "status: " + status);
				data.setGameTime(now + 5 * 24000L);
				assertRuns(sea, sea.player, true, "once it is over");
			} finally {
				data.setGameTime(now);
			}
		});
	}

	private static void assertRuns(KrakenScene sea, ServerPlayer p, boolean runs, String when) {
		KrakenDirector.setTicksUntilNext(p, 1000);
		KrakenDirector.tick(p);
		sea.helper.assertValueEqual(KrakenDirector.ticksUntilNext(p), runs ? 999 : 1000, "ticks left " + when);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theCommandTellsItsHealth(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			String name = sea.player.getPlainTextName();
			Supplier<String> ask = () -> CommandGameTest.runForText(helper, "eldritch kraken health " + name);
			helper.assertValueEqual(ask.get(), "There is no kraken near " + name, "reply without one");
			sea.boatWithPlayer();
			sea.riseToTheSurface(DEFAULTS);
			strike(sea, sea.player, 30);
			int full = DEFAULTS.krakenFight().health();
			helper.assertValueEqual(ask.get(), "The kraken near " + name + " has " + (full - 4) + " of " + full + " health",
					"reply with one that lost 4.5");
			sea.pass(10);
			cutAll(sea);
			strike(sea, sea.player, 30);
			helper.assertValueEqual(ask.get(), "The kraken near " + name + " has " + (full - 34) + " of " + full + " health",
					"reply while it is exposed");
			KrakenDirector.end(sea.player);
			sea.pass(40);
			helper.assertValueEqual(KrakenGameTest.items(sea, ModItems.KRAKEN_BEAK), 0, "beaks of one that was sent away");
			helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "another should come");
			int owed = (int) (34.5 * DEFAULTS.kraken().woundKeepShare());
			helper.assertValueEqual(health(sea), full - owed, "health of the next, which has some of these wounds");
		});
	}

	/* How tough it is, with the real time that a weapon takes to be ready again */

	/** So much of its full damage counts as full, as the game's own reckoning falls short of it by a hair. */
	private static final float FULL_CHARGE = 0.99F;

	/** At the first moment at which the game gives a blow its full damage, which no player can do better than. */
	private static boolean strikesAtFullCharge(KrakenScene sea, ServerPlayer p, Entity target) {
		return sea.aimAndStrike(p, target, p.getAttackStrengthScale(0.5F) >= FULL_CHARGE);
	}

	/** The game gives a blow a fifth of its damage at least, and there is no limit to how fast a program clicks. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void clickingFasterDoesNotHurtItMore(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (ItemStack sword : List.of(new ItemStack(Items.IRON_SWORD),
					enchanted(sea, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5))) {
				sea.pull(StrangerScene.configWith("""
						{"krakenExposedSeconds": 120, "krakenHealth": 5000, "krakenGraceSeconds": 0, "krakenBiteDamage": 1}"""));
				breatheWater(sea.player);
				sea.pass(60);
				cutAll(sea);
				sea.player.setItemInHand(InteractionHand.MAIN_HAND, sword);
				sea.pass(20);
				int full = lostIn(sea, () -> sea.player.getAttackStrengthScale(0.5F) >= FULL_CHARGE);
				for (int each : new int[] {1, 2, 3, 5, 7, 9, 10}) {
					sea.pass(20);
					int[] ticks = {0};
					int lost = lostIn(sea, () -> ticks[0]++ % each == 0);
					LOGGER.info("Kraken lost {} to a blow every {} ticks, and {} to full ones, of {}", lost, each, full, sword);
					helper.assertTrue(lost > 0 && lost <= full, lost + " lost to a blow every " + each + " ticks, not " + full);
				}
				KrakenDirector.end(sea.player);
				sea.stop(sea.client);
				sea.pass(60);
			}
		});
	}

	/** What it loses in ten seconds to one who strikes at each of these times. */
	private static int lostIn(KrakenScene sea, BooleanSupplier strikes) {
		int before = health(sea);
		for (int i = 0; i < 10 * TICKS_PER_SECOND; i++) {
			sea.helper.assertTrue(sea.aimAndStrike(sea.player, body(sea), strikes.getAsBoolean()), "they should find it");
			sea.tick();
		}
		return before - health(sea);
	}

	/** As with anything that lives: of two blows within half a second, only what the greater one is greater by. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void onlyTheGreatestOfAPlayersBlowsInHalfASecondCounts(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			int full = DEFAULTS.krakenFight().health();
			helper.assertTrue(strike(sea, sea.player, 10), "the first should tell");
			helper.assertFalse(strike(sea, sea.player, 10), "the same again should not");
			helper.assertTrue(strike(sea, other, 10), "one of another player should");
			helper.assertValueEqual(health(sea), full - 20, "health after one blow of each");
			helper.assertValueEqual(body(sea).hurts(), 2, "how often it was seen to flinch");
			sea.pass(9);
			helper.assertTrue(strike(sea, sea.player, 14), "a greater one should tell");
			helper.assertValueEqual(health(sea), full - 24, "health after that");
			Arrow arrow = new Arrow(sea.level, other, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			helper.assertFalse(body(sea).hurtServer(sea.level, sea.level.damageSources().arrow(arrow, other), 8),
					"nor should what they shoot, so soon after");
			sea.pass(1);
			helper.assertTrue(strike(sea, sea.player, 10), "once half a second is over it should tell again");
			helper.assertValueEqual(health(sea), full - 34, "health in the end");
		});
	}

	private static ItemStack enchanted(KrakenScene sea, Item item, ResourceKey<Enchantment> enchantment, int level) {
		ItemStack stack = new ItemStack(item);
		stack.enchant(sea.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), level);
		return stack;
	}

	record Kit(String name, ItemStack weapon, List<ItemStack> armour) {
		private void give(ServerPlayer p) {
			p.setItemInHand(InteractionHand.MAIN_HAND, weapon.copy());
			List<EquipmentSlot> slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
			for (int i = 0; i < armour.size(); i++) {
				p.setItemSlot(slots.get(i), armour.get(i).copy());
			}
			breatheWater(p);
		}
	}

	static List<ItemStack> iron() {
		return List.of(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
				new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS));
	}

	static List<ItemStack> netherite(KrakenScene sea, int protection) {
		return List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS)
				.stream().map(item -> protection == 0 ? new ItemStack(item)
						: enchanted(sea, item, Enchantments.PROTECTION, protection)).toList();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void howLongEachWeaponTakes(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (Kit kit : List.of(new Kit("iron sword", new ItemStack(Items.IRON_SWORD), List.of()),
					new Kit("diamond sword", new ItemStack(Items.DIAMOND_SWORD), List.of()),
					new Kit("Sharpness V netherite sword", enchanted(sea, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5), List.of()),
					new Kit("Impaling V trident, in the hand", enchanted(sea, Items.TRIDENT, Enchantments.IMPALING, 5), List.of()))) {
				int[] seconds = new int[2];
				for (boolean exposed : new boolean[] {true, false}) {
					SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
							{"krakenSwimTentacleHealth": 100, "krakenBiteDamage": 1, "krakenBiteSeconds": 10,
							"krakenExposedSeconds": 120, "krakenGraceSeconds": 0, "krakenKillQuietDays": 0}"""));
					kit.give(sea.player);
					sea.pass(60);
					if (exposed) {
						cutAll(sea);
						helper.assertTrue(grab.isOver(), "they should be free");
					}
					int ticks = 0;
					while (!sea.shadows().isEmpty() && !body(sea).isDying()) {
						sea.player.setHealth(20);
						helper.assertTrue(strikesAtFullCharge(sea, sea.player, body(sea)), "they should find it where they aim");
						sea.tick();
						ticks++;
					}
					seconds[exposed ? 0 : 1] = ticks;
					sea.stop(sea.client);
					sea.pass(200);
					sea.entities(ItemEntity.class).forEach(ItemEntity::discard);
				}
				LOGGER.info("Kraken killed with {}: {} s exposed, {} s guarded", kit.name, seconds[0] / 20.0, seconds[1] / 20.0);
			}
		});
	}

	/**
	 * @param left what health the kraken had left, 0 if it was killed
	 * @param guarded what it lost before the tentacle was cut
	 */
	record Hunt(int left, int guarded, double seconds, float health) {
	}

	/**
	 * Has it take the first of them, who strikes its beak from there until they have no more than this much health, then cuts the
	 * tentacle and strikes on. The others begin as soon as it pulls, and swim to where they can just reach it.
	 */
	private static Hunt hunt(KrakenScene sea, Kit kit, int hunters, float bearsUntil, int mostSeconds) {
		List<ServerPlayer> all = new ArrayList<>();
		for (int i = 0; i < hunters; i++) {
			all.add(armed(sea, kit, 12 + i));
		}
		Hunt hunt = hunt(sea, kit, all, bearsUntil, mostSeconds);
		all.forEach(TestPlayers::leave);
		return hunt;
	}

	/** One who stands on land, this far from the middle of the sea. */
	static ServerPlayer armed(KrakenScene sea, Kit kit, int off) {
		ServerPlayer p = sea.scene.join(sea.scene.start.add(0, 0, off), 1);
		kit.give(p);
		return p;
	}

	static Hunt hunt(KrakenScene sea, Kit kit, List<ServerPlayer> all, float bearsUntil, int mostSeconds) {
		ServerPlayer first = all.getFirst();
		sea.swim(first, 0, 0);
		sea.helper.assertTrue(KrakenDirector.rise(first, DEFAULTS), "it should come");
		KrakenScene.Swimmer client = sea.swimBy(first, Vec3.ZERO, true, 0);
		SwimmerAttack grab = sea.grab();
		sea.helper.assertTrue(sea.passUntil(20, () -> grab.state().ticksAtBeak() > 0), "it should pull them to its beak");
		KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
		for (int i = 1; i < all.size(); i++) {
			double angle = Math.atan2(tentacle.getZ() - first.getZ(), tentacle.getX() - first.getX()) + Math.PI;
			sea.dive(all.get(i), 2.2 * Math.cos(angle), BEAK_HIGH, 2.2 * Math.sin(angle));
		}
		int ticks = 0;
		int guarded = 0;
		int whole = health(sea);
		int left = whole;
		boolean cuts = false;
		while (!body(sea).isDying() && body(sea).isStrikable() && all.stream().anyMatch(ServerPlayer::isAlive)) {
			cuts |= first.getHealth() <= bearsUntil || ticks > mostSeconds * TICKS_PER_SECOND;
			for (ServerPlayer p : all) {
				if (p.isAlive()) {
					sea.helper.assertTrue(strikesAtFullCharge(sea, p, cuts && !grab.isOver() && p == first ? tentacle : body(sea)),
							"they should find it where they aim");
				}
			}
			left = health(sea);
			guarded = grab.isOver() ? guarded : whole - left;
			sea.tick();
			ticks++;
		}
		Hunt hunt = new Hunt(body(sea).isDying() ? 0 : left, guarded, ticks / 20.0, first.getHealth());
		LOGGER.info("Kraken hunted by {} with {}, until {} health is left: {}", all.size(), kit.name, bearsUntil, hunt);
		sea.stop(client);
		sea.pass(200);
		sea.entities(ItemEntity.class).forEach(ItemEntity::discard);
		return hunt;
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void isToughButNotTooTough(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ItemStack sharp = enchanted(sea, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
			Kit iron = new Kit("iron sword, in iron", new ItemStack(Items.IRON_SWORD), iron());
			Kit ironInTheBest = new Kit("iron sword, in netherite with Protection IV", new ItemStack(Items.IRON_SWORD), netherite(sea, 4));
			Kit plain = new Kit("Sharpness V netherite sword, in netherite", sharp, netherite(sea, 0));
			Kit best = new Kit("Sharpness V netherite sword, in netherite with Protection IV", sharp, netherite(sea, 4));
			Kit trident = new Kit("Impaling V trident, in netherite with Protection IV",
					enchanted(sea, Items.TRIDENT, Enchantments.IMPALING, 5), netherite(sea, 4));
			// As much as one can bear, and then the time in which it is defenceless.
			for (Kit kit : List.of(iron, ironInTheBest)) {
				helper.assertTrue(hunt(sea, kit, 1, 8, 120).left > 50, "one should not do it with an " + kit.name);
			}
			helper.assertTrue(hunt(sea, best, 1, 20, 120).left > 50, "nor the best without taking bites");
			helper.assertTrue(hunt(sea, plain, 1, 8, 120).left > 0, "nor without the best armour");
			helper.assertTrue(hunt(sea, best, 1, 14, 120).left > 0, "nor if they take few bites");
			Hunt alone = hunt(sea, best, 1, 8, 120);
			helper.assertTrue(alone.left == 0 && alone.health > 0 && alone.health < 10, "the best should just do it");
			helper.assertValueEqual(hunt(sea, trident, 1, 8, 120).left, 0, "left by one with the best trident");
			helper.assertValueEqual(hunt(sea, plain, 2, 20, 120).left, 0, "left by two who take no bites");
			helper.assertTrue(hunt(sea, iron, 2, 8, 120).left > 0, "two with iron swords should not quite do it");
			helper.assertValueEqual(hunt(sea, ironInTheBest, 2, 8, 120).left, 0, "left by two with iron swords who bear more");
		});
	}

	/** Four seconds are gone by the time they are at the beak: that is how long it took in a real client. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void twoWhoDiveFromTheirBoatDoItWithTimeToSpare(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			Kit kit = new Kit("Sharpness V netherite sword", enchanted(sea, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5), List.of());
			sea.riseToTheSurface(DEFAULTS);
			sea.pass(30);
			cutAll(sea);
			List<ServerPlayer> divers = List.of(diver(sea, 2.2, BEAK_HIGH, 0), diver(sea, -2.2, BEAK_HIGH, 0));
			divers.forEach(kit::give);
			sea.pass(4 * TICKS_PER_SECOND);
			int ticks = 0;
			while (body(sea).isStrikable()) {
				divers.forEach(diver -> helper.assertTrue(strikesAtFullCharge(sea, diver, body(sea)), "they should find it where they aim"));
				sea.tick();
				ticks++;
			}
			helper.assertTrue(body(sea).isDying(), "two should do it");
			double had = (DEFAULTS.krakenFight().exposedSeconds() - 4) * TICKS_PER_SECOND;
			helper.assertTrue(ticks <= 0.75 * had, "a quarter of their time should be left, and not " + (1 - ticks / had));
			LOGGER.info("Kraken killed by two from a boat {} s after they reached it, of {}", ticks / 20.0,
					DEFAULTS.krakenFight().exposedSeconds() - 4);
			divers.forEach(diver -> helper.assertValueEqual(diver.getHealth(), 20F, "health, as it bites nobody"));
		});
	}

	/** As the game has them fly under water. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void whatFliesHurtsItToo(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer diver = diver(sea, 0, BEAK_HIGH - 1, 5);
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			ThrownTrident trident = new ThrownTrident(sea.level, diver,
					enchanted(sea, Items.TRIDENT, Enchantments.IMPALING, 5));
			assertFlies(sea, trident, 20);
			assertFlies(sea, new ThrownTrident(sea.level, diver, new ItemStack(Items.TRIDENT)), 8);
			assertFlies(sea, new Arrow(sea.level, diver, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)), 1);
			assertFlies(sea, new Arrow(sea.level, diver, new ItemStack(Items.ARROW), new ItemStack(Items.CROSSBOW)), 1);
		});
	}

	private static void assertFlies(KrakenScene sea, AbstractArrow flying, int least) {
		int before = health(sea);
		flying.shoot(0, 0.05, -1, 2.5F, 0);
		sea.level.addFreshEntity(flying);
		sea.pass(20);
		int lost = before - health(sea);
		LOGGER.info("Kraken lost {} to {}", lost, flying);
		sea.helper.assertTrue(lost >= least, lost + " lost to " + flying);
		flying.discard();
	}
}
