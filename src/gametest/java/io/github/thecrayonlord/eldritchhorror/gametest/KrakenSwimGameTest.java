package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenGameTest.C;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenGameTest.assertGraceBegan;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.TREADING;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.TentaclePlace;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.DeepWater;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.nautilus.Nautilus;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tests of the kraken with those who swim, on the same pools as for boats. */
public class KrakenSwimGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger(KrakenSwimGameTest.class);
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig DEFAULTS = EldritchHorror.config();
	private static final int DEEP = 21;
	private static final int POOL = 8;
	/** How high the surface is above the place that the player stands in at first. */
	private static final double WATERLINE = SURFACE + 8.0 / 9;
	/** How high their feet are once they are at the beak. In this pool that is where the bed lets it be. */
	private static final double AT_BEAK = SURFACE - DEEP + 2 + KrakenBody.BELOW + 0.3;
	private static final double BEAK_HIGH = AT_BEAK - 0.3;

	/** How high the player's feet are, as places in a scene are given. */
	private static double height(KrakenScene sea) {
		return sea.player.getY() - sea.scene.start.y;
	}

	/** As {@link KrakenGameTest#C}, with so dull a beak that the boat is crushed before the swimmer is dead. */
	private static final HorrorConfig BLUNT = StrangerScene.configWith("""
			{"krakenMinDepth": 6, "krakenGraceSeconds": 60, "krakenCrushSeconds": 12, "krakenBiteDamage": 2}""");

	private static void breatheWater(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 100_000));
	}

	private static void assertAt(KrakenScene sea, double height, String when) {
		sea.helper.assertTrue(Math.abs(height(sea) - height) < 0.05, "they should be at " + height + " " + when + ", not "
				+ height(sea));
	}

	/* The course of it */

	/** With a client that does as told, on a slow connection. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void warnsASwimmerThenDragsThemToItsBeakAndEatsThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, Vec3.ZERO, true, 5);
			for (int i = 0; i < DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1; i++) {
				sea.tick();
				helper.assertValueEqual(sea.shadows().size(), 1, "shadows while it stirs");
				helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles while it stirs");
			}
			helper.assertTrue(sea.soundsSentTo(sea.player).contains(ModSounds.KRAKEN_RUMBLE.value()), "it should be heard");
			assertAt(sea, TREADING, "after the warning");

			sea.pass(1);
			helper.assertValueEqual(sea.tentacles().size(), 1, "tentacles");
			KrakenGameTest.assertCrownUnder(sea, sea.player.position());
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			Vec3 beak = sea.shadows().getFirst().position();
			double beside = tentacle.position().subtract(sea.player.position()).horizontalDistance();
			helper.assertTrue(Math.abs(beside - KrakenBody.RIM) < 0.01, "it grows " + beside + " off");
			sea.pass(1);
			helper.assertTrue(sea.soundsSentTo(sea.player).contains(ModSounds.KRAKEN_RISE.value()), "that should be heard");
			sea.pass(DEFAULTS.kraken().riseSeconds() * TICKS_PER_SECOND - 1);
			assertAt(sea, TREADING, "until it grips");
			helper.assertValueEqual(tentacle.state(), KrakenTentacleEntity.State.GRIPPING, "what it does");

			// A client that is told late is not put back for that, nor moved on by the server.
			helper.assertTrue(sea.passUntil(4, () -> sea.player.getHealth() < sea.player.getMaxHealth()), "it should bite");
			assertAt(sea, AT_BEAK, "at the first bite");
			helper.assertTrue(Math.abs(sea.shadows().getFirst().position().distanceTo(sea.player.position()) - 0.3) < 0.05,
					"their feet should be in the beak");
			helper.assertTrue(sea.shadows().getFirst().position().closerThan(beak, 0.5), "the beak should stay where it is");
			helper.assertValueEqual(sea.shadows().getFirst().opens(), 1F, "how far its beak is open");
			helper.assertValueEqual(sea.shadows().getFirst().bites(), 1, "bites that are seen");
			List<Integer> bites = new ArrayList<>(List.of(0));
			for (int i = 1; sea.player.isAlive() && i < 200; i++) {
				int before = sea.shadows().getFirst().bites();
				sea.tick();
				if (sea.shadows().getFirst().bites() > before) {
					bites.add(i);
				}
			}
			helper.assertValueEqual(bites, List.of(0, 20, 40, 60), "when it bites an unarmoured player until they are dead");
			helper.assertValueEqual(client.corrections, 0, "how often a client that does as told was put back");
			helper.assertTrue(sea.toldOfDeath(sea.player) != null && sea.toldOfDeath(sea.player).getContents()
					instanceof TranslatableContents message && message.getKey().equals("death.attack.eldritchhorror.kraken_beak"),
					"everyone is told " + sea.toldOfDeath(sea.player));
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.SWIMMER_GONE, "how it ended");
			List<ItemEntity> dropped = sea.entities(ItemEntity.class);
			helper.assertValueEqual(KrakenGameTest.items(sea, Items.DIAMOND), 3, "diamonds dropped");
			helper.assertTrue(dropped.stream().allMatch(item -> item.position().closerThan(beak, 2.5)), "they should lie at the beak");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the dead");
			sea.assertNothingLeft("once it ate them");
		});
	}


	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theSlowestPullEndsInItsBeakAsWell(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenPullSpeed": 0.05}"""));
			breatheWater(sea.player);
			double way = height(sea) - AT_BEAK;
			int ticks = 0;
			while (sea.player.getHealth() >= 20) {
				helper.assertTrue(ticks <= way / 0.05 + 21, "it should have bitten them after " + ticks);
				sea.tick();
				ticks++;
			}
			double off = height(sea) - AT_BEAK;
			helper.assertTrue(off <= DEFAULTS.kraken().biteReach() + 1e-6, "they are " + off + " off at the first bite");
			helper.assertTrue(ticks >= (way - DEFAULTS.kraken().biteReach()) / 0.05, "it bit them after only " + ticks);
			helper.assertValueEqual(sea.client.corrections, 0, "corrections");
			helper.assertFalse(grab.isOver(), "it should hold them");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void neitherTimeNorWantOfAirFreesThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenBiteSeconds": 10, "krakenBiteDamage": 1}"""));
			breatheWater(sea.player);
			sea.pass(40 * TICKS_PER_SECOND);
			helper.assertFalse(grab.isOver(), "it should not let go");
			assertAt(sea, AT_BEAK, "all the while");
			sea.player.removeAllEffects();
			sea.player.setAirSupply(1);
			sea.pass(40);
			helper.assertTrue(sea.player.getAirSupply() <= 0, "they should have no air left");
			helper.assertFalse(grab.isOver(), "it should not let go of one without air either");
		});
	}


	/** Else the air of a held player would run down, as the game lets players go on, and nothing could free them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void letsGoWhileTheGameIsFrozen(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			frozen(sea, () -> {
				sea.dive(sea.player, 0, -5, 0);
				int air = sea.player.getAirSupply();
				sea.player.connection.tick();
				helper.assertTrue(sea.player.getAirSupply() < air, "the air of players runs down while it is frozen");
				KrakenDirector.tickLevel(sea.level);
			});
			helper.assertTrue(sea.isOver(), "it should be over");
			sea.pass(1);
			assertToldThatTheyAreFree(sea);
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("once frozen");

			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			frozen(sea, () -> KrakenDirector.tickLevel(sea.level));
			helper.assertValueEqual(attack.state().phase(), Phase.RISING, "what becomes of one for a boat");
			helper.assertFalse(boat.isRemoved(), "the boat should be there");
		});
	}

	/** Runs this while an operator has the game frozen. */
	private static void frozen(KrakenScene sea, Runnable body) {
		TickRateManager rate = sea.level.tickRateManager();
		rate.setFrozen(true);
		// It heeds that from its own next tick on.
		rate.tick();
		try {
			body.run();
		} finally {
			rate.setFrozen(false);
			rate.tick();
		}
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noTimeRunsWhileTheGameIsFrozen(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			frozen(sea, () -> {
				sea.swim(sea.player, 0, 0);
				assertStands(sea, "until it comes for a swimmer");
				sea.boatWithPlayer();
				KrakenDirector.setTicksUntilNext(sea.player, 1000);
				KrakenDirector.tick(sea.player);
				helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 1000, "ticks left for a boat");
			});
			KrakenDirector.rise(sea.player, C);
			KrakenDirector.end(sea.player);
			int grace = KrakenDirector.graceLeft(sea.player);
			frozen(sea, () -> KrakenDirector.tick(sea.player));
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), grace, "grace left");
			KrakenDirector.tick(sea.player);
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), grace - 1, "grace left once it goes on");
		});
	}


	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void reachingTheShallowsInTheWarningEndsIt(GameTestHelper helper) {
		KrakenScene.run(helper, 20, POOL, sea -> {
			sea.fill(8, SURFACE - POOL + 1, -8, 20, SURFACE - 3, 8, Blocks.STONE);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0.15, 0, 0), true, 2);
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds(), grab::isOver), "it should be over once in the shallows");
			client.step = Vec3.ZERO;
			helper.assertValueEqual(grab.state().end(), End.SHALLOWS, "how it ended");
			assertGraceBegan(sea, sea.player);
			for (int i = 0; i < 5 * TICKS_PER_SECOND; i++) {
				sea.tick();
				helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles");
			}
			sea.assertNothingLeft("in the shallows");
			helper.assertValueEqual(client.corrections, 0, "corrections");
		});
	}

	/** Only shallow water and land end it. As after the warning it has no way to them, they are not spared another. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void hidingUnderARoofInTheWarningIsNoHelp(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			int warning = C.kraken().stirSeconds() * TICKS_PER_SECOND;
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			sea.pass(20);
			sea.fill(-1, SURFACE + 3, -1, 1, SURFACE + 3, 1, Blocks.STONE);
			sea.pass(60);
			helper.assertValueEqual(grab.state().ticksInPhase(), 80, "ticks of the warning, which goes on");
			sea.fill(-1, SURFACE + 3, -1, 1, SURFACE + 3, 1, Blocks.AIR);
			sea.pass(warning - 80);
			helper.assertValueEqual(grab.state().phase(), Phase.RISING, "what it does once the roof is gone");
			KrakenDirector.end(grab);
			sea.pass(40);

			while (KrakenDirector.graceLeft(sea.player) > 0) {
				KrakenDirector.tick(sea.player);
			}
			grab = sea.riseForSwimmer(C);
			sea.fill(-1, SURFACE + 3, -1, 1, SURFACE + 3, 1, Blocks.STONE);
			sea.pass(warning + 10);
			helper.assertValueEqual(grab.state().phase(), Phase.STIRRING, "what it does while they are under a roof");
			helper.assertTrue(sea.passUntil(1, grab::isOver), "it should go away in the end");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of one who hid");
			sea.assertNothingLeft("with the swimmer under a roof");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void gettingOnLandInTheWarningEndsIt(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.pass(40);
			TestPlayers.moveTo(sea.player, sea.scene.start.add(0, 0, 12));
			helper.assertTrue(sea.passUntil(2, grab::isOver), "it should be over once out of the water");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("with the swimmer out of the water");
		});
	}

	/** As in a house under water. There is no water there for it to come in, so that is as good as land. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void standingInADryPlaceUnderTheSeaInTheWarningEndsIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.fill(2, -12, 2, 6, -7, 6, Blocks.STONE);
			sea.fill(3, -11, 3, 5, -8, 5, Blocks.AIR);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.pass(40);
			TestPlayers.moveTo(sea.player, sea.scene.start.add(4, -11, 4));
			sea.player.connection.resetPosition();
			helper.assertTrue(sea.passUntil(2, grab::isOver), "it should be over once they stand there");
			helper.assertValueEqual(grab.state().end(), End.SHALLOWS, "how it ended");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("with the swimmer in a dry place");
		});
	}

	/** Their own feet are well above the floor then, but not those of what they ride. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRiderInADryRoomUnderTheSeaIsOnDryGround(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.fill(2, -12, 2, 6, -7, 6, Blocks.STONE);
			sea.fill(3, -11, 3, 5, -8, 5, Blocks.AIR);
			Horse horse = EntityTypes.HORSE.create(sea.level, EntitySpawnReason.EVENT);
			horse.setNoAi(true);
			horse.snapTo(sea.scene.start.add(4, -11, 4));
			sea.level.addFreshEntity(horse);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.pass(40);
			helper.assertTrue(sea.player.startRiding(horse, true, true), "they should get onto it");
			helper.assertTrue(sea.passUntil(2, grab::isOver), "it should be over once they ride there");
			helper.assertTrue(sea.player.getVehicle() == horse, "they should still ride");
			helper.assertValueEqual(grab.state().end(), End.SHALLOWS, "how it ended");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("with the rider in a dry room");
		});
	}

	/** It is no longer after a swimmer then. But a boat is no safer for that: its own time runs at once. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void boardingInTheWarningEndsItWithoutGrace(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boat(EntityTypes.OAK_BOAT, 0, 2);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			KrakenDirector.setTicksUntilNext(sea.player, 1000);
			sea.pass(40);
			sea.board(sea.player, boat);
			sea.tick();
			helper.assertTrue(grab.isOver(), "the warning should be over");
			helper.assertTrue(sea.player.getVehicle() == boat, "they should be in the boat");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace for boarding");
			sea.pass(10);
			helper.assertTrue(KrakenDirector.ticksUntilNext(sea.player) <= 990, "the time until it comes for the boat should run: "
					+ KrakenDirector.ticksUntilNext(sea.player));
			sea.assertNothingLeft("with the swimmer in a boat");
		});
	}

	/** To move by magic is no more than to swim on: nothing was got the better of, and it may come again. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aPearlInTheWarningEarnsNoGrace(GameTestHelper helper) {
		movesInTheWarning(helper, sea -> sea.player.teleport(pearl(sea, sea.scene.start.add(3, TREADING, 0))), false);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void chorusFruitInTheWarningEarnsNoGrace(GameTestHelper helper) {
		movesInTheWarning(helper, sea -> sea.player.teleportTo(sea.scene.start.x + 3, sea.scene.start.y + TREADING,
				sea.scene.start.z), false);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anOperatorsTeleportInTheWarningStillEarnsGrace(GameTestHelper helper) {
		movesInTheWarning(helper, sea -> sea.command("tp %s ~3 ~ ~".formatted(sea.player.getGameProfile().name())), true);
	}

	/** Each leaves them in the same water, so that the time until it comes runs unless they are left alone. */
	private static void movesInTheWarning(GameTestHelper helper, Consumer<KrakenScene> move, boolean grace) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.pass(40);
			helper.assertValueEqual(grab.state().phase(), Phase.STIRRING, "what it does before they move");
			KrakenDirector.setTicksUntilTaken(sea.player, 1000);
			move.accept(sea);
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.SWIMMER_GONE, "how it ended");
			if (grace) {
				assertGraceBegan(sea, sea.player);
			} else {
				helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace");
			}
			sea.pass(9);
			int left = KrakenDirector.ticksUntilTaken(sea.player);
			helper.assertValueEqual(left, grace ? 1000 : 990, "the time until it comes again");
			sea.assertNothingLeft("with the swimmer elsewhere");
		});
	}

	/* No way out */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoIsHeldCannotBoardAnything(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boat(EntityTypes.OAK_BOAT, 0, 2);
			Pig pig = EntityTypes.PIG.create(sea.level, EntitySpawnReason.EVENT);
			pig.snapTo(sea.scene.start.add(0, 0, 12));
			sea.level.addFreshEntity(pig);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.client = sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds() + 1, () -> !sea.tentacles().isEmpty()), "it should come");
			int tried = 0;
			while (sea.player.getHealth() >= sea.player.getMaxHealth()) {
				sea.player.interactOn(boat, InteractionHand.MAIN_HAND, boat.position());
				helper.assertFalse(sea.player.isPassenger(), "they should not get into the boat");
				helper.assertFalse(sea.player.startRiding(boat, true, true), "nor be put into it");
				helper.assertFalse(sea.player.startRiding(pig, true, true), "nor onto anything else");
				helper.assertFalse(boat.isVehicle() || pig.isVehicle(), "nobody should ride them");
				sea.tick();
				helper.assertFalse(grab.isOver(), "it should go on");
				helper.assertTrue(++tried < 200, "it should bite them");
			}
			assertAt(sea, AT_BEAK, "at the first bite");
			helper.assertValueEqual(sea.client.corrections, 0, "corrections");
			KrakenDirector.end(grab);
			helper.assertTrue(sea.player.startRiding(boat, false, true), "once free they can board it again");
		});
	}

	/** However they came to sit there, as another mod may put them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoIsHeldIsTakenOffWhateverTheySitOn(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boat(EntityTypes.OAK_BOAT, 0, 2);
			SwimmerAttack grab = sea.pull(C);
			sea.pass(10);
			TestPlayers.seat(sea.player, boat);
			helper.assertTrue(sea.player.isPassenger(), "they should sit in it");
			Vec3 there = sea.player.position();
			sea.tick();
			helper.assertFalse(sea.player.isPassenger() || boat.isVehicle(), "they should be taken off it");
			helper.assertFalse(grab.isOver(), "and be held as before");
			sea.pass(3);
			Vec3 off = sea.player.position().subtract(there);
			// Put back to where one is at this time who heard of it late, so a little above where they were.
			helper.assertTrue(off.horizontalDistance() < 0.5 && off.y < 3, "and go on from about where they were, not " + off);
			helper.assertTrue(sea.passUntil(6, () -> sea.player.getHealth() < sea.player.getMaxHealth()), "until they are bitten");
			assertAt(sea, AT_BEAK, "then");
		});
	}

	/** The server of a dedicated world throws out those whom nothing but air has been round for four seconds. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nobodyIsThrownOutForFlyingWhileHeld(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("{\"krakenBiteSeconds\": 10}"));
			breatheWater(sea.player);
			// As each of its moves would have the server look again.
			sea.stop(sea.client);
			for (int i = 0; i < 120; i++) {
				TestPlayers.seemToFly(sea.player);
				sea.tick();
				helper.assertFalse(grab.isOver(), "it should hold them");
				assertStillThere(sea, sea.player, i);
			}
			KrakenDirector.end(grab);
			sea.pass(40);
			TestPlayers.leave(sea.player);
			ServerPlayer rider = sea.scene.join(sea.scene.start, 1);
			sea.player = rider;
			sea.boatWithPlayer();
			sea.riseToTheSurface(StrangerScene.configWith("{\"krakenCrushSeconds\": 120}"));
			for (int i = 0; i < 120; i++) {
				TestPlayers.seemToFly(rider);
				sea.tick();
				helper.assertFalse(sea.isOver(), "it should hold the boat");
				assertStillThere(sea, rider, i);
			}
		});
	}

	private static void assertStillThere(KrakenScene sea, ServerPlayer player, int ticks) {
		sea.helper.assertTrue(sea.level.getServer().getPlayerList().getPlayer(player.getUUID()) == player
				&& player.connection.isAcceptingMessages(), "they should not be thrown out after " + ticks);
	}

	/* Ways out */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void cuttingItFreesThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenTendonMin": 1, "krakenTendonMax": 2, "krakenGraceSeconds": 60, "krakenBiteDamage": 1}"""));
			sea.pass(60);
			assertAt(sea, AT_BEAK, "at the beak");
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			strikeUntilCut(sea, sea.player, tentacle, grab);
			assertAt(sea, AT_BEAK, "when released");
			assertGraceBegan(sea, sea.player);
			int tendons = KrakenGameTest.items(sea, ModItems.KRAKEN_TENDON);
			helper.assertTrue(tendons >= 1 && tendons <= 2, tendons + " tendons were dropped");
			float health = sea.player.getHealth();
			sea.client.step = new Vec3(0, 0.2, 0);
			sea.pass(15);
			helper.assertValueEqual(sea.shadows().size(), 1, "the body should be there for a moment yet");
			sea.pass(25);
			helper.assertValueEqual(sea.client.corrections, 0, "corrections");
			helper.assertTrue(height(sea) > AT_BEAK + 7, "they should be free to swim up");
			helper.assertTrue(sea.player.getHealth() >= health, "and not be bitten any more");
			sea.client.step = Vec3.ZERO;
			sea.assertNothingLeft("once cut");
		});
	}

	/**
	 * With the real time that a weapon takes to be ready again. What it says goes into the notes on how the figures were
	 * set.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aSwordFreesThemInTimeAndBareHandsDoNot(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			Struggle prompt = struggle(sea, Items.IRON_SWORD, false, false);
			helper.assertTrue(prompt.freed && prompt.bites == 0, "an iron sword at once should spare them any bite: " + prompt);
			Struggle late = struggle(sea, Items.IRON_SWORD, true, false);
			helper.assertTrue(late.freed && late.bites >= 2 && late.bites <= 3, "later it costs two bites or three: " + late);
			helper.assertTrue(struggle(sea, Items.IRON_SWORD, true, true).freed, "in armour as well");
			for (boolean armoured : new boolean[] {false, true}) {
				struggle(sea, Items.STONE_SWORD, false, armoured);
				struggle(sea, Items.STONE_SWORD, true, armoured);
			}
			struggle(sea, Items.IRON_SWORD, false, true);
			for (boolean late2 : new boolean[] {false, true}) {
				Struggle bare = struggle(sea, Items.AIR, late2, false);
				helper.assertFalse(bare.freed, "bare hands should not: " + bare);
				struggle(sea, Items.AIR, late2, true);
			}
		});
	}

	/**
	 * @param drag ticks from when it pulls until it can bite
	 * @param cutting ticks from the first blow to the last
	 */
	private record Struggle(boolean freed, int drag, int cutting, int bites, float health) {
	}

	private static Struggle struggle(KrakenScene sea, Item weapon, boolean onArriving, boolean armoured) {
		ServerPlayer player = sea.scene.join(sea.scene.start, 1);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
		if (armoured) {
			wearIron(player);
		}
		sea.swim(player, 0, 0);
		sea.helper.assertTrue(KrakenDirector.rise(player, DEFAULTS), "it should come");
		SwimmerAttack grab = sea.grab();
		KrakenScene.Swimmer client = sea.swimBy(player, Vec3.ZERO, true, 0);
		sea.helper.assertTrue(sea.passUntil(12, () -> grab.state().phase() == Phase.GRIPPING), "it should pull");
		KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
		int ticks = 0;
		int drag = -1;
		int first = -1;
		while (!grab.isOver() && player.isAlive()) {
			if (drag < 0 && grab.state().ticksAtBeak() > 0) {
				drag = ticks;
			}
			if (!onArriving || drag >= 0) {
				boolean ready = player.getAttackStrengthScale(0) >= 1;
				sea.helper.assertTrue(sea.aimAndStrike(player, tentacle), "they should find it where they aim");
				first = first < 0 && ready ? ticks : first;
			}
			sea.tick();
			ticks++;
		}
		Struggle struggle = new Struggle(player.isAlive(), drag, ticks - first, sea.shadows().getFirst().bites(), player.getHealth());
		LOGGER.info("Kraken struggle with {}{}{}: {}", weapon, onArriving ? ", begun at the beak" : "",
				armoured ? ", in iron" : "", struggle);
		sea.sitOut();
		sea.pass(60);
		sea.stop(client);
		TestPlayers.leave(player);
		sea.entities(ItemEntity.class).forEach(Entity::discard);
		return struggle;
	}

	private static void wearIron(ServerPlayer player) {
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void armourHelpsAgainstItsBiteAndAShieldDoesNot(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			KrakenTentacleEntity tentacle = ModEntities.KRAKEN_TENTACLE.create(sea.level, EntitySpawnReason.EVENT);
			tentacle.snapTo(sea.player.position().add(0, 0, 2));
			DamageSource bite = sea.level.damageSources().source(SwimmerAttack.BEAK, tentacle);
			helper.assertValueEqual(lost(sea, bite), 6F, "health lost to a bite without anything");

			sea.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
			sea.player.startUsingItem(InteractionHand.OFF_HAND);
			for (int i = 0; i < 10; i++) {
				sea.player.connection.tick();
			}
			helper.assertTrue(sea.player.isBlocking(), "the shield should be raised");
			helper.assertValueEqual(lost(sea, sea.level.damageSources().mobAttack(tentacle)), 0F, "lost to a mob's blow behind a shield");
			helper.assertValueEqual(lost(sea, bite), 6F, "health lost to a bite behind a shield");
			sea.player.stopUsingItem();

			wearIron(sea.player);
			sea.player.connection.tick();
			float inIron = lost(sea, bite);
			helper.assertTrue(Math.abs(inIron - 3.12) < 0.01, "in iron it took " + inIron);
			Holder<Enchantment> protection = sea.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(Enchantments.PROTECTION);
			sea.player.getItemBySlot(EquipmentSlot.CHEST).enchant(protection, 4);
			float enchanted = lost(sea, bite);
			helper.assertTrue(Math.abs(enchanted - 3.12 * 0.84) < 0.01, "with Protection IV on one piece it took " + enchanted);
			helper.assertFalse(bite.is(DamageTypeTags.IS_DROWNING), "it is not drowning");
		});
	}

	private static float lost(KrakenScene sea, DamageSource source) {
		sea.player.setHealth(20);
		// A bite counts however soon it follows on another blow.
		sea.player.damageCooldownTime = source.is(SwimmerAttack.BEAK) ? 20 : 0;
		sea.player.hurtServer(sea.level, source, (float) DEFAULTS.kraken().biteDamage());
		return 20 - sea.player.getHealth();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneSavedByATotemIsStillHeld(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(DEFAULTS);
			sea.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			helper.assertTrue(sea.passUntil(10, () -> sea.player.getOffhandItem().isEmpty()), "the totem should be used up");
			helper.assertTrue(sea.player.isAlive(), "they should live");
			sea.pass(10);
			helper.assertFalse(grab.isOver(), "it should still hold them");
			helper.assertTrue(sea.passUntil(10, () -> !sea.player.isAlive()), "it should eat them after all");
		});
	}


	/** Aimed at as by a client, and not only once it is known that it is there. */
	private static void strikeUntilCut(KrakenScene sea, ServerPlayer striker, KrakenTentacleEntity tentacle,
			SwimmerAttack grab) {
		sea.helper.assertTrue(sea.passUntil(6, () -> {
			sea.helper.assertTrue(grab.isOver() || sea.aimAndStrike(striker, tentacle), "they should find it where they aim");
			return grab.isOver();
		}), "they should cut it in time");
		sea.helper.assertValueEqual(grab.state().end(), End.CUT, "how it ended");
	}

	/** While it has not pulled them far yet. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFriendInABoatCanCutAWeakOneThatPullsSlowly(GameTestHelper helper) {
		cutByAFriend(helper, DEEP, StrangerScene.configWith("""
				{"krakenPullSpeed": 0.05, "krakenSwimTentacleHealth": 16}"""), true);
	}

	/** At the beak, where they swim down to. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFriendInTheWaterCanCutIt(GameTestHelper helper) {
		cutByAFriend(helper, DEEP, DEFAULTS, false);
	}

	/** The game does not look for it from the surface by itself, as its foot is so far down. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFriendInABoatCanCutAWeakOneThatPullsSlowlyFromFarDown(GameTestHelper helper) {
		cutByAFriend(helper, 36, StrangerScene.configWith("""
				{"krakenBeakDepth": 28, "krakenPullSpeed": 0.05, "krakenSwimTentacleHealth": 16}"""), true);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneHeldFarDownCanCutIt(GameTestHelper helper) {
		KrakenScene.run(helper, 36, sea -> {
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenBeakDepth": 28, "krakenPullSpeed": 1, "krakenBiteDamage": 1}"""));
			sea.pass(50);
			assertAt(sea, WATERLINE - 28 + 0.3, "at the beak");
			strikeUntilCut(sea, sea.player, sea.tentacles().getFirst(), grab);
		});
	}

	private static void cutByAFriend(GameTestHelper helper, int depth, HorrorConfig c, boolean afloat) {
		KrakenScene.run(helper, depth, sea -> {
			ServerPlayer friend = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			SwimmerAttack grab = sea.pull(c);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			if (afloat) {
				Vec3 way = tentacle.position().subtract(sea.player.position()).multiply(1, 0, 1).normalize().scale(3.2);
				sea.board(friend, sea.boat(EntityTypes.OAK_BOAT, way.x, way.z));
			} else {
				sea.pass(50);
				// Right beside its hitbox the game would aim at the swimmer behind it.
				Vec3 away = sea.player.position().subtract(tentacle.position()).multiply(1, 0, 1).normalize().scale(-4.2);
				sea.dive(friend, away.x, AT_BEAK, away.z);
			}
			helper.assertValueEqual(KrakenDirector.visits(sea.level).size(), 1, "encounters");
			friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
			strikeUntilCut(sea, friend, tentacle, grab);
			helper.assertTrue(sea.player.isAlive(), "they should live");
			helper.assertValueEqual(KrakenDirector.graceLeft(friend), 0, "grace of the friend");
		});
	}

	/* What is done to the water round them, which is no way out */

	/** As with a bucket, on the way down and at the beak. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takingTheWaterAtTheirFeetDoesNotFreeThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (int after : new int[] {20, 70}) {
				for (int dry : new int[] {1, 40}) {
					eatenAllTheSame(sea, after, () -> {
						BlockPos feet = sea.player.blockPosition();
						sea.scene.set(feet, Blocks.AIR);
						sea.pass(dry);
						sea.scene.set(feet, Blocks.WATER);
					});
				}
			}
		});
	}

	/** As with a sponge. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takingAllTheWaterRoundThemDoesNotFreeThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (int after : new int[] {20, 70}) {
				eatenAllTheSame(sea, after, () -> sea.fill(-3, SURFACE - DEEP + 1, -3, 3, SURFACE, 3, Blocks.AIR));
				sea.fill(-3, SURFACE - DEEP + 1, -3, 3, SURFACE, 3, Blocks.WATER);
			}
		});
	}

	/** They are not pushed into it or through it, and are eaten where they are. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void rockOnTheirWayDoesNotFreeThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			// Right below them, farther on, and above them, where one who did not do as told would be put back to.
			for (int below : new int[] {1, 4, -3}) {
				BlockPos[] rock = new BlockPos[1];
				eatenAllTheSame(sea, 20, () -> {
					rock[0] = sea.player.blockPosition().below(below);
					around(rock[0]).forEach(pos -> sea.scene.set(pos, Blocks.STONE));
				});
				helper.assertTrue(below < 0 || sea.player.getY() >= rock[0].getY() + 1, "they should be over the rock");
				around(rock[0]).forEach(pos -> sea.scene.set(pos, Blocks.WATER));
			}
		});
	}

	private static Iterable<BlockPos> around(BlockPos pos) {
		return BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1));
	}

	/** A block that is put right where they are stops them as one does that is farther on. They come out of it first. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nobodyIsPulledThroughABlockPutWhereTheyAre(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (boolean heeds : new boolean[] {true, false}) {
				SwimmerAttack grab = sea.pull(DEFAULTS);
				KrakenScene.Swimmer client = sea.client;
				if (!heeds) {
					sea.stop(client);
					client = sea.swimBy(sea.player, Vec3.ZERO, false, 0);
				}
				long began = sea.ticks;
				int due = (int) Math.ceil(Math.abs(height(sea) - AT_BEAK) / DEFAULTS.kraken().pullSpeed()) + 2 * TICKS_PER_SECOND + 2;
				sea.pass(heeds ? 12 : 30);
				BlockPos rock = sea.player.blockPosition();
				around(rock).forEach(pos -> sea.scene.set(pos, Blocks.STONE));
				boolean bitten = false;
				while (sea.player.isAlive()) {
					sea.tick();
					helper.assertTrue(sea.player.getY() >= rock.getY() + 1, "they should be over the block, and are "
							+ (sea.player.getY() - rock.getY() - 1) + " off, doing as told: " + heeds);
					helper.assertFalse(grab.isOver() && sea.player.isAlive(), "it should hold them");
					bitten |= sea.player.getHealth() < 20;
					helper.assertTrue(bitten || sea.ticks - began <= due, "it should have bitten them within " + due);
				}
				again(sea, client);
				around(rock).forEach(pos -> sea.scene.set(pos, Blocks.WATER));
			}
		});
	}

	/** One who does not do as told is not put into the rock either, wherever it is. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nobodyIsPutIntoRock(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (int at : new int[] {-4, -8}) {
				SwimmerAttack grab = sea.pull(DEFAULTS);
				sea.stop(sea.client);
				KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0, 0.1, 0), false, 0);
				sea.fill(-1, at, -1, 1, at + 1, 1, Blocks.STONE);
				for (int i = 0; sea.player.isAlive(); i++) {
					helper.assertTrue(i < 400, "they should be eaten all the same");
					sea.tick();
					helper.assertTrue(sea.level.noCollision(sea.player), "they are in the rock after " + i + " at " + height(sea));
					helper.assertFalse(grab.isOver(), "it should hold them, and is at " + grab.state());
				}
				again(sea, client);
				sea.fill(-1, at, -1, 1, at + 1, 1, Blocks.WATER);
			}
		});
	}

	/**
	 * Has it pull a swimmer who does as told, lets this be done after so many ticks of it, and sees to it that they are
	 * held and bitten all the same, no later than one who was let go the whole way with a second to spare.
	 */
	private static void eatenAllTheSame(KrakenScene sea, int after, Runnable done) {
		GameTestHelper helper = sea.helper;
		SwimmerAttack grab = sea.pull(DEFAULTS);
		int began = (int) sea.ticks;
		int due = (int) Math.ceil(Math.abs(height(sea) - AT_BEAK) / DEFAULTS.kraken().pullSpeed()) + 2 * TICKS_PER_SECOND + 2;
		sea.pass(after);
		done.run();
		int firstBite = -1;
		while (sea.player.isAlive()) {
			helper.assertFalse(grab.isOver(), "it should hold them, and is at " + grab.state());
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace while it holds them");
			helper.assertTrue(sea.level.noCollision(sea.player), "they are in a block at " + height(sea));
			firstBite = firstBite < 0 && sea.player.getHealth() < 20 ? (int) sea.ticks - began : firstBite;
			helper.assertTrue(firstBite >= 0 || sea.ticks - began <= due, "it should have bitten them within " + due);
			helper.assertTrue(sea.ticks - began < 400, "they should be eaten");
			sea.tick();
		}
		helper.assertValueEqual(sea.client.corrections, 0, "how often a client that does as told was put back");
		again(sea, sea.client);
	}

	/** Has the one who was eaten live again, once it is gone. */
	private static void again(KrakenScene sea, KrakenScene.Swimmer client) {
		sea.stop(client);
		sea.tick();
		sea.assertNothingLeft("once it ate them");
		sea.player = sea.scene.join(sea.scene.start, 1);
	}

	/* A client that does not do as told */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void swimmingUpDoesNotHelp(GameTestHelper helper) {
		ignores(helper, new Vec3(0, 0.3, 0), false);
	}

	/** As the game lets a client move by up to 10 blocks a tick. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leapingOutOfTheWaterDoesNotHelp(GameTestHelper helper) {
		ignores(helper, new Vec3(0, 9.5, 0), true);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leapingAsideDoesNotHelp(GameTestHelper helper) {
		ignores(helper, new Vec3(6, 0, 0), true);
	}

	/** As the beak is above them, and where their head is to be depends on how tall they are. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void duckingAndStretchingDoesNotHelpADiver(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			breatheWater(sea.player);
			sea.dive(sea.player, 0, SURFACE - DEEP + 1, 0);
			helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "it should come");
			SwimmerAttack grab = sea.grab();
			sea.pass((DEFAULTS.kraken().stirSeconds() + DEFAULTS.kraken().riseSeconds()) * TICKS_PER_SECOND);
			helper.assertValueEqual(grab.state().phase(), Phase.GRIPPING, "phase");
			sea.swimBy(sea.player, Vec3.ZERO, false, 0);
			Vec3 beak = sea.shadows().getFirst().position();
			double way = beak.y - 0.3 - sea.player.getBbHeight() - sea.player.getY();
			helper.assertTrue(way > 2, "they should be below it, and have " + way + " to go");
			int due = (int) Math.ceil(way / DEFAULTS.kraken().pullSpeed()) + TICKS_PER_SECOND;
			for (int i = 0; i <= due + TICKS_PER_SECOND + 1; i++) {
				sea.player.setShiftKeyDown(i % 2 == 0);
				sea.player.setPose(i % 2 == 0 ? Pose.SWIMMING : Pose.STANDING);
				sea.tick();
				helper.assertFalse(grab.isOver(), "it should hold them");
				double off = Math.sqrt(sea.player.getBoundingBox().distanceToSqr(beak));
				// By as much as they may be off, and as they make themselves smaller.
				helper.assertTrue(i < due || off <= 0.3 + 0.5 + 1.2 + 1e-3, "after " + i + " ticks they are still " + off + " off");
			}
			helper.assertTrue(sea.player.getHealth() < 20, "they should be bitten by now");
		});
	}

	private static void ignores(GameTestHelper helper, Vec3 step, boolean turns) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND);
			helper.assertValueEqual(grab.state().phase(), Phase.RISING, "phase");
			sea.swimBy(sea.player, step, false, 0).turns = turns;
			sea.pass(DEFAULTS.kraken().riseSeconds() * TICKS_PER_SECOND);
			helper.assertValueEqual(grab.state().phase(), Phase.GRIPPING, "phase");
			Vec3 end = sea.scene.start.add(0, AT_BEAK, 0);
			double way = sea.player.position().distanceTo(end);
			int firstBite = -1;
			for (int i = 0; sea.player.isAlive(); i++) {
				helper.assertTrue(i < 400, "they should be eaten all the same");
				sea.tick();
				helper.assertFalse(grab.isOver(), "it should not lose them, and ended with " + grab.state() + " after " + i + " at "
						+ sea.player.position().subtract(sea.scene.start) + ", health " + sea.player.getHealth());
				// A second later than one who does as told.
				double farthest = Math.max(0, way - DEFAULTS.kraken().pullSpeed() * Math.max(0, i - 20)) + 0.51;
				double off = sea.player.position().distanceTo(end);
				helper.assertTrue(off <= farthest, "after " + i + " ticks they were " + off + " off, and not " + farthest);
				firstBite = firstBite < 0 && sea.player.getHealth() < 20 ? i : firstBite;
			}
			helper.assertTrue(firstBite < way / DEFAULTS.kraken().pullSpeed() + 2 * 20 + 2, "the first bite came after " + firstBite);
		});
	}

	/* Where it takes them */

	/** Also those who look about on the sea bed. It comes for them in the same way, and takes them up to its beak. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesADiverFromTheSeaBed(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			double bed = SURFACE - DEEP + 1;
			breatheWater(sea.player);
			sea.dive(sea.player, 0, bed, 0);
			helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "it should come");
			SwimmerAttack grab = sea.grab();
			KrakenScene.Swimmer client = sea.swimBy(sea.player, Vec3.ZERO, true, 5);
			sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1);
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles in the warning");
			sea.pass(1);
			KrakenGameTest.assertCrownUnder(sea, sea.player.position());
			KrakenShadowEntity body = sea.shadows().getFirst();
			helper.assertValueEqual(body.reaches(), KrakenShadowEntity.Crown.REACHING_DOWN, "which way its crown is turned");
			helper.assertTrue(body.getY() > sea.player.getY() + 5, "it should be above them");
			double before = height(sea);
			sea.pass(DEFAULTS.kraken().riseSeconds() * TICKS_PER_SECOND);
			assertAt(sea, before, "until it grips");
			helper.assertTrue(sea.passUntil(4, () -> sea.player.getHealth() < 20), "it should bite them");
			helper.assertTrue(height(sea) > bed + 2, "they should be lifted, and are at " + height(sea));
			helper.assertTrue(sea.player.getBoundingBox().distanceToSqr(body.position()) < 0.4 * 0.4, "they should be at the beak");
			helper.assertValueEqual(client.corrections, 0, "corrections");

			sea.player.setHealth(20);
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
			strikeUntilCut(sea, sea.player, sea.tentacles().getFirst(), grab);
			sea.assertNothingLeft("once cut by a diver");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void divingInTheWarningIsNoHelp(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			breatheWater(sea.player);
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			sea.swimBy(sea.player, new Vec3(0, -0.15, 0), true, 2);
			sea.pass(110);
			sea.stop(sea.swimBy(sea.player, Vec3.ZERO, true, 0));
			helper.assertValueEqual(grab.state().ticksInPhase(), 110, "ticks of the warning, which goes on");
			helper.assertTrue(height(sea) < -15, "they should be far down");
		});
	}

	/** One who is on their way down goes on until their client hears of it, and goes to the beak from there. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoSwimsDownAsItTakesHoldIsNotSnappedBack(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (double from : new double[] {TREADING, -6, AT_BEAK + 0.5}) {
				breatheWater(sea.player);
				sea.player.setHealth(20);
				sea.dive(sea.player, 0, from, 0);
				helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "it should come");
				SwimmerAttack grab = sea.grab();
				sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1);
				KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0.05, -0.15, 0), true, 5);
				Vec3 before = sea.player.position();
				for (int i = 0; i < 110; i++) {
					sea.tick();
					double moved = sea.player.position().distanceTo(before);
					helper.assertTrue(moved <= 0.26, "they were moved by " + moved + " in a tick");
					before = sea.player.position();
				}
				helper.assertFalse(grab.isOver(), "it should hold them");
				helper.assertValueEqual(client.corrections, 0, "corrections");
				helper.assertTrue(grab.state().ticksAtBeak() > 0, "they should be at the beak, and are at " + before);
				client.step = Vec3.ZERO;
				KrakenDirector.end(grab);
				sea.pass(40);
				sea.stop(client);
			}
		});
	}

	/** With kelp on most sides. Whichever way the tentacle comes, they must be able to strike it. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesWhereTheSwimmerCanStrikeIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) {
					if ((x != 0 || z != 0) && (x <= 0 || z != 0)) {
						sea.fill(x, SURFACE - DEEP + 1, z, x, SURFACE - 1, z, Blocks.KELP_PLANT);
					}
				}
			}
			breatheWater(sea.player);
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			for (int i = 0; i < 4; i++) {
				sea.player.setHealth(20);
				SwimmerAttack grab = sea.pull(DEFAULTS);
				strikeUntilCut(sea, sea.player, sea.tentacles().getFirst(), grab);
				sea.sitOut();
				sea.pass(50);
				sea.stop(sea.client);
			}
		});
	}

	/** With rock in the way to the beak, it has no way to come. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void doesNotComeThroughRock(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			// Under one shoulder only.
			sea.fill(1, SURFACE - 5, -1, 1, SURFACE - 5, 1, Blocks.STONE);
			sea.swim(sea.player, 0.4, 0);
			helper.assertTrue(KrakenDirector.rise(sea.player, DEFAULTS), "it should come");
			SwimmerAttack grab = sea.grab();
			sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND + 1);
			helper.assertTrue(grab.isOver(), "it has no way to come, and is at " + grab.state() + " for one at "
					+ sea.player.position().subtract(sea.scene.start));
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace, as nothing came of it");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesNobodyOutOfABoatThroughRock(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.fill(-8, SURFACE - 8, 3, 8, SURFACE - 4, 8, Blocks.STONE);
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(DEFAULTS);
			sea.pass(60);
			sea.player.stopRiding();
			sea.swim(sea.player, 0, 4);
			helper.assertTrue(sea.passUntil(20, () -> {
				helper.assertValueEqual(attack.swimmers().size(), 0, "those who are taken");
				return boat.isRemoved();
			}), "the boat should be crushed all the same");
		});
	}

	/* Where its body is */

	/** In open sea with room only to one side, where its mantle then lies. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void liesAsDeepAsTheSeaBedLetsIt(GameTestHelper helper) {
		KrakenScene.run(helper, 16, 16, DEEP + 3, sea -> {
			int bed = SURFACE - DEEP - 2;
			// In open water, and with no more than the kraken needs to come at all.
			for (int ledge : new int[] {0, 2}) {
				sea.fill(-16, bed, -16, 16, bed + 9, 16, Blocks.WATER);
				// It goes past to the south and comes back from there, and there the bed is higher.
				sea.fill(-16, bed, 4, 16, bed + 9, 16, Blocks.STONE);
				if (ledge > 0) {
					sea.fill(-16, bed, -16, 16, bed + ledge, 3, Blocks.STONE);
				}
				SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
				sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND + 30);
				helper.assertFalse(grab.isOver(), "it should come, and not end with " + grab.state());
				KrakenShadowEntity body = sea.shadows().getFirst();
				double top = sea.scene.start.y + bed + (ledge == 0 ? 0 : ledge + 1);
				helper.assertTrue(body.getY() - KrakenBody.BELOW >= top + 1 - 1e-6, "its belly is " + (body.getY() - KrakenBody.BELOW - top)
						+ " above the bed");
				double wanted = Math.max(sea.scene.start.y + WATERLINE - DEFAULTS.kraken().beakDepth(), top + 1 + KrakenBody.BELOW);
				helper.assertTrue(Math.abs(body.getY() - wanted) < 0.05, "its beak is at " + body.getY() + " and not at " + wanted);
				Vec3 ahead = Vec3.directionFromRotation(0, body.getYRot());
				helper.assertTrue(ahead.z < 0.3, "its mantle should lie where there is room, and points to " + ahead);
				KrakenDirector.end(grab);
				sea.pass(40);
			}
		});
	}

	/** Rock that is beside its middle line, and so only in the way of its breadth, counts as well. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noPartOfItIsInTheSeaBed(GameTestHelper helper) {
		KrakenScene.run(helper, 16, 16, DEEP + 3, sea -> {
			int bed = SURFACE - DEEP - 2;
			// Along all of the way that it passes, across a part of that, and only where it comes back to.
			for (int[] rock : new int[][] {{3, -16, 4, 16}, {-4, -16, -3, 16}, {-16, 9, 16, 12}, {3, -16, 4, -2}}) {
				sea.fill(rock[0], bed, rock[1], rock[2], -10, rock[3], Blocks.STONE);
				SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
				int passing = DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND / 2;
				for (int i = 0; i < passing; i++) {
					sea.tick();
					assertBodyClear(sea, KrakenBody.BELOW_SWIMMING, "passing, after " + i);
				}
				sea.pass(passing + 30);
				helper.assertFalse(grab.isOver(), "it should come, and not end with " + grab.state());
				assertBodyClear(sea, KrakenBody.BELOW, "at the end");
				KrakenDirector.end(grab);
				sea.pass(40);
				sea.fill(rock[0], bed, rock[1], rock[2], -10, rock[3], Blocks.WATER);
			}
		});
	}

	/** That no block but water is where any part of its body could be, within the pool. */
	private static void assertBodyClear(KrakenScene sea, double below, String when) {
		KrakenShadowEntity body = sea.shadows().getFirst();
		Vec3 ahead = Vec3.directionFromRotation(0, body.getYRot());
		for (double off = 1; off <= KrakenBody.LENGTH; off += 0.5) {
			for (double aside = -3.9; aside <= 3.9; aside += 0.6) {
				for (double down = 0; down <= below; down += 0.5) {
					Vec3 part = body.position().add(ahead.x * off - ahead.z * aside, -down, ahead.z * off + ahead.x * aside);
					Vec3 in = part.subtract(sea.scene.start);
					if (Math.abs(in.x) < 16 && Math.abs(in.z) < 16) {
						sea.helper.assertTrue(DeepWater.isWater(sea.level, part), "it is in the rock at " + in + " " + when
								+ ", with its beak at " + body.position().subtract(sea.scene.start));
					}
				}
			}
		}
	}

	/* When it comes */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesOnlyToSwimmersOnDeepOcean(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer player = sea.player;
			sea.swim(player, 0, 0);
			assertRuns(sea, true, "on deep ocean");

			sea.setBiome(Biomes.RIVER);
			assertRuns(sea, false, "in a river");
			sea.setBiome(Biomes.PLAINS);
			assertRuns(sea, false, "in a lake");
			sea.setBiome(Biomes.DEEP_OCEAN);
			int shallow = SURFACE - DEFAULTS.kraken().minDepth();
			sea.fill(0, shallow, 0, 0, shallow, 0, Blocks.STONE);
			assertRuns(sea, false, "over a shallow");
			sea.fill(0, shallow, 0, 0, shallow, 0, Blocks.WATER);
			sea.fill(0, SURFACE + 4, 0, 0, SURFACE + 4, 0, Blocks.STONE);
			assertRuns(sea, false, "in a flooded cave with air in it");
			sea.fill(0, SURFACE + 1, 0, 0, SURFACE + 3, 0, Blocks.WATER);
			assertRuns(sea, false, "in a flooded cave");
			sea.fill(0, SURFACE + 1, 0, 0, SURFACE + 4, 0, Blocks.AIR);
			player.setGameMode(GameType.CREATIVE);
			assertRuns(sea, false, "in creative");
			player.setGameMode(GameType.SURVIVAL);
			KrakenGameTest.inPeaceful(sea, () -> assertRuns(sea, false, "on Peaceful"));
			assertRuns(sea, true, "with all in order again");

			AbstractBoat boat = sea.boatWithPlayer();
			KrakenDirector.setTicksUntilNext(player, 1000);
			assertStands(sea, "in a boat");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(player), 999, "ticks left for the boat, which run there");
			player.stopRiding();
			boat.discard();
			TestPlayers.moveTo(player, sea.scene.start.add(0, 0, 12));
			player.connection.tick();
			assertStands(sea, "on land");
			sea.swim(player, 0, 0);
			assertRuns(sea, true, "back in the water");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(player), 999, "ticks left for a boat, which stand");

			KrakenDirector.setTicksUntilTaken(player, 1);
			sea.tick();
			helper.assertTrue(sea.grab().swimmer() == player, "it should come for them");
			int next = KrakenDirector.ticksUntilTaken(player);
			helper.assertTrue(next >= DEFAULTS.kraken().swimMinSeconds() * TICKS_PER_SECOND
					&& next <= DEFAULTS.kraken().swimMaxSeconds() * TICKS_PER_SECOND, "and the next be drawn, not " + next);
			assertStands(sea, "during it");
			ServerPlayer other = sea.scene.join(sea.scene.start, 1);
			sea.swim(other, 4, 4);
			helper.assertFalse(KrakenDirector.rise(other), "no other should come for one so near");
			KrakenDirector.setTicksUntilTaken(other, 1000);
			KrakenDirector.tick(other);
			helper.assertValueEqual(KrakenDirector.ticksUntilTaken(other), 1000, "ticks left for one near it");
			helper.assertTrue(KrakenDirector.end(player), "it should be ended");
			assertStands(sea, "in the grace after it");
			KrakenDirector.tick(other);
			helper.assertValueEqual(KrakenDirector.ticksUntilTaken(other), 999, "ticks left for the other after it");
		});
	}

	/** Only a boat is a boat. Whoever swims about on the back of an animal is there to be seen as well. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesForOneWhoRidesInTheWaterAndTakesThemOffIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			Nautilus nautilus = EntityTypes.NAUTILUS.create(sea.level, EntitySpawnReason.EVENT);
			nautilus.setNoAi(true);
			nautilus.snapTo(sea.scene.start.add(0, -6, 0));
			sea.level.addFreshEntity(nautilus);
			sea.swim(sea.player, 0, 0);
			helper.assertTrue(sea.player.startRiding(nautilus, true, true), "they should get onto it");
			for (double y : new double[] {-1.2, -6}) {
				nautilus.snapTo(sea.scene.start.add(0, y, 0));
				sea.pass(2);
				KrakenDirector.setTicksUntilTaken(sea.player, 1000);
				for (int i = 0; i < 100; i++) {
					KrakenDirector.tick(sea.player);
				}
				int ran = 1000 - KrakenDirector.ticksUntilTaken(sea.player);
				helper.assertTrue(y < -5 ? ran > 50 && ran < 95 : ran == 100, "at " + y + " the time ran by " + ran);
			}
			nautilus.snapTo(sea.scene.start.add(0, -1.2, 0));
			sea.pass(2);
			KrakenDirector.setTicksUntilTaken(sea.player, 1);
			KrakenDirector.tick(sea.player);
			SwimmerAttack grab = sea.grab();
			sea.pass(DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1);
			helper.assertTrue(sea.player.getVehicle() == nautilus && !grab.isOver(), "they should be warned while they ride");
			sea.pass(1);
			helper.assertFalse(sea.player.isPassenger(), "the tentacle should take them off it");
			helper.assertFalse(grab.isOver(), "and hold them");
			helper.assertFalse(sea.player.startRiding(nautilus, true, true), "and not let them back on");
			sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			helper.assertTrue(sea.passUntil(8, () -> sea.player.getHealth() < 20), "until it bites them");
			assertAt(sea, AT_BEAK, "then");
			helper.assertFalse(nautilus.isRemoved(), "it has no use for the animal");
		});
	}

	/** The game moves whoever gets off, in the same way as chorus fruit does. That is no way out. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void gettingOffAnAnimalInTheWarningDoesNotEndIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			Nautilus nautilus = EntityTypes.NAUTILUS.create(sea.level, EntitySpawnReason.EVENT);
			nautilus.setNoAi(true);
			nautilus.snapTo(sea.scene.start.add(0, -1.2, 0));
			sea.level.addFreshEntity(nautilus);
			sea.swim(sea.player, 0, 0);
			helper.assertTrue(sea.player.startRiding(nautilus, true, true), "they should get onto it");
			SwimmerAttack grab = sea.riseForSwimmer(C);
			sea.pass(40);
			sea.player.stopRiding();
			helper.assertFalse(sea.player.isPassenger(), "they should get off it");
			sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			sea.pass(1);
			helper.assertValueEqual(grab.state().phase(), Phase.STIRRING, "what it does once they are off it");
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds(), () -> grab.state().phase() == Phase.RISING),
					"it should come for them all the same, but " + grab.state());
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesForNobodyWhoRidesAboveTheWater(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			Pig pig = EntityTypes.PIG.create(sea.level, EntitySpawnReason.EVENT);
			pig.setNoAi(true);
			pig.setNoGravity(true);
			pig.snapTo(sea.scene.start.add(0, 4, 0));
			sea.level.addFreshEntity(pig);
			sea.player.startRiding(pig, true, true);
			sea.pass(2);
			assertRuns(sea, false, "for one who rides above it");
		});
	}

	/** Those who swim at the top stand out against the sky. Far down one is found too, but not nearly as soon. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void looksTenTimesAsLongForADiver(GameTestHelper helper) {
		KrakenScene.run(helper, 30, sea -> {
			breatheWater(sea.player);
			sea.swim(sea.player, 0, 0);
			int atTheTop = ticksUntilItComes(sea, 50);
			helper.assertValueEqual(atTheTop, 50, "ticks until it comes for one at the surface");
			// With their eyes at the depth, and below it.
			sea.dive(sea.player, 0, WATERLINE - DEFAULTS.kraken().silhouetteDepth() - sea.player.getEyeHeight(), 0);
			int farDown = ticksUntilItComes(sea, 50);
			helper.assertTrue(farDown >= 490 && farDown <= 501, "it came for a diver after " + farDown);
			sea.dive(sea.player, 0, WATERLINE - 12.5 - sea.player.getEyeHeight(), 0);
			int halfWay = ticksUntilItComes(sea, 55);
			helper.assertTrue(halfWay >= 99 && halfWay <= 101, "it came for one half way down after " + halfWay);
		});
	}

	private static int ticksUntilItComes(KrakenScene sea, int left) {
		KrakenDirector.setTicksUntilTaken(sea.player, left);
		int ticks = 0;
		while (sea.isOver()) {
			sea.helper.assertTrue(ticks++ < 2000, "it should come");
			KrakenDirector.tick(sea.player);
		}
		sea.grab();
		KrakenDirector.end(sea.player);
		while (KrakenDirector.graceLeft(sea.player) > 0) {
			KrakenDirector.tick(sea.player);
		}
		return ticks;
	}


	private static void assertRuns(KrakenScene sea, boolean runs, String when) {
		KrakenDirector.setTicksUntilTaken(sea.player, 1000);
		KrakenDirector.tick(sea.player);
		sea.helper.assertValueEqual(KrakenDirector.ticksUntilTaken(sea.player), runs ? 999 : 1000, "ticks left " + when);
		if (!runs) {
			sea.helper.assertFalse(KrakenDirector.rise(sea.player), "nor should it be called up " + when);
		}
	}

	private static void assertStands(KrakenScene sea, String when) {
		KrakenDirector.setTicksUntilTaken(sea.player, 1000);
		KrakenDirector.tick(sea.player);
		sea.helper.assertValueEqual(KrakenDirector.ticksUntilTaken(sea.player), 1000, "ticks left " + when);
	}

	/* Out of a boat */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesOneWhoJumpsOutOfAGrippedBoat(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(BLUNT);
			sea.pass((C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND + 5);
			breatheWater(sea.player);
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace before");
			double crushBefore = attack.state().crush();
			sea.tentacles().forEach(KrakenTentacleEntity::seeWhatItHolds);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, Vec3.ZERO, true, 2);
			sea.tick();
			sea.tick();
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertValueEqual(KrakenDirector.visits(sea.level).size(), 1, "encounters");
			helper.assertValueEqual(sea.tentacles().size(), C.kraken().tentacles(), "tentacles, and none more");
			List<KrakenTentacleEntity> theirs = sea.tentacles().stream().filter(KrakenTentacleEntity::isForSwimmer).toList();
			helper.assertValueEqual(theirs.size(), 1, "tentacles that are for them");
			assertComesOverFromTheBoat(sea, theirs.getFirst(), boat);
			int left = (int) ((C.kraken().crushSeconds() - crushBefore) * TICKS_PER_SECOND / C.kraken().tentacles());
			sea.pass(left + 2 - COMES_OVER_TICKS);
			helper.assertTrue(boat.isRemoved(), "the boat should be crushed no later than with them in it");
			helper.assertFalse(sea.isOver(), "it should still hold them");
			sea.pass(50);
			helper.assertValueEqual(sea.tentacles().size(), 1, "tentacles once the boat is gone");
			helper.assertValueEqual(sea.shadows().size(), 1, "the body, which has someone at its beak");
			assertAt(sea, AT_BEAK, "at the same beak");
			helper.assertTrue(sea.passUntil(40, () -> !sea.player.isAlive()), "it should eat them");
			sea.tick();
			helper.assertValueEqual(client.corrections, 0, "corrections");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the dead");
			sea.assertNothingLeft("once it ate the one who jumped");
		});
	}

	private static final int COMES_OVER_TICKS = 8;

	/** What is seen of it does not leap from the boat to them. */
	private static void assertComesOverFromTheBoat(KrakenScene sea, KrakenTentacleEntity tentacle, AbstractBoat boat) {
		sea.helper.assertTrue(tentacle.closing(1) > 0.5, "it should have closed on the boat");
		Vec3 toBoat = tentacle.toBoat();
		tentacle.seeWhatItHolds();
		float before = tentacle.towardsSwimmer(1);
		sea.helper.assertTrue(before < 0.3, "it should only just begin to come over, and is at " + before);
		for (int i = 0; i < COMES_OVER_TICKS; i++) {
			sea.tick();
			tentacle.seeWhatItHolds();
			float now = tentacle.towardsSwimmer(1);
			sea.helper.assertTrue(now - before < 0.13, "it went from " + before + " to " + now);
			sea.helper.assertValueEqual(tentacle.toBoat(), toBoat, "where the boat was");
			before = now;
		}
		sea.helper.assertValueEqual(before, 1F, "how far it has come over");
	}

	/** With only the one across the boat from them left, it comes near enough to be cut. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theLastTentacleCanBeCutByOneWhoJumps(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass((C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND);
			KrakenTentacleEntity last = sea.tentacles().getFirst();
			sea.tentacles().stream().filter(tentacle -> tentacle != last).forEach(tentacle -> KrakenGameTest.cut(sea, tentacle));
			Vec3 across = boat.position().subtract(last.position()).multiply(1, 0, 1).normalize().scale(1.6);
			sea.player.stopRiding();
			sea.swim(sea.player, across.x, across.z);
			sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			sea.pass(20);
			helper.assertFalse(boat.isRemoved(), "the boat should be there yet");
			double off = Math.sqrt(last.getBoundingBox().inflate(last.getPickRadius())
					.distanceToSqr(sea.player.getEyePosition()));
			helper.assertTrue(off < sea.player.entityInteractionRange(), "it is " + off + " off");
			KrakenGameTest.cut(sea, last);
			sea.pass(2);
			helper.assertTrue(sea.isOver(), "with that cut, both they and the boat should be free");
			helper.assertFalse(boat.isRemoved(), "the boat should be whole");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesNobodyTwiceInOneEncounter(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(StrangerScene.configWith("""
					{"krakenMinDepth": 6, "krakenSwimTentacleHealth": 1, "krakenCrushSeconds": 120}"""));
			sea.pass(100);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			sea.pass(2);
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertTrue(sea.passUntil(3, () -> {
				sea.tentacles().stream().filter(KrakenTentacleEntity::isForSwimmer)
						.forEach(tentacle -> tentacle.hurtServer(sea.level, sea.player.damageSources().playerAttack(sea.player), 5));
				return attack.swimmers().isEmpty();
			}), "they should cut it");
			sea.board(sea.player, boat);
			sea.pass(2);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			for (int i = 0; i < 40; i++) {
				sea.tick();
				helper.assertValueEqual(attack.swimmers().size(), 0, "those who are taken again");
			}
			helper.assertFalse(boat.isRemoved(), "the boat should be there yet");
		});
	}

	/** They swam away from it until they heard of it, and so are on their way for longer. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoJumpsAndHearsOfItLateIsNotBittenBeforeTheyAreThere(GameTestHelper helper) {
		// Pulled any faster, they would be there by the first bite anyway.
		HorrorConfig eager = StrangerScene.configWith("""
				{"krakenCrushSeconds": 120, "krakenPullSpeed": 0.05}""");
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(eager);
			sea.pass((C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND + 5);
			sea.player.stopRiding();
			sea.dive(sea.player, 1.2, -6, 1.2);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0, 0.28, 0), true, 9);
			sea.pass(2);
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertTrue(sea.passUntil(20, () -> sea.player.getHealth() < 20), "it should bite them");
			double off = Math.sqrt(sea.player.getBoundingBox().distanceToSqr(sea.shadows().getFirst().position()));
			helper.assertTrue(off <= eager.kraken().biteReach() + 0.3, "they are " + off + " from the beak at the first bite");
			helper.assertValueEqual(client.corrections, 0, "corrections");
		});
	}

	/** Else to jump, and get back in, would win the boat a few seconds each time. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void jumpingAndComingBackDoesNotLoosenItsGripOnTheBoat(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			HorrorConfig c = StrangerScene.configWith("{\"krakenMinDepth\": 6, "
					+ "\"krakenCrushSeconds\": 120, \"krakenGripSeconds\": 10, \"krakenTentacles\": 1}");
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(c);
			sea.pass((c.kraken().riseSeconds() + c.kraken().gripSeconds()) * TICKS_PER_SECOND + 5);
			helper.assertValueEqual(sea.tentacles().getFirst().state(), KrakenTentacleEntity.State.GRIPPING, "what it does");
			Vec3 near = sea.tentacles().getFirst().position().subtract(boat.position()).multiply(1, 0, 1).normalize().scale(1.5);
			sea.player.stopRiding();
			sea.swim(sea.player, near.x, near.z);
			sea.pass(20);
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertFalse(sea.player.startRiding(boat, true, true), "they cannot get back in while it holds them");
			// As with an ender pearl thrown at the boat.
			sea.player.teleport(pearl(sea, boat.position().add(0, 1, 0)));
			sea.tick();
			helper.assertValueEqual(attack.swimmers().size(), 0, "those who are held");
			sea.board(sea.player, boat);
			int ticks = 0;
			while (sea.tentacles().stream().noneMatch(one -> one.state() == KrakenTentacleEntity.State.GRIPPING)) {
				sea.tick();
				helper.assertTrue(++ticks < KrakenTentacleEntity.SINK_TICKS + c.kraken().riseSeconds() * TICKS_PER_SECOND + 10,
						"it should grip the boat again as soon as it is up");
			}
			helper.assertFalse(attack.isOver(), "the boat should be held");
			KrakenDirector.end(attack);
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of one who slipped out of its hold");
		});
	}

	private static TeleportTransition pearl(KrakenScene sea, Vec3 to) {
		return new TeleportTransition(sea.level, to, Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoLeftTheBoatInTheWarningIsNotTaken(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.rise(C);
			sea.pass(20);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			helper.assertValueEqual(attack.swimmers().size(), 0, "those who are taken");
		});
	}

	/* Leaving it the unplanned way */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerDies(GameTestHelper helper) {
		lost(helper, sea -> sea.player.hurtServer(sea.level, sea.player.damageSources().drown(), 1000), false);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerLogsOut(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			sea.pass(20);
			leaveAndComeBack(sea, 0);
		});
	}

	/** It would be a cheap way out of being eaten. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerLogsOutAsItBitesThem(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			helper.assertTrue(sea.passUntil(6, () -> sea.player.getHealth() < 20), "it should bite them");
			leaveAndComeBack(sea, 0);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerLogsOutInTheWarning(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.riseForSwimmer(C);
			sea.pass(40);
			leaveAndComeBack(sea, C.kraken().graceSeconds() * TICKS_PER_SECOND);
		});
	}

	private static void leaveAndComeBack(KrakenScene sea, int grace) {
		TestPlayers.leave(sea.player);
		sea.tick();
		sea.assertNothingLeft("with the swimmer gone");
		assertGraceOnReturn(sea, grace);
	}

	private static void assertGraceOnReturn(KrakenScene sea, int grace) {
		ServerPlayer back = TestPlayers.join(sea.helper, sea.player.getGameProfile());
		try {
			sea.helper.assertValueEqual(KrakenDirector.graceLeft(back), grace, "grace on their return");
		} finally {
			TestPlayers.leave(back);
		}
	}

	/** While the kraken still holds the boat that they jumped out of. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoJumpedAndLogsOutWhileHeldIsNotSpared(GameTestHelper helper) {
		leavesAfterJumping(helper, sea -> { });
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoJumpedAndWasEatenIsNotSparedOnLoggingOut(GameTestHelper helper) {
		leavesAfterJumping(helper, sea -> {
			sea.player.hurtServer(sea.level, sea.player.damageSources().source(SwimmerAttack.BEAK), 1000);
			helper.assertFalse(sea.player.isAlive(), "they should be dead");
			sea.tick();
		});
	}

	private static void leavesAfterJumping(GameTestHelper helper, Consumer<KrakenScene> before) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			sea.pass((C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND + 5);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			sea.swimBy(sea.player, Vec3.ZERO, true, 0);
			sea.pass(20);
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			before.accept(sea);
			helper.assertFalse(boat.isRemoved(), "the boat should be there yet");
			TestPlayers.leave(sea.player);
			ServerPlayer back = TestPlayers.join(helper, sea.player.getGameProfile());
			try {
				helper.assertValueEqual(KrakenDirector.graceLeft(back), 0, "grace on their return");
				sea.pass(1);
				KrakenDirector.visits(sea.level).forEach(KrakenDirector::end);
				helper.assertValueEqual(KrakenDirector.graceLeft(back), 0, "grace once the boat is free");
			} finally {
				TestPlayers.leave(back);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerIsTeleportedAsItBitesThem(GameTestHelper helper) {
		lost(helper, sea -> {
			helper.assertTrue(sea.passUntil(6, () -> sea.player.getHealth() < 20), "it should bite them");
			sea.command("tp %s ~3 ~1 ~".formatted(sea.player.getGameProfile().name()));
		}, true);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerGoesToAnotherDimension(GameTestHelper helper) {
		lost(helper, sea -> {
			ServerLevel nether = sea.level.getServer().getLevel(Level.NETHER);
			sea.player.teleportTo(nether, 0.5, 100, 0.5, Set.of(), 0, 0, true);
		});
	}

	/** Even if it is only a little way, and into the same water. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerIsTeleported(GameTestHelper helper) {
		lost(helper, sea -> {
			Vec3 to = sea.scene.start.add(3, TREADING, 0);
			sea.command("tp %s %s %s %s".formatted(sea.player.getGameProfile().name(), to.x, to.y, to.z));
			helper.assertTrue(sea.player.position().closerThan(to, 0.1), "they should be there");
		});
	}

	/** They are out of its hold, but have not broken it, so it may come for them again. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void chorusFruitEndsItWithoutGrace(GameTestHelper helper) {
		lost(helper, sea -> sea.player.teleportTo(sea.scene.start.x + 3, sea.scene.start.y + TREADING, sea.scene.start.z), false);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anEnderPearlEndsItWithoutGrace(GameTestHelper helper) {
		lost(helper, sea -> sea.player.teleport(pearl(sea, sea.scene.start.add(3, TREADING, 0))), false);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsForASwimmerWhenTheGameTurnsPeaceful(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			KrakenGameTest.inPeaceful(sea, () -> {
				sea.tick();
				helper.assertTrue(sea.isOver(), "it should be over");
			});
		});
	}

	private static void lost(GameTestHelper helper, Consumer<KrakenScene> lose) {
		lost(helper, lose, true);
	}

	/** @param grace whether they are then left alone for a while */
	private static void lost(GameTestHelper helper, Consumer<KrakenScene> lose, boolean grace) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.pull(C);
			sea.pass(20);
			helper.assertTrue(height(sea) < TREADING, "they should be on the way down");
			helper.assertTrue(sea.client.hold.holds(), "their client should know that it holds them");
			lose.accept(sea);
			Vec3 there = sea.player.position();
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.SWIMMER_GONE, "how it ended");
			if (grace) {
				assertGraceBegan(sea, sea.player);
			} else {
				helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace");
			}
			helper.assertTrue(sea.player.position().closerThan(there, 0.3), "they should not be moved any more");
			assertToldThatTheyAreFree(sea);
			sea.assertNothingLeft("with the swimmer lost");
		});
	}

	private static void assertToldThatTheyAreFree(KrakenScene sea) {
		sea.helper.assertFalse(sea.client.hold.holds(), "their client should be told that they are free");
	}

	/* What is seen of it */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itWearsOnTheMind(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.swim(sea.player, 0, 0);
			KrakenGameTest.sanityLostInASecond(sea.player);
			double before = KrakenGameTest.sanityLostInASecond(sea.player);
			sea.pull(DEFAULTS);
			sea.pass(20);
			helper.assertTrue(KrakenGameTest.sanityLostInASecond(sea.player) > before, "the sight should wear on them");
		});
	}

	/** What can be struck of it reaches from the crown to the swimmer, for clients as well. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void canBeStruckFromTheCrownToTheSwimmer(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.pull(DEFAULTS);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			for (int i = 0; i < 60; i += 10) {
				sea.pass(i == 0 ? 2 : 10);
				AABB box = tentacle.getBoundingBox();
				double beak = sea.scene.start.y + BEAK_HIGH;
				double waist = sea.player.getY() + TentaclePlace.WAIST;
				helper.assertTrue(Math.abs(box.minY - beak) < 0.1, "its foot is at " + box.minY + " and not at " + beak);
				helper.assertTrue(Math.abs(box.maxY - Math.max(waist, beak + 3)) < 0.3, "its top is at " + box.maxY + " and not at " + waist);
				helper.assertTrue(tentacle.swimmer(1).equals(sea.player.position()), "it should be seen to lie on them");
				KrakenTentacleEntity seen = ModEntities.KRAKEN_TENTACLE.create(sea.level, EntitySpawnReason.EVENT);
				seen.setPos(tentacle.position());
				seen.getEntityData().assignValues(tentacle.getEntityData().getNonDefaultValues());
				helper.assertValueEqual(seen.getBoundingBox(), box, "what a client takes it to be");
				helper.assertTrue(seen.crown(1).equals(sea.shadows().getFirst().position()), "where a client sees it grow from");
			}
		});
	}
}
