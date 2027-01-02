package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenGameTest.C;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenGameTest.assertGraceBegan;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.TREADING;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Tests of the kraken with those who swim, on the same pools as for boats. */
public class KrakenSwimGameTest {
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig DEFAULTS = EldritchHorror.config();
	private static final int DEEP = 21;
	private static final int POOL = 8;
	/** How high the surface is above the place that the player stands in at first. */
	private static final double WATERLINE = SURFACE + 8.0 / 9;
	private static final double BOTTOM = WATERLINE - DEFAULTS.krakenPullDepth();

	/** How high the player's feet are, as places in a scene are given. */
	private static double height(KrakenScene sea) {
		return sea.player.getY() - sea.scene.start.y;
	}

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
	public void warnsASwimmerThenPullsThemDownAndLetsGo(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			breatheWater(sea.player);
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, Vec3.ZERO, true, 5);
			for (int i = 0; i < DEFAULTS.krakenStirSeconds() * TICKS_PER_SECOND - 1; i++) {
				sea.tick();
				helper.assertValueEqual(sea.shadows().size(), 1, "shadows while it stirs");
				helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles while it stirs");
			}
			helper.assertTrue(sea.soundsSentTo(sea.player).contains(ModSounds.KRAKEN_RUMBLE.value()), "it should be heard");
			assertAt(sea, TREADING, "after the warning");

			sea.pass(2);
			helper.assertValueEqual(sea.tentacles().size(), 1, "tentacles");
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			double beside = tentacle.position().subtract(sea.player.position()).horizontalDistance();
			helper.assertTrue(Math.abs(beside - DEFAULTS.krakenRingRadius()) < 0.01, "it rose " + beside + " off");
			helper.assertTrue(sea.soundsSentTo(sea.player).contains(ModSounds.KRAKEN_RISE.value()), "that should be heard");
			sea.pass(DEFAULTS.krakenRiseSeconds() * TICKS_PER_SECOND - 2);
			assertAt(sea, TREADING, "until it grips");

			// As long as the way takes, and a little for the slow connection.
			sea.pass((int) ((TREADING - BOTTOM) / DEFAULTS.krakenPullSpeed()) + 14);
			assertAt(sea, BOTTOM, "once pulled down");
			helper.assertValueEqual(tentacle.state(), KrakenTentacleEntity.State.GRIPPING, "what it does");
			helper.assertTrue(tentacle.toSwimmer(1).add(tentacle.position()).closerThan(sea.player.position(), 0.01),
					"its end should be seen to go for them");
			helper.assertValueEqual(tentacle.rootless(1), 0F, "how much of its root is drawn in over the body");
			helper.assertTrue(tentacle.boatPosition().closerThan(sea.player.position(), 0.6), "it should bend towards them");
			while (!grab.isOver()) {
				assertAt(sea, BOTTOM, "while it holds them");
				sea.tick();
			}
			helper.assertValueEqual(grab.state().end(), End.LET_GO, "how it ended");
			helper.assertValueEqual(client.corrections, 0, "how often a client that does as told was put back");
			helper.assertValueEqual(sea.player.getHealth(), sea.player.getMaxHealth(), "health");
			int grace = KrakenDirector.graceLeft(sea.player);
			helper.assertTrue(grace > DEFAULTS.krakenGraceSeconds() * TICKS_PER_SECOND - 5, "grace, and not " + grace);

			client.step = new Vec3(0, 0.2, 0);
			sea.pass(60);
			helper.assertTrue(height(sea) > BOTTOM + 8, "they should be free to swim up, and are at " + height(sea));
			client.step = Vec3.ZERO;
			sea.assertNothingLeft("once it let go");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void holdsForAsLongAsSet(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			breatheWater(sea.player);
			SwimmerAttack grab = sea.pull(C);
			sea.player.setAirSupply(10);
			sea.pass(C.krakenHoldSeconds() * TICKS_PER_SECOND - 1);
			helper.assertFalse(grab.isOver(), "it should not let go sooner");
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.LET_GO, "how it ended");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void letsGoOfOneWhoHasNoAirLeft(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			SwimmerAttack grab = sea.pull(C);
			sea.pass(20);
			sea.player.setAirSupply(50);
			sea.pass(40);
			helper.assertFalse(grab.isOver(), "it should hold them while they have air");
			helper.assertTrue(sea.passUntil(2, grab::isOver), "it should let go once they have none");
			helper.assertValueEqual(grab.state().end(), End.LET_GO, "how it ended");
			int air = sea.player.getAirSupply();
			helper.assertTrue(air <= 0 && air >= -1, "it should be at once, and not with " + air);
			helper.assertValueEqual(sea.player.getHealth(), sea.player.getMaxHealth(), "health");
			assertGraceBegan(sea, sea.player);
		});
	}

	/** Else the air of a held player would run down, and nothing could free them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void letsGoWhileTheGameIsFrozen(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			freezeForATick(sea);
			helper.assertTrue(sea.isOver(), "it should be over");
			sea.pass(1);
			assertToldThatTheyAreFree(sea);
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("once frozen");

			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			freezeForATick(sea);
			helper.assertValueEqual(attack.state().phase(), Phase.RISING, "what becomes of one for a boat");
			helper.assertFalse(boat.isRemoved(), "the boat should be there");
		});
	}

	private static void freezeForATick(KrakenScene sea) {
		TickRateManager rate = sea.level.tickRateManager();
		rate.setFrozen(true);
		// It heeds that from its own next tick on.
		rate.tick();
		try {
			KrakenDirector.tickLevel(sea.level);
		} finally {
			rate.setFrozen(false);
			rate.tick();
		}
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void reachingTheShallowsInTheWarningEndsIt(GameTestHelper helper) {
		KrakenScene.run(helper, 20, POOL, sea -> {
			sea.fill(8, SURFACE - POOL + 1, -8, 20, SURFACE - 3, 8, Blocks.STONE);
			SwimmerAttack grab = sea.riseForSwimmer(C);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0.15, 0, 0), true, 2);
			helper.assertTrue(sea.passUntil(C.krakenStirSeconds(), grab::isOver), "it should be over once in the shallows");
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

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void gettingOutInTheWarningEndsIt(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			for (Consumer<ServerPlayer> out : List.<Consumer<ServerPlayer>>of(
					player -> TestPlayers.moveTo(player, sea.scene.start.add(0, 0, 12)),
					player -> sea.board(player, sea.boat(EntityTypes.OAK_BOAT, 0, 2)))) {
				SwimmerAttack grab = sea.riseForSwimmer(C);
				sea.pass(40);
				out.accept(sea.player);
				helper.assertTrue(sea.passUntil(2, grab::isOver), "it should be over once out of the water");
				sea.assertNothingLeft("with the swimmer out of the water");
				sea.player.stopRiding();
			}
		});
	}

	/* Ways out */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void cuttingItFreesThem(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenTendonMin": 1, "krakenTendonMax": 2, "krakenGraceSeconds": 60}"""));
			sea.pass(70);
			assertAt(sea, BOTTOM, "once pulled down");
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			strikeUntilCut(sea, sea.player, tentacle, grab);
			helper.assertValueEqual(grab.state().end(), End.CUT, "how it ended");
			assertAt(sea, BOTTOM, "when released");
			assertGraceBegan(sea, sea.player);
			int tendons = KrakenGameTest.items(sea, ModItems.KRAKEN_TENDON);
			helper.assertTrue(tendons >= 1 && tendons <= 2, tendons + " tendons were dropped");
			sea.client.step = new Vec3(0, 0.2, 0);
			sea.pass(40);
			helper.assertValueEqual(sea.client.corrections, 0, "corrections");
			helper.assertTrue(height(sea) > BOTTOM + 7, "they should be free to swim up");
			sea.client.step = Vec3.ZERO;
			sea.assertNothingLeft("once cut");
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

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFriendInABoatCanCutIt(GameTestHelper helper) {
		cutByAFriend(helper, DEEP, DEFAULTS);
	}

	/** So deep that the game does not look for it from the surface by itself. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFriendInABoatCanCutOneThatHoldsSomeoneFarDown(GameTestHelper helper) {
		cutByAFriend(helper, 36, StrangerScene.configWith("""
				{"krakenPullDepth": 32, "krakenPullSpeed": 1}"""));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneHeldFarDownCanCutIt(GameTestHelper helper) {
		KrakenScene.run(helper, 36, sea -> {
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			SwimmerAttack grab = sea.pull(StrangerScene.configWith("""
					{"krakenPullDepth": 32, "krakenPullSpeed": 1}"""));
			sea.pass(70);
			strikeUntilCut(sea, sea.player, sea.tentacles().getFirst(), grab);
		});
	}

	private static void cutByAFriend(GameTestHelper helper, int depth, HorrorConfig c) {
		KrakenScene.run(helper, depth, sea -> {
			ServerPlayer friend = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			sea.pull(c);
			sea.pass(70);
			assertAt(sea, WATERLINE - c.krakenPullDepth(), "once pulled down");
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			Vec3 at = tentacle.position().subtract(sea.scene.start);
			sea.board(friend, sea.boat(EntityTypes.OAK_BOAT, at.x * 0.6, at.z * 0.6));
			helper.assertValueEqual(KrakenDirector.visits(sea.level).size(), 1, "encounters");
			friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_AXE));
			strikeUntilCut(sea, friend, tentacle, sea.grab());
			helper.assertValueEqual(KrakenDirector.graceLeft(friend), 0, "grace of the friend");
		});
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

	private static void ignores(GameTestHelper helper, Vec3 step, boolean turns) {
		KrakenScene.run(helper, DEEP, sea -> {
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			sea.pass(DEFAULTS.krakenStirSeconds() * TICKS_PER_SECOND);
			helper.assertValueEqual(grab.state().phase(), Phase.RISING, "phase");
			breatheWater(sea.player);
			Vec3 start = sea.player.position();
			sea.swimBy(sea.player, step, false, 0).turns = turns;
			sea.pass(DEFAULTS.krakenRiseSeconds() * TICKS_PER_SECOND);
			for (int i = 0; i < DEFAULTS.krakenHoldSeconds() * TICKS_PER_SECOND - 1; i++) {
				sea.tick();
				helper.assertFalse(grab.isOver(), "it should not lose them");
				helper.assertTrue(sea.player.position().subtract(start).horizontalDistance() <= 0.5, "they got aside");
				// A second later than one who does as told.
				double highest = Math.max(BOTTOM, TREADING - DEFAULTS.krakenPullSpeed() * Math.max(0, i - 20)) + 0.51;
				helper.assertTrue(height(sea) <= highest, "after " + i + " ticks they were at " + height(sea)
						+ ", above " + highest);
			}
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.LET_GO, "how it ended");
		});
	}

	/* Where it takes them */

	/** The kraken takes what swims at the top, and leaves those alone who look about on the sea bed. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leavesDiversAlone(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.dive(sea.player, 0, BOTTOM - 0.05, 0);
			assertRuns(sea, false, "below the depth that it pulls to");
			sea.dive(sea.player, 0, BOTTOM + 0.05, 0);
			assertRuns(sea, true, "above it");

			breatheWater(sea.player);
			helper.assertTrue(KrakenDirector.rise(sea.player), "it should come");
			SwimmerAttack grab = sea.grab();
			sea.pass(40);
			sea.dive(sea.player, 0, BOTTOM - 2, 0);
			helper.assertTrue(sea.passUntil(2, grab::isOver), "diving in the warning should end it");
			sea.assertNothingLeft("with the swimmer far down");
		});
	}

	/** One who is on their way down goes on until their client hears of it, and is not brought back up. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void liftsNobody(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (double from : new double[] {TREADING, -4, BOTTOM + 0.3}) {
				breatheWater(sea.player);
				sea.dive(sea.player, 0, from, 0);
				helper.assertTrue(KrakenDirector.rise(sea.player), "it should come");
				SwimmerAttack grab = sea.grab();
				sea.pass(DEFAULTS.krakenStirSeconds() * TICKS_PER_SECOND - 1);
				KrakenScene.Swimmer client = sea.swimBy(sea.player, new Vec3(0, -0.15, 0), true, 5);
				double before = height(sea);
				for (int i = 0; i < 120; i++) {
					sea.tick();
					helper.assertTrue(height(sea) <= before + 1e-6, "they were lifted from " + before + " to " + height(sea));
					before = height(sea);
				}
				helper.assertFalse(grab.isOver(), "it should hold them");
				helper.assertValueEqual(client.corrections, 0, "corrections");
				helper.assertTrue(before <= BOTTOM + 0.05, "they should be down, and are at " + before);
				client.step = Vec3.ZERO;
				KrakenDirector.end(grab);
				sea.pass(40);
				sea.stop(client);
			}
		});
	}

	/** With rock on three sides. Whichever way the tentacle comes, they must be able to strike it. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesWhereTheSwimmerCanStrikeIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.fill(2, SURFACE - DEEP + 1, -8, 2, SURFACE - 4, 8, Blocks.STONE);
			sea.fill(-8, SURFACE - DEEP + 1, -3, 1, SURFACE - 4, -3, Blocks.STONE);
			sea.fill(-8, SURFACE - DEEP + 1, 3, 1, SURFACE - 4, 3, Blocks.STONE);
			breatheWater(sea.player);
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			for (int i = 0; i < 5; i++) {
				SwimmerAttack grab = sea.pull(DEFAULTS);
				sea.pass(70);
				assertAt(sea, BOTTOM, "once pulled down");
				strikeUntilCut(sea, sea.player, sea.tentacles().getFirst(), grab);
				sea.pass(50);
				sea.stop(sea.client);
			}
		});
	}

	/** Above a shaft in a shallow bed, where the tentacle would have to go down through the rock. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void doesNotComeThroughRock(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			shaft(sea);
			SwimmerAttack grab = sea.riseForSwimmer(DEFAULTS);
			sea.pass(DEFAULTS.krakenStirSeconds() * TICKS_PER_SECOND + 1);
			helper.assertTrue(grab.isOver(), "it has no way to come");
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace, as nothing came of it");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesNobodyOutOfABoatThroughRock(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			shaft(sea);
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			sea.pass(60);
			sea.player.stopRiding();
			sea.swim(sea.player, 1, 1);
			helper.assertTrue(sea.passUntil(20, () -> {
				helper.assertValueEqual(attack.swimmers().size(), 0, "those who are taken");
				return boat.isRemoved();
			}), "the boat should be crushed all the same");
		});
	}

	/** Leaves water of any depth only within 1 block of the middle, and 5 blocks of it elsewhere. */
	private static void shaft(KrakenScene sea) {
		int bottom = SURFACE - DEEP + 1;
		int top = SURFACE - 5;
		sea.fill(-8, bottom, -8, -2, top, 8, Blocks.STONE);
		sea.fill(2, bottom, -8, 8, top, 8, Blocks.STONE);
		sea.fill(-1, bottom, -8, 1, top, -2, Blocks.STONE);
		sea.fill(-1, bottom, 2, 1, top, 8, Blocks.STONE);
	}

	/* Not into the floor */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void isNotPulledIntoTheFloor(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			sea.pass(100);
			assertAt(sea, SURFACE - POOL + 2, "a block above the floor");
			KrakenDirector.end(sea.grab());
			sea.pass(30);

			// Under one shoulder only.
			sea.fill(1, SURFACE - POOL + 1, -1, 1, SURFACE - 3, 1, Blocks.STONE);
			sea.player.teleportTo(sea.scene.start.x + 0.4, sea.scene.start.y + TREADING, sea.scene.start.z);
			sea.tick();
			helper.assertTrue(KrakenDirector.rise(sea.player, C), "it should come");
			sea.pass((C.krakenStirSeconds() + C.krakenRiseSeconds() + 5) * TICKS_PER_SECOND);
			assertAt(sea, SURFACE - 1, "a block above the ledge");
			helper.assertTrue(sea.level.noCollision(sea.player), "they should not be in the stone");
		});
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
			int shallow = SURFACE - DEFAULTS.krakenMinDepth();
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
			helper.assertTrue(next >= DEFAULTS.krakenSwimMinSeconds() * TICKS_PER_SECOND
					&& next <= DEFAULTS.krakenSwimMaxSeconds() * TICKS_PER_SECOND, "and the next be drawn, not " + next);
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
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			sea.pass((C.krakenRiseSeconds() + C.krakenGripSeconds()) * TICKS_PER_SECOND + 5);
			breatheWater(sea.player);
			double crushBefore = attack.state().crush();
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			KrakenScene.Swimmer client = sea.swimBy(sea.player, Vec3.ZERO, true, 2);
			sea.tick();
			sea.tick();
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertValueEqual(KrakenDirector.visits(sea.level).size(), 1, "encounters");
			helper.assertValueEqual(sea.tentacles().size(), C.krakenTentacles(), "tentacles, and none more");
			List<KrakenTentacleEntity> theirs = sea.tentacles().stream().filter(KrakenTentacleEntity::isForSwimmer).toList();
			helper.assertValueEqual(theirs.size(), 1, "tentacles that are for them");
			assertComesOverFromTheBoat(sea, theirs.getFirst(), boat);
			int left = (int) ((C.krakenCrushSeconds() - crushBefore) * TICKS_PER_SECOND / C.krakenTentacles());
			sea.pass(left + 2 - COMES_OVER_TICKS);
			helper.assertTrue(boat.isRemoved(), "the boat should be crushed no later than with them in it");
			helper.assertFalse(sea.isOver(), "it should still hold them");
			sea.pass(20);
			helper.assertValueEqual(sea.tentacles().size(), 1, "tentacles once the boat is gone");
			assertAt(sea, SURFACE - POOL + 2, "pulled down");
			helper.assertTrue(sea.passUntil(C.krakenHoldSeconds(), sea::isOver), "it should let go");
			helper.assertValueEqual(client.corrections, 0, "corrections");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("once it let go of the one who jumped");
		});
	}

	private static final int COMES_OVER_TICKS = 8;

	/** What is seen of it does not leap from the boat to them. */
	private static void assertComesOverFromTheBoat(KrakenScene sea, KrakenTentacleEntity tentacle, AbstractBoat boat) {
		sea.helper.assertTrue(tentacle.closing(1) > 0.5, "it should have closed on the boat");
		Vec3 toBoat = tentacle.toBoat();
		float before = tentacle.towardsSwimmer(1);
		sea.helper.assertTrue(before < 0.3, "it should only just begin to come over, and is at " + before);
		for (int i = 0; i < COMES_OVER_TICKS; i++) {
			sea.tick();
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
			sea.pass((C.krakenRiseSeconds() + C.krakenGripSeconds()) * TICKS_PER_SECOND);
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
					{"krakenMinDepth": 6, "krakenHoldSeconds": 1, "krakenCrushSeconds": 120}"""));
			sea.pass(100);
			sea.player.stopRiding();
			sea.swim(sea.player, 1.2, 1.2);
			sea.pass(2);
			helper.assertValueEqual(attack.swimmers().size(), 1, "those who are taken");
			helper.assertTrue(sea.passUntil(3, () -> attack.swimmers().isEmpty()), "it should let go");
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
		lost(helper, sea -> sea.player.hurtServer(sea.level, sea.player.damageSources().drown(), 1000));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerLogsOut(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.pull(C);
			sea.pass(20);
			TestPlayers.leave(sea.player);
			sea.tick();
			sea.assertNothingLeft("with the swimmer gone");
			ServerPlayer back = TestPlayers.join(helper, sea.player.getGameProfile());
			try {
				assertGraceBegan(sea, back);
			} finally {
				TestPlayers.leave(back);
			}
		});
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

	/** As with chorus fruit. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheGameItselfMovesTheSwimmer(GameTestHelper helper) {
		lost(helper, sea -> sea.player.teleportTo(sea.scene.start.x + 3, sea.scene.start.y + TREADING, sea.scene.start.z));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheSwimmerIsTakenOutOfTheWater(GameTestHelper helper) {
		lost(helper, sea -> sea.board(sea.player, sea.boat(EntityTypes.OAK_BOAT, 0, 4)));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheWaterIsTakenAway(GameTestHelper helper) {
		lost(helper, sea -> sea.fill(-1, SURFACE - POOL + 1, -1, 1, SURFACE, 1, Blocks.AIR));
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
		KrakenScene.run(helper, POOL, sea -> {
			SwimmerAttack grab = sea.pull(C);
			sea.pass(20);
			helper.assertTrue(height(sea) < TREADING, "they should be on the way down");
			helper.assertTrue(sea.client.hold.holds(), "their client should know that it holds them");
			lose.accept(sea);
			Vec3 there = sea.player.position();
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.SWIMMER_GONE, "how it ended");
			assertGraceBegan(sea, sea.player);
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

	/** What can be struck of it reaches from the swimmer to the surface, for clients as well. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void clientsKnowHowHighItStands(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.pull(DEFAULTS);
			sea.pass(70);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			helper.assertTrue(Math.abs(tentacle.getBoundingBox().maxY - sea.scene.start.y - WATERLINE) < 0.01, "its top");
			helper.assertTrue(tentacle.getY() < sea.player.getEyeY(), "its foot");
			KrakenTentacleEntity seen = ModEntities.KRAKEN_TENTACLE.create(sea.level, EntitySpawnReason.EVENT);
			seen.setPos(tentacle.position());
			seen.getEntityData().assignValues(tentacle.getEntityData().getNonDefaultValues());
			helper.assertValueEqual(seen.getBoundingBox(), tentacle.getBoundingBox(), "what a client takes it to be");
		});
	}
}
