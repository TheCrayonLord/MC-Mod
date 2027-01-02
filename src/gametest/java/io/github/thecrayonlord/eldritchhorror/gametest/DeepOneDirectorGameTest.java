package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.DeepOneScene.GROUND;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.DAWN;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.configWith;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.DeepOneRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.Shoreline;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tests of when Deep Ones come ashore, how many, and for whom, and of the grudge they bear those who kill them. */
public class DeepOneDirectorGameTest {
	private static final int TIMEOUT = 2000;
	private static final HorrorConfig CONFIG = EldritchHorror.config();
	private static final long DAY_LENGTH = 24000;
	private static final long NIGHT_TIME = 15000;
	/** More ticks than what was seen of the shore is remembered for. */
	private static final int SHORE_FORGOTTEN = 25;

	/** Wide water 18 blocks south of the player, out of which Deep Ones can come, and a player at the first stage for it. */
	private static void byTheBay(DeepOneScene scene) {
		scene.pool(-16, 18, 16, 45, 3);
		GauntScene.setStage(scene.player, CONFIG.deepOne().fromStage());
	}

	/** Makes the next raid on the player due, and lets one tick pass for their countdown. */
	private static void fallDue(ServerPlayer player) {
		DeepOneDirector.setTicksUntilNext(player, 1);
		DeepOneDirector.tick(player);
	}

	private static void sendAway(DeepOneScene scene) {
		scene.deepOnes().forEach(Entity::discard);
	}

	/** How many come in each of several raids. */
	private static Set<Integer> raidSizes(DeepOneScene scene, HorrorConfig c) {
		Set<Integer> sizes = new HashSet<>();
		for (int i = 0; i < 40; i++) {
			int came = DeepOneDirector.raid(scene.player, c);
			scene.helper.assertValueEqual(scene.deepOnes().size(), came, "Deep Ones about");
			sizes.add(came);
			sendAway(scene);
		}
		return sizes;
	}

	private static Set<Integer> between(int min, int max) {
		return IntStream.rangeClosed(min, max).boxed().collect(Collectors.toSet());
	}

	private static void assertDrawn(GameTestHelper helper, ServerPlayer player) {
		int ticks = DeepOneDirector.ticksUntilNext(player);
		helper.assertTrue(ticks >= CONFIG.deepOne().minSeconds() * TICKS_PER_SECOND
				&& ticks <= CONFIG.deepOne().maxSeconds() * TICKS_PER_SECOND, "ticks until the next: " + ticks);
	}

	/* Raids */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aGroupComesOutOfTheWater(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			DeepOneDirector.setTicksUntilNext(scene.player, 3);
			DeepOneDirector.tick(scene.player);
			DeepOneDirector.tick(scene.player);
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones before the raid is due");
			DeepOneDirector.tick(scene.player);
			List<DeepOneEntity> group = scene.deepOnes();
			helper.assertTrue(group.size() >= CONFIG.deepOne().groupMin() && group.size() <= CONFIG.deepOne().groupMax(),
					"Deep Ones that came: " + group.size());
			assertDrawn(helper, scene.player);

			BlockPos home = group.getFirst().homeWater();
			helper.assertTrue(Shoreline.isShoreWater(scene.level, home, CONFIG), "their water should be shore water");
			for (DeepOneEntity deepOne : group) {
				helper.assertValueEqual(deepOne.homeWater(), home, "the water of each");
				helper.assertTrue(deepOne.getTarget() == scene.player, "each should be after the player");
				helper.assertTrue(isWater(scene, deepOne.blockPosition()) && isWater(scene, deepOne.blockPosition().above()),
						"each should be under water");
			}
			helper.assertValueEqual(group.stream().map(Entity::blockPosition).distinct().count(), (long) group.size(),
					"places they came out at");
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(40, () -> scene.player.getHealth() < health), "they should reach the player");
		});
	}

	private static boolean isWater(DeepOneScene scene, BlockPos pos) {
		return scene.level.getFluidState(pos).is(FluidTags.WATER);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void moreComeInLaterStages(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			GauntScene.setStage(scene.player, CONFIG.deepOne().raidFromStage() - 1);
			helper.assertValueEqual(raidSizes(scene, CONFIG), between(CONFIG.deepOne().groupMin(), CONFIG.deepOne().groupMax()),
					"sizes of groups");
			GauntScene.setStage(scene.player, CONFIG.deepOne().raidFromStage());
			helper.assertValueEqual(raidSizes(scene, CONFIG), between(CONFIG.deepOne().raidMin(), CONFIG.deepOne().raidMax()),
					"sizes of raids");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void countdownStandsStillWhileNoRaidCouldCome(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			ServerPlayer player = scene.player;
			byTheBay(scene);
			assertRuns(scene, true, "by the shore at night, at the first stage for it");
			helper.setTime(DAWN);
			assertRuns(scene, false, "by day");
			helper.setTime(NIGHT_TIME);
			GauntScene.setStage(player, CONFIG.deepOne().fromStage() - 1);
			assertRuns(scene, false, "at too low a stage");
			GauntScene.setStage(player, CONFIG.deepOne().fromStage());
			player.setGameMode(GameType.CREATIVE);
			assertRuns(scene, false, "in creative");
			player.setGameMode(GameType.SPECTATOR);
			assertRuns(scene, false, "as a spectator");
			player.setGameMode(GameType.SURVIVAL);

			BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
			scene.scene.set(scene.at(0, 0, 1), bed.setValue(BedBlock.PART, BedPart.FOOT));
			scene.scene.set(scene.at(0, 0, 0), bed.setValue(BedBlock.PART, BedPart.HEAD));
			helper.assertTrue(player.startSleeping(scene.at(0, 0, 0)), "the player should fall asleep");
			assertRuns(scene, false, "while asleep");
			player.stopSleepInBed(true, false);
			TestPlayers.moveTo(player, scene.scene.start);
			assertRuns(scene, true, "once awake");

			NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(scene.level, EntitySpawnReason.EVENT);
			gaunt.snapTo(scene.spot(0, 1, 0));
			scene.level.addFreshEntity(gaunt);
			helper.assertTrue(player.startRiding(gaunt, true, false), "the player should be carried");
			assertRuns(scene, false, "while carried");
			player.stopRiding();
			gaunt.discard();

			TestPlayers.moveTo(player, scene.spot(0, 0, -30));
			assertRuns(scene, false, "far from water");
			TestPlayers.moveTo(player, scene.scene.start);
			assertRuns(scene, true, "back by the shore");

			Difficulty before = scene.level.getDifficulty();
			try {
				scene.level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
				assertRuns(scene, false, "on Peaceful");
			} finally {
				scene.level.getServer().setDifficulty(before, true);
			}
			helper.assertValueEqual(ScreecherDirector.startVisit(scene.level.getServer(), player),
					ScreecherDirector.Start.STARTED, "the visit");
			assertRuns(scene, false, "while the screecher is coming");
			ScreecherDirector.dismiss(scene.level.getServer());
			player.setHealth(0);
			assertRuns(scene, false, "when dead");
		});
	}

	/** Also that no raid comes if one is due while the countdown stands still. */
	private static void assertRuns(DeepOneScene scene, boolean runs, String when) {
		ServerPlayer player = scene.player;
		DeepOneDirector.setTicksUntilNext(player, 1000);
		for (int i = 0; i < SHORE_FORGOTTEN; i++) {
			DeepOneDirector.tick(player);
		}
		DeepOneDirector.setTicksUntilNext(player, 100);
		DeepOneDirector.tick(player);
		scene.helper.assertValueEqual(DeepOneDirector.ticksUntilNext(player), runs ? 99 : 100, "ticks left " + when);
		fallDue(player);
		scene.helper.assertTrue(scene.deepOnes().isEmpty() != runs, "Deep Ones " + when + ": " + scene.deepOnes().size());
		sendAway(scene);
	}

	/** What is remembered of the shore must not bring a raid on a player who is long gone. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noRaidOnOneWhoHasJustLeftTheShore(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			DeepOneDirector.setTicksUntilNext(scene.player, 100);
			DeepOneDirector.tick(scene.player);
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player), 99, "ticks left by the shore");
			// Beyond the distance from the water at which one is raided, but not beyond that at which they come out.
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, -5));
			fallDue(scene.player);
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones");
			TestPlayers.moveTo(scene.player, scene.scene.start);
			helper.assertTrue(DeepOneDirector.raid(scene.player) > 0, "there should have been a way ashore");
		});
	}

	/** The lake is near, but all of it is too near to come out of. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void triesAgainSoonWhenThereIsNoWayAshore(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			GauntScene.setStage(scene.player, CONFIG.deepOne().fromStage());
			helper.assertTrue(Shoreline.isNear(scene.level, scene.scene.start, CONFIG), "the lake should be near");
			DeepOneDirector.setTicksUntilNext(scene.player, 1);
			DeepOneDirector.tick(scene.player, configWith("{\"deepOneRetrySeconds\": 3}"));
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player), 3 * TICKS_PER_SECOND,
					"ticks until it is tried again, by the setting");
			fallDue(scene.player);
			int retry = CONFIG.deepOne().retrySeconds() * TICKS_PER_SECOND;
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones with no way ashore");
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player), retry, "ticks until it is tried again");
			byTheBay(scene);
			for (int i = 1; i < retry; i++) {
				DeepOneDirector.tick(scene.player);
			}
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones before then");
			DeepOneDirector.tick(scene.player);
			helper.assertTrue(!scene.deepOnes().isEmpty(), "they should come once there is a way");
			assertDrawn(helper, scene.player);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void newcomerAndVeteranTogetherAreSafe(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			GauntScene.setStage(scene.player, 5);
			ServerPlayer newcomer = scene.scene.join(scene.spot(5, 0, 0), 1);
			fallDue(newcomer);
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones for the newcomer");
			fallDue(scene.player);
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones for the veteran");
			TestPlayers.moveTo(newcomer, scene.scene.start.subtract(0, 0, CONFIG.nights().groupRadius() + 20));
			fallDue(scene.player);
			helper.assertTrue(scene.deepOnes().size() >= CONFIG.deepOne().raidMin(), "alone, the veteran should be raided");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void neverMoreThanTheCap(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			int most = CONFIG.deepOne().maxNearPlayer();
			for (int i = 0; i < most - 2; i++) {
				scene.spawn(scene.spot(i - 5, 0, 2));
			}
			helper.assertValueEqual(DeepOneDirector.raid(scene.player), 2, "Deep Ones that come beside all but two");
			helper.assertValueEqual(DeepOneDirector.raid(scene.player), 0, "Deep Ones that come beside all there can be");
			fallDue(scene.player);
			helper.assertValueEqual(scene.deepOnes().size(), most, "Deep Ones about when another raid is due");
			assertDrawn(helper, scene.player);

			scene.deepOnes().forEach(deepOne -> deepOne.setPos(scene.spot(0, 0, -CONFIG.deepOne().capRadius() - 2)));
			helper.assertTrue(DeepOneDirector.raid(scene.player) >= CONFIG.deepOne().groupMin(),
					"those far off should not count");
		});
	}

	/** With all of them coming out right at the edge of where they are counted. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void thoseThatHaveJustComeCountTowardsTheCap(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			HorrorConfig c = configWith("{\"deepOneSpawnMaxDistance\": 24, \"deepOneCapRadius\": 24, "
					+ "\"deepOneGroupMin\": 8, \"deepOneGroupMax\": 8}");
			helper.assertValueEqual(c.deepOne().capRadius(), 24, "the cap radius");
			for (int i = 0; i < 40; i++) {
				for (int raid = 0; raid < 4; raid++) {
					DeepOneDirector.raid(scene.player, c);
				}
				helper.assertTrue(scene.deepOnes().size() <= c.deepOne().maxNearPlayer(), "Deep Ones: " + scene.deepOnes().size());
				sendAway(scene);
			}
		});
	}

	/** Shallows with a hole three blocks long in them, which is all there is for a larger group to come out of. */
	/** From as far off as they ever come up, and no farther than they are counted. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesFromTheFarthestPlaceThatCounts(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			// So narrow that there is but one row to come up in, 38 blocks away.
			scene.pool(-20, 36, 20, 40, 3);
			GauntScene.setStage(scene.player, CONFIG.deepOne().fromStage());
			// High up, and so 39.9 blocks from the surface there, and more than 40 from a place just under it.
			TestPlayers.moveTo(scene.player, scene.scene.start.add(0, 11.5, 0));
			HorrorConfig c = StrangerScene.configWith("""
					{"deepOneShoreDistance": 48, "deepOneLandRange": 48, "deepOneSpawnMaxDistance": 40, "deepOneCapRadius": 40}""");
			for (int size : raidSizes(scene, c)) {
				helper.assertTrue(size >= c.deepOne().groupMin(), "only this many came: " + size);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noTwoComeOutInOnePlace(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-10, 18, 10, 22, 1);
			scene.fill(0, GROUND - 1, 20, 2, GROUND - 1, 20, Blocks.WATER);
			HorrorConfig c = configWith("{\"deepOneMinWaterSize\": 16, \"deepOneMinWaterWidth\": 1, "
					+ "\"deepOneGroupMin\": 12, \"deepOneGroupMax\": 12}");
			GauntScene.setStage(scene.player, c.deepOne().fromStage());
			helper.assertValueEqual(DeepOneDirector.raid(scene.player, c), 3, "Deep Ones that come");
			helper.assertValueEqual(scene.deepOnes().stream().map(Entity::blockPosition).distinct().count(), 3L,
					"places they came out at");
		});
	}

	/* Whom they go for */

	/**
	 * The newcomer is nearer than the veteran to where the raid comes out. With the usual group radius they would hold
	 * it off from there, so it is sent regardless. The veteran is kept alive, to be hunted for the whole minute.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRaidLeavesANewcomerNearTheEntryAlone(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(14, 4, 34, 17, 3);
			ServerPlayer veteran = scene.player;
			ServerPlayer newcomer = scene.scene.join(scene.spot(45, 0, 22), CONFIG.deepOne().fromStage() - 1);
			HorrorConfig far = configWith("{\"deepOneSpawnMinDistance\": 30}");
			helper.assertTrue(DeepOneDirector.raid(veteran, far) > 0, "a raid should come");
			helper.assertTrue(scene.deepOnes().stream().anyMatch(deepOne -> deepOne.closerThan(newcomer, CONFIG.deepOne().followRange())
					&& deepOne.distanceTo(newcomer) < deepOne.distanceTo(veteran)), "nearer the newcomer");
			float health = newcomer.getHealth();
			boolean reached = false;
			for (int i = 0; i < 60 * TICKS_PER_SECOND; i++) {
				scene.tick();
				helper.assertTrue(scene.deepOnes().stream().noneMatch(deepOne -> deepOne.getTarget() == newcomer),
						"none should go for the newcomer");
				helper.assertTrue(newcomer.getHealth() == health, "nor hurt them");
				reached |= veteran.getHealth() < veteran.getMaxHealth();
				veteran.setHealth(veteran.getMaxHealth());
				veteran.setAirSupply(veteran.getMaxAirSupply());
			}
			helper.assertTrue(reached, "they should reach the veteran");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRaidKeepsToTheOneItCameFor(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			ServerPlayer bystander = scene.scene.join(scene.spot(4, 0, 12), CONFIG.deepOne().fromStage());
			int came = DeepOneDirector.raid(scene.player);
			helper.assertTrue(came > 0, "a raid should come");
			for (int i = 0; i < 20 * TICKS_PER_SECOND; i++) {
				scene.tick();
				helper.assertValueEqual(scene.deepOnes().stream().filter(deepOne -> deepOne.getTarget() == scene.player).count(),
						(long) came, "those after the one they came for");
				scene.player.setHealth(scene.player.getMaxHealth());
			}
			scene.player.setGameMode(GameType.CREATIVE);
			helper.assertTrue(scene.passUntil(10, () -> scene.deepOnes().stream()
					.anyMatch(deepOne -> deepOne.getTarget() == bystander)), "then the other will do");
		});
	}

	/* The grudge */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sizeGoesByTheGrudgeOfTheTarget(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			int grudge = 3;
			ServerPlayer bystander = scene.scene.join(scene.spot(2, 0, 0), CONFIG.deepOne().fromStage());
			DeepOneDirector.setGrudge(bystander, grudge);
			helper.assertValueEqual(raidSizes(scene, CONFIG), between(CONFIG.deepOne().groupMin(), CONFIG.deepOne().groupMax()),
					"sizes beside one they hate");
			DeepOneDirector.setGrudge(bystander, 0);
			DeepOneDirector.setGrudge(scene.player, grudge);
			helper.assertValueEqual(raidSizes(scene, CONFIG),
					between(CONFIG.deepOne().groupMin() + grudge, CONFIG.deepOne().groupMax() + grudge),
					"sizes for one they hate");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void grudgeShortensTheWaitThatIsRunning(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			DeepOneDirector.setTicksUntilNext(scene.player, 1000);
			DeepOneDirector.tick(scene.player);
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player), 999, "ticks left with no grudge");
			DeepOneDirector.setGrudge(scene.player, 2);
			int wait = DeepOneRules.wait(1000, 2, CONFIG);
			helper.assertTrue(wait < 1000, "a grudge should shorten it");
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player), wait - 1, "ticks left with one");
			for (int i = 2; i < wait; i++) {
				DeepOneDirector.tick(scene.player);
			}
			helper.assertValueEqual(scene.deepOnes().size(), 0, "Deep Ones just before then");
			DeepOneDirector.tick(scene.player);
			helper.assertTrue(!scene.deepOnes().isEmpty(), "they should come then");
		});
	}

	/** As after the limit was lowered in the settings. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void grudgeOverTheLimitDoesNotCount(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			byTheBay(scene);
			DeepOneDirector.setGrudge(scene.player, 10);
			for (int limit : new int[] {0, 2}) {
				HorrorConfig c = configWith("{\"deepOneGrudgeMax\": " + limit + "}");
				helper.assertValueEqual(DeepOneDirector.grudge(scene.player, c), limit, "grudge");
				helper.assertValueEqual(raidSizes(scene, c),
						between(c.deepOne().groupMin() + limit, c.deepOne().groupMax() + limit), "sizes at a limit of " + limit);
				DeepOneDirector.setTicksUntilNext(scene.player, 1000);
				helper.assertValueEqual(DeepOneDirector.ticksUntilNext(scene.player, c),
						DeepOneRules.wait(1000, limit, c), "ticks left at a limit of " + limit);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void killingThemRaisesTheKillersGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			ServerPlayer bystander = scene.scene.join(scene.spot(2, 0, 0), 1);
			int expected = 0;
			for (int i = 0; i < CONFIG.deepOne().grudgeMax() + 2; i++) {
				kill(scene, sources -> sources.playerAttack(scene.player));
				expected = Math.min(expected + CONFIG.deepOne().grudgePerKill(), CONFIG.deepOne().grudgeMax());
				helper.assertValueEqual(DeepOneDirector.grudge(scene.player), expected, "grudge after kill " + (i + 1));
			}
			helper.assertValueEqual(DeepOneDirector.grudge(bystander), 0, "grudge against a bystander");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anArrowCountsForWhoeverShotIt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 6));
			deepOne.setHealth(1);
			Arrow arrow = new Arrow(scene.level, scene.player, new ItemStack(Items.ARROW), null);
			arrow.setPos(scene.spot(0, 1, 3));
			arrow.shoot(0, 0, 1, 1.5F, 0);
			scene.level.addFreshEntity(arrow);
			for (int i = 0; i < TICKS_PER_SECOND && deepOne.isAlive(); i++) {
				scene.level.tickNonPassenger(arrow);
			}
			arrow.discard();
			helper.assertFalse(deepOne.isAlive(), "the arrow should kill it");
			helper.assertValueEqual(DeepOneDirector.grudge(scene.player), CONFIG.deepOne().grudgePerKill(), "grudge");
		});
	}

	/** Even if the player had struck it before. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void otherDeathsRaiseNobodysGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity other = scene.spawn(scene.spot(-3, 0, 0));
			for (Function<DamageSources, DamageSource> cause : List.<Function<DamageSources, DamageSource>>of(
					DamageSources::fall, DamageSources::lava, sources -> sources.mobAttack(other))) {
				DeepOneEntity deepOne = scene.spawn(scene.spot(3, 0, 3));
				deepOne.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 1);
				deepOne.damageCooldownTime = 0;
				kill(scene, deepOne, cause);
			}
			helper.assertValueEqual(DeepOneDirector.grudge(scene.player), 0, "grudge");
		});
	}

	private static void kill(DeepOneScene scene, Function<DamageSources, DamageSource> cause) {
		kill(scene, scene.spawn(scene.spot(3, 0, 3)), cause);
	}

	private static void kill(DeepOneScene scene, DeepOneEntity deepOne, Function<DamageSources, DamageSource> cause) {
		deepOne.hurtServer(scene.level, cause.apply(scene.level.damageSources()), 1000);
		scene.helper.assertTrue(deepOne.isDeadOrDying(), "it should die");
		deepOne.discard();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aNightWithNoKillsLowersTheGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			ServerPlayer player = scene.player;
			DeepOneDirector.setGrudge(player, 2);
			spendNight(scene, 0, () -> { });
			assertGrudge(scene, 1, "after a night with no kills");
			NightTracker.tick(player);
			assertGrudge(scene, 1, "later that day");
			spendNight(scene, 1, () -> kill(scene, sources -> sources.playerAttack(player)));
			assertGrudge(scene, 1 + CONFIG.deepOne().grudgePerKill(), "after a night with a kill");
			// By day, which is no kill in the night that follows.
			kill(scene, sources -> sources.playerAttack(player));
			assertGrudge(scene, 1 + 2 * CONFIG.deepOne().grudgePerKill(), "after a kill by day");
			spendNight(scene, 2, () -> { });
			assertGrudge(scene, 2 * CONFIG.deepOne().grudgePerKill(), "after the night that follows");
			DeepOneDirector.setGrudge(player, 0);
			spendNight(scene, 3, () -> { });
			assertGrudge(scene, 0, "with none to lower");
		});
	}

	private static void spendNight(DeepOneScene scene, int night, Runnable deeds) {
		scene.helper.setTime(night * DAY_LENGTH + NIGHT_TIME);
		NightTracker.tick(scene.player);
		deeds.run();
		NightTracker.tick(scene.player);
		scene.helper.setTime(night * DAY_LENGTH + DAWN);
		NightTracker.tick(scene.player);
	}

	private static void assertGrudge(DeepOneScene scene, int expected, String when) {
		scene.helper.assertValueEqual(DeepOneDirector.grudge(scene.player), expected, "grudge " + when);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sleepingThroughTheNightLowersTheGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneDirector.setGrudge(scene.player, 3);
			NightTracker.tick(scene.player);
			assertGrudge(scene, 3, "during the night");
			helper.setTime(DAWN);
			NightTracker.sleptThrough(scene.player);
			NightTracker.tick(scene.player);
			assertGrudge(scene, 2, "on getting up");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void grudgeSurvivesDeathAndRelog(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			ServerPlayer player = scene.player;
			NightTracker.tick(player);
			DeepOneDirector.setGrudge(player, 2);
			DeepOneDirector.setTicksUntilNext(player, 12345);
			kill(scene, sources -> sources.playerAttack(player));
			int grudge = 2 + CONFIG.deepOne().grudgePerKill();
			int left = DeepOneRules.wait(12345, grudge, CONFIG);
			player.setHealth(0);
			ServerPlayer respawned = scene.level.getServer().getPlayerList()
					.respawn(player, false, Entity.RemovalReason.KILLED);
			helper.assertValueEqual(DeepOneDirector.grudge(respawned), grudge, "grudge after death");
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(respawned), left, "ticks left after death");
			TestPlayers.leave(respawned);
			ServerPlayer rejoined = TestPlayers.join(helper, player.getGameProfile());
			helper.assertValueEqual(DeepOneDirector.grudge(rejoined), grudge, "grudge after logging in again");
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(rejoined), left, "ticks left after logging in again");
			helper.setTime(DAWN);
			NightTracker.tick(rejoined);
			helper.assertValueEqual(DeepOneDirector.grudge(rejoined), grudge, "grudge at dawn, as they had killed one");
		});
	}

	/** What was saved of a player before there were Deep Ones: all that is saved now but what is kept for those. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void playerFromAnOlderWorldHasNoGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			GauntScene.setStage(scene.player, 3);
			NightTracker.tick(scene.player);
			kill(scene, sources -> sources.playerAttack(scene.player));
			TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, scene.level.registryAccess());
			scene.player.saveWithoutId(output);
			CompoundTag saved = output.buildResult();
			CompoundTag attachments = saved.getCompoundOrEmpty("fabric:attachments");
			for (String name : List.of("grudge", "countdown", "last_kill_night")) {
				helper.assertTrue(attachments.remove("eldritchhorror:deep_one_" + name) != null, name + " should be saved");
			}
			helper.assertTrue(attachments.keySet().stream().noneMatch(key -> key.contains("deep_one")), "nothing else is");

			ServerPlayer loaded = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
			loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, scene.level.registryAccess(), saved));
			helper.assertValueEqual(PlayerHorror.get(loaded).stage(), PlayerHorror.get(scene.player).stage(), "stage");
			helper.assertValueEqual(DeepOneDirector.grudge(loaded), 0, "grudge");
			assertDrawn(helper, loaded);
			helper.assertValueEqual(DeepOneDirector.ticksUntilNext(loaded), DeepOneDirector.ticksUntilNext(loaded),
					"ticks left when asked again");
		});
	}

	/* Commands */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void commandSendsARaid(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			String name = scene.player.getGameProfile().name();
			String command = "eldritch deepone raid " + name;
			helper.assertValueEqual(CommandGameTest.runForText(helper, command), "No shore near " + name, "reply inland");
			byTheBay(scene);
			String reply = CommandGameTest.runForText(helper, command);
			int came = scene.deepOnes().size();
			helper.assertTrue(came > 0, "some should come");
			helper.assertValueEqual(reply, came + " Deep Ones come for " + name, "reply by the shore");
			for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
				scene.player.setGameMode(mode);
				helper.assertValueEqual(CommandGameTest.runForText(helper, command),
						"No Deep Ones can come for " + name + " now", "reply in " + mode);
			}
			scene.player.setGameMode(GameType.SURVIVAL);
			helper.setTime(DAWN);
			helper.assertValueEqual(CommandGameTest.run(helper, command), "commands.eldritchhorror.deepone.not_now",
					"reply by day");
			helper.assertValueEqual(scene.deepOnes().size(), came, "Deep Ones about in the end");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void commandSetsTheGrudge(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			String command = "eldritch deepone grudge " + scene.player.getGameProfile().name() + " ";
			for (int grudge : new int[] {CONFIG.deepOne().grudgeMax(), 0}) {
				helper.assertValueEqual(CommandGameTest.run(helper, command + grudge),
						"commands.eldritchhorror.deepone.grudge", "reply");
				assertGrudge(scene, grudge, "after the command");
			}
			CommandGameTest.refused(helper, command + "-1");
			CommandGameTest.refused(helper, command + (CONFIG.deepOne().grudgeMax() + 1));
		});
	}

	/* Sea idols */

	@GameTest
	public void seaIdolShowsItsLine(GameTestHelper helper) {
		List<String> lines = List.of(
				"It is older than the harbour. The harbour was built to face it.",
				"They do not pray for the sleeper to wake. They pray to be near when it does.",
				"Carved under water, by hands that did not need to come up.",
				"The tide goes out farther each year. Something is breathing in.");
		helper.assertValueEqual(ModItems.SEA_IDOLS, lines.size(), "sea idols");
		helper.assertValueEqual(ModItems.SEA_IDOL.getDefaultMaxStackSize(), 1, "largest stack");
		for (int number = 1; number <= lines.size(); number++) {
			String key = "item.eldritchhorror.sea_idol.line." + number;
			List<Component> tooltip = ModItems.seaIdol(number).getTooltipLines(
					Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
			helper.assertTrue(tooltip.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents contents
					&& contents.getKey().equals(key)), "idol " + number + " should show its line");
			helper.assertValueEqual(Language.getInstance().getOrDefault(key), lines.get(number - 1), "line " + number);
		}
		helper.succeed();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theySeldomDropASeaIdol(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			int killed = 1000;
			int dropped = 0;
			Set<Integer> numbers = new HashSet<>();
			for (int i = 0; i < killed; i++) {
				kill(scene, DamageSources::generic);
				for (ItemEntity item : scene.level.getEntitiesOfClass(ItemEntity.class,
						new AABB(scene.at(3, 0, 3)).inflate(4), item -> item.getItem().is(ModItems.SEA_IDOL))) {
					dropped += item.getItem().getCount();
					numbers.add(item.getItem().getOrDefault(ModItems.IDOL_NUMBER, 0));
					item.discard();
				}
			}
			// Within five standard deviations, so that chance will hardly ever fail this.
			double expected = killed * CONFIG.deepOne().idolChance();
			double margin = 5 * Math.sqrt(expected * (1 - CONFIG.deepOne().idolChance()));
			helper.assertTrue(Math.abs(dropped - expected) <= margin, "sea idols from " + killed + ": " + dropped);
			helper.assertValueEqual(numbers, between(1, ModItems.SEA_IDOLS), "the lines on them");
		});
	}
}
