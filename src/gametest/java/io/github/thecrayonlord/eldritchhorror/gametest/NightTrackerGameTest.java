package io.github.thecrayonlord.eldritchhorror.gametest;

import com.mojang.authlib.GameProfile;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.world.GroupStage;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.Omens;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of night counting. All but the last two set the clock and call the tracker themselves
 * within one tick, so tests running side by side never see each other's time of day.
 */
public class NightTrackerGameTest {
	private static final long DAY = 24000;
	private static final long DUSK = 13000;
	private static final long DAWN = DAY;

	private static void at(GameTestHelper helper, ServerPlayer player, long time) {
		helper.setTime(time);
		NightTracker.tick(player);
	}

	/** Runs the body, then puts the clock back for the other tests. */
	private static void keepingTime(GameTestHelper helper, Runnable body) {
		long before = helper.getLevel().getOverworldClockTime();
		try {
			body.run();
		} finally {
			helper.setTime(before);
		}
	}

	/** Runs the body for a player who starts on the surface, and passes the test if it does. */
	private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> body) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			keepingTime(helper, () -> body.accept(player));
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	private static PlayerHorror state(double count, int stage, boolean omenPending, double sanity) {
		return new PlayerHorror(count, stage, omenPending, sanity, -1, 0, 0, 0, false);
	}

	private static void assertCount(GameTestHelper helper, double expected, ServerPlayer player) {
		helper.assertValueEqual(PlayerHorror.get(player).nightCount(), expected, "night count");
	}

	private static void assertStage(GameTestHelper helper, int stage, boolean omenPending, ServerPlayer player) {
		helper.assertValueEqual(PlayerHorror.get(player).stage(), stage, "stage");
		helper.assertValueEqual(PlayerHorror.get(player).omenPending(), omenPending, "omen pending");
	}

	@GameTest
	public void countsOneSurfaceNight(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, DUSK);
			assertCount(helper, 0, player);
			at(helper, player, DAWN);
			assertCount(helper, 1, player);
			at(helper, player, DAWN + 100);
			assertCount(helper, 1, player);
			at(helper, player, DAY + DUSK);
			at(helper, player, DAY + DAWN);
			assertCount(helper, 2, player);
		});
	}

	@GameTest
	public void knowsNightFromTheClock(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		keepingTime(helper, () -> {
			helper.setTime(6000);
			helper.assertFalse(NightTracker.isNight(level), "noon is not night");
			helper.assertValueEqual(NightTracker.nightIndex(level), -1L, "index before the first dusk");
			helper.setTime(3 * DAY + DUSK);
			helper.assertTrue(NightTracker.isNight(level), "dusk is night");
			helper.assertValueEqual(NightTracker.nightIndex(level), 3L, "index at dusk");
			helper.setTime(3 * DAY + DAWN + 6000);
			helper.assertFalse(NightTracker.isNight(level), "the next noon is not night");
			helper.assertValueEqual(NightTracker.nightIndex(level), 3L, "index the morning after");
		});
		helper.succeed();
	}

	@GameTest
	public void timeJumpCountsOnce(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, DUSK);
			at(helper, player, DUSK + 5 * DAY);
			assertCount(helper, 1, player);
		});
	}

	@GameTest
	public void jumpPastDawnAndSeveralDaysCountsOnce(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, DUSK);
			at(helper, player, 5 * DAY + 6000);
			assertCount(helper, 1, player);
		});
	}

	@GameTest
	public void jumpOverNightsNeverSeenCountsNothing(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, 6000);
			at(helper, player, 5 * DAY + 6000);
			assertCount(helper, 0, player);
		});
	}

	@GameTest
	public void sameNightNotCountedTwice(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			at(helper, player, DUSK);
			at(helper, player, DAWN);
			at(helper, player, DUSK);
			at(helper, player, DAWN);
			assertCount(helper, 6, player);
			assertStage(helper, 1, true, player);
		});
	}

	@GameTest
	public void deathKeepsState(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror before = state(7, 1, false, 30);
			helper.setTime(6000);
			PlayerHorror.set(player, before);
			player.kill(player.level());
			ServerPlayer respawned = player.level().getServer().getPlayerList()
					.respawn(player, false, Entity.RemovalReason.KILLED);
			helper.assertTrue(respawned != player, "the player should be a new entity");
			helper.assertValueEqual(PlayerHorror.get(respawned), before, "state after death");

			ServerPlayer returned = player.level().getServer().getPlayerList()
					.respawn(respawned, true, Entity.RemovalReason.CHANGED_DIMENSION);
			helper.assertValueEqual(PlayerHorror.get(returned), before, "state after the End");
		});
	}

	@GameTest
	public void deathMidNightKeepsTheNight(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			at(helper, player, DUSK);
			assertStage(helper, 1, true, player);
			ServerPlayer respawned = player.level().getServer().getPlayerList()
					.respawn(player, false, Entity.RemovalReason.KILLED);
			at(helper, respawned, DUSK + 100);
			assertStage(helper, 1, true, respawned);
			helper.assertTrue(Omens.isActive(respawned), "the omen night should go on after death");
			at(helper, respawned, DAWN);
			assertCount(helper, 6, respawned);
		});
	}

	@GameTest
	public void dimensionChangeMidNightSplitsTheNight(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, DUSK);
			ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
			player.teleportTo(nether, 0.5, 64, 0.5, Set.of(), 0, 0, true);
			helper.assertTrue(player.level() == nether, "the player should be in the Nether");
			at(helper, player, DUSK + 100);
			NightTracker.sample(player);
			at(helper, player, DAWN);
			assertCount(helper, 0.625, player);
		});
	}

	@GameTest
	public void rejoiningMidNightDoesNotRepeatDusk(GameTestHelper helper) {
		withPlayer(helper, player -> {
			GameProfile profile = player.getGameProfile();
			PlayerHorror.set(player, state(5, 1, false, 42));
			at(helper, player, DUSK);
			TestPlayers.leave(player);
			ServerPlayer rejoined = TestPlayers.join(helper, profile);
			helper.assertValueEqual(PlayerHorror.get(rejoined).sanity(), 42.0, "saved sanity");
			at(helper, rejoined, DUSK + 100);
			assertStage(helper, 1, true, rejoined);
			TestPlayers.leave(rejoined);

			ServerPlayer late = TestPlayers.join(helper, profile);
			at(helper, late, 3 * DAY + 6000);
			assertCount(helper, 6, late);
		});
	}

	@GameTest
	public void joiningMidNightCountsTheTimePresent(GameTestHelper helper) {
		withPlayer(helper, player -> {
			at(helper, player, 18000);
			at(helper, player, DAWN);
			assertCount(helper, 1, player);
		});
	}

	@GameTest
	public void omenThenAdvance(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			at(helper, player, DUSK);
			assertStage(helper, 1, true, player);
			helper.assertTrue(Omens.isActive(player), "the first night should be an omen night");
			at(helper, player, DAWN);
			helper.assertFalse(Omens.isActive(player), "the omen night should end at dawn");
			at(helper, player, DAY + DUSK);
			assertStage(helper, 2, false, player);
			helper.assertFalse(Omens.isActive(player), "the second night should not be an omen night");
		});
	}

	@GameTest
	public void stageStopsAtTheLast(GameTestHelper helper) {
		withPlayer(helper, player -> {
			int last = EldritchHorror.config().nights().stageThresholds().size() + 1;
			PlayerHorror.set(player, state(1000, last, true, 100));
			at(helper, player, DUSK);
			assertStage(helper, last, false, player);
			PlayerHorror.set(player, state(1000, last + 3, false, 100));
			at(helper, player, DAY + DUSK);
			assertStage(helper, last, false, player);
			helper.assertFalse(Omens.isActive(player), "there is no stage left to foretell");
		});
	}

	@GameTest
	public void noAdvanceUnderground(GameTestHelper helper) {
		// Inside the solid ground at the bottom of the world, the only part below sea level here.
		ServerLevel level = helper.getLevel();
		BlockPos eyes = helper.absolutePos(new BlockPos(1, 0, 1)).atY(level.getMinY());
		helper.assertTrue(eyes.getY() < level.getSeaLevel(), "the spot should be below sea level");
		underRoof(helper, eyes, player -> {
			at(helper, player, DUSK);
			assertStage(helper, 1, false, player);
			helper.assertFalse(Omens.isActive(player), "no omen underground");
			at(helper, player, DAWN);
			assertCount(helper, 5.25, player);
		});
	}

	/** Inside the solid ground at the bottom of the world, the only part below sea level here. */
	private static void goUnderground(GameTestHelper helper, ServerPlayer player) {
		BlockPos eyes = helper.absolutePos(new BlockPos(1, 0, 1)).atY(helper.getLevel().getMinY());
		TestPlayers.moveTo(player, Vec3.atCenterOf(eyes).subtract(0, player.getEyeHeight(), 0));
	}

	private static void surface(GameTestHelper helper, ServerPlayer player) {
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(0.5, 40, 0.5)));
	}

	@GameTest
	public void surfacingBringsTheDuskThatWasMissed(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			goUnderground(helper, player);
			at(helper, player, DUSK);
			assertStage(helper, 1, false, player);

			// What is still to come is not lost by dying or logging out.
			ServerPlayer respawned = player.level().getServer().getPlayerList()
					.respawn(player, false, Entity.RemovalReason.KILLED);
			goUnderground(helper, respawned);
			NightTracker.sample(respawned);
			assertStage(helper, 1, false, respawned);
			TestPlayers.leave(respawned);
			ServerPlayer rejoined = TestPlayers.join(helper, player.getGameProfile());
			at(helper, rejoined, DUSK + 3000);
			NightTracker.sample(rejoined);
			assertStage(helper, 1, false, rejoined);

			surface(helper, rejoined);
			NightTracker.sample(rejoined);
			assertStage(helper, 1, true, rejoined);
			helper.assertTrue(Omens.isActive(rejoined), "the omen should come that same night");

			// Only once: a second would bring the new stage in the night of its own omen.
			goUnderground(helper, rejoined);
			NightTracker.sample(rejoined);
			surface(helper, rejoined);
			NightTracker.sample(rejoined);
			assertStage(helper, 1, true, rejoined);
			ServerPlayer again = player.level().getServer().getPlayerList()
					.respawn(rejoined, false, Entity.RemovalReason.KILLED);
			surface(helper, again);
			at(helper, again, DUSK + 6000);
			NightTracker.sample(again);
			assertStage(helper, 1, true, again);

			at(helper, again, DAWN);
			goUnderground(helper, again);
			at(helper, again, DAY + DUSK);
			assertStage(helper, 1, true, again);
			surface(helper, again);
			NightTracker.sample(again);
			assertStage(helper, 2, false, again);
			NightTracker.sample(again);
			assertStage(helper, 2, false, again);
		});
	}

	@GameTest
	public void surfacingByDayBringsNothing(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			goUnderground(helper, player);
			at(helper, player, DUSK);
			NightTracker.sample(player);
			at(helper, player, DAWN);
			surface(helper, player);
			NightTracker.sample(player);
			at(helper, player, DAWN + 100);
			assertStage(helper, 1, false, player);
			helper.assertFalse(Omens.isActive(player), "no omen after a night underground");
		});
	}

	@GameTest
	public void comingBackFromTheNetherBringsTheDuskThatWasMissed(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(5, 1, false, 100));
			ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
			player.teleportTo(nether, 0.5, 64, 0.5, Set.of(), 0, 0, true);
			at(helper, player, DUSK);
			NightTracker.sample(player);
			assertStage(helper, 1, false, player);
			Vec3 back = helper.absoluteVec(new Vec3(0.5, 40, 0.5));
			player.teleportTo(helper.getLevel(), back.x, back.y, back.z, Set.of(), 0, 0, true);
			NightTracker.sample(player);
			assertStage(helper, 1, true, player);
		});
	}

	@GameTest
	public void roofedHouseCountsAsSurface(GameTestHelper helper) {
		// The ground itself is the roof: here it stands far above sea level.
		ServerLevel level = helper.getLevel();
		BlockPos eyes = helper.absolutePos(new BlockPos(1, -4, 1));
		helper.assertTrue(eyes.getY() >= level.getSeaLevel(), "the spot should not be below sea level");
		underRoof(helper, eyes, player -> {
			at(helper, player, DUSK);
			assertStage(helper, 1, true, player);
			helper.assertTrue(Omens.isActive(player), "an omen indoors");
			at(helper, player, DUSK + 5000);
			NightTracker.sample(player);
			at(helper, player, DAWN);
			assertCount(helper, 6, player);
		});
	}

	@GameTest
	public void openWaterCountsAsSurface(GameTestHelper helper) {
		// A water shaft from the top of the ground to the bottom of the world, the only part below sea level here.
		ServerLevel level = helper.getLevel();
		BlockPos top = helper.absolutePos(new BlockPos(1, -3, 1));
		BlockPos eyes = top.atY(level.getMinY());
		helper.assertTrue(level.getBlockState(top).isSolidRender(), "the shaft should start in the ground");
		fill(level, eyes, top, Blocks.WATER);
		helper.assertTrue(eyes.getY() < level.getSeaLevel(), "the spot should be below sea level");
		spendNightAt(helper, eyes, true, 6);

		// Kelp is rooted in the water, not a roof over it.
		fill(level, eyes, top, Blocks.KELP_PLANT);
		spendNightAt(helper, eyes, true, 6);

		fill(level, eyes, top.below(), Blocks.WATER);
		fill(level, top, top, Blocks.STONE);
		spendNightAt(helper, eyes, false, 5.25);
		helper.succeed();
	}

	/**
	 * Light is worked out on another thread, so each roof is given time to cast its shade before it
	 * is judged. Read in the tick that places it, the sky can seem to reach below it still.
	 */
	@GameTest(maxTicks = 400)
	public void slabsAndStairsAreARoof(GameTestHelper helper) {
		// Shafts open to the air but for the block just overhead, which lets light through its open half.
		ServerLevel level = helper.getLevel();
		BlockPos top = helper.absolutePos(new BlockPos(1, -3, 1));
		BlockPos high = top.below(5);
		BlockPos deep = top.atY(level.getMinY());
		helper.assertTrue(high.getY() >= level.getSeaLevel() && deep.getY() < level.getSeaLevel(),
				"one spot should be above sea level and one below");
		BlockState slab = Blocks.STONE_SLAB.defaultBlockState();
		BlockState stairs = Blocks.STONE_STAIRS.defaultBlockState();
		AtomicReference<CompletableFuture<?>> lit = new AtomicReference<>();
		GameTestSequence steps = helper.startSequence();
		for (BlockState roof : List.of(slab, slab.setValue(SlabBlock.TYPE, SlabType.TOP), stairs,
				stairs.setValue(StairBlock.HALF, Half.TOP))) {
			for (BlockPos eyes : List.of(high, deep)) {
				steps.thenExecute(() -> {
					fill(level, eyes, top, Blocks.AIR);
					level.setBlock(eyes.above(), roof, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					lit.set(level.getChunkSource().getLightEngine().waitForPendingTasks(
							SectionPos.blockToSectionCoord(eyes.getX()), SectionPos.blockToSectionCoord(eyes.getZ())));
				}).thenWaitUntil(() -> helper.assertTrue(lit.get().isDone(), "the light should settle"))
						.thenExecute(() -> {
							helper.assertFalse(NightTracker.hasOpenSky(level, eyes), roof + " should be a roof at " + eyes);
							boolean surface = eyes == high;
							spendNightAt(helper, eyes, surface, surface ? 6 : 5.25);
						});
			}
		}
		steps.thenSucceed();
	}

	private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
			level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	/** A night for a new player of count 5 whose eyes are here. */
	private static void spendNightAt(GameTestHelper helper, BlockPos eyes, boolean omen, double countAfter) {
		ServerPlayer player = TestPlayers.join(helper);
		try {
			keepingTime(helper, () -> {
				TestPlayers.moveTo(player, Vec3.atCenterOf(eyes).subtract(0, player.getEyeHeight(), 0));
				PlayerHorror.set(player, state(5, 1, false, 100));
				at(helper, player, DUSK);
				assertStage(helper, 1, omen, player);
				at(helper, player, DAWN);
				assertCount(helper, countAfter, player);
			});
		} finally {
			TestPlayers.leave(player);
		}
	}

	/** Runs the body for a player of count 5 whose eyes are at a spot with no open sky. */
	private static void underRoof(GameTestHelper helper, BlockPos eyes, Consumer<ServerPlayer> body) {
		helper.assertFalse(helper.getLevel().canSeeSky(eyes), "there should be a roof overhead");
		withPlayer(helper, player -> {
			TestPlayers.moveTo(player, Vec3.atCenterOf(eyes).subtract(0, player.getEyeHeight(), 0));
			PlayerHorror.set(player, state(5, 1, false, 100));
			body.accept(player);
		});
	}

	@GameTest
	public void groupUsesLowestStage(GameTestHelper helper) {
		ServerPlayer high = TestPlayers.joinOnSurface(helper);
		ServerPlayer low = TestPlayers.joinOnSurface(helper);
		try {
			// Far from the other tests' players, who would otherwise be in the group too.
			Vec3 spot = high.position().add(0, 10000, 0);
			TestPlayers.moveTo(high, spot);
			TestPlayers.moveTo(low, spot.add(8, 0, 0));
			PlayerHorror.set(high, state(20, 4, false, 100));
			PlayerHorror.set(low, state(0, 1, false, 100));
			helper.assertValueEqual(stageAt(helper, spot), 1, "stage with both");

			TestPlayers.moveTo(low, spot.add(EldritchHorror.config().nights().groupRadius() + 1, 0, 0));
			helper.assertValueEqual(stageAt(helper, spot), 4, "stage with the other out of range");

			TestPlayers.moveTo(low, spot);
			TestPlayers.leave(low);
			helper.assertValueEqual(stageAt(helper, spot), 4, "stage after the other left");
			TestPlayers.leave(high);
			helper.assertValueEqual(stageAt(helper, spot), Integer.MAX_VALUE, "stage with nobody");
		} finally {
			TestPlayers.leave(low);
			TestPlayers.leave(high);
		}
		helper.succeed();
	}

	private static int stageAt(GameTestHelper helper, Vec3 pos) {
		return GroupStage.effectiveStage(helper.getLevel(), pos, EldritchHorror.config());
	}

	@GameTest
	public void sleepRestoresSanityAndCountsFully(GameTestHelper helper) {
		withPlayer(helper, player -> {
			PlayerHorror.set(player, state(0, 1, false, 30));
			at(helper, player, DUSK);
			NightTracker.sleptThrough(player);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), 30.0, "sanity while it is still night");
			helper.setTime(DAWN);
			NightTracker.sleptThrough(player);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), 65.0, "sanity after sleeping");
			helper.assertTrue(PlayerHorror.get(player).sleptThisNight(), "slept this night");
			at(helper, player, DAWN);
			assertCount(helper, 1, player);
			helper.assertFalse(PlayerHorror.get(player).sleptThisNight(), "the next night starts afresh");

			// A storm lets a player sleep from the afternoon, so that dusk never comes.
			helper.setTime(DAY + DAWN);
			NightTracker.sleptThrough(player);
			at(helper, player, DAY + DAWN);
			assertCount(helper, 2, player);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), 100.0, "sanity stops at the maximum");

			// Getting out of bed by day is not sleeping through a night.
			PlayerHorror.set(player, state(2, 1, false, 30));
			helper.setTime(5 * DAY + 6000);
			NightTracker.sleptThrough(player);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), 30.0, "sanity after a daytime nap");
		});
	}

	@GameTest
	public void stormSleepDoesNotUseUpTheOmen(GameTestHelper helper) {
		withPlayer(helper, player -> {
			// Asleep since the afternoon, the player wakes without having seen dusk.
			PlayerHorror.set(player, state(5, 1, false, 30));
			helper.setTime(DAWN);
			NightTracker.sleptThrough(player);
			at(helper, player, DAWN);
			assertCount(helper, 6, player);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), 65.0, "sanity after sleeping");
			assertStage(helper, 1, false, player);

			at(helper, player, DAY + DUSK);
			assertStage(helper, 1, true, player);
			helper.assertTrue(Omens.isActive(player), "the next dusk should bring the omen");

			// Sleeping the same way with an omen pending does not start the new stage in the morning.
			at(helper, player, DAY + DAWN);
			helper.setTime(2 * DAY + DAWN);
			NightTracker.sleptThrough(player);
			at(helper, player, 2 * DAY + DAWN);
			assertStage(helper, 1, true, player);
			at(helper, player, 3 * DAY + DUSK);
			assertStage(helper, 2, false, player);
		});
	}

	/** A real night in a real bed, driven by the server's own events. */
	@GameTest(environment = "eldritchhorror-gametest:bed_night", maxTicks = 100)
	public void sleepingInABedCountsTheNight(GameTestHelper helper) {
		// The clock has run on since the environment set it, for as long as the test's chunks took to load.
		helper.setTime(DUSK);
		ServerLevel level = helper.getLevel();
		BlockPos head = new BlockPos(3, 2, 3);
		BlockPos foot = head.south();
		for (BlockPos pos : new BlockPos[] {head, foot}) {
			helper.setBlock(pos.below(), Blocks.STONE);
		}
		var bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		level.setBlock(helper.absolutePos(foot), bed.setValue(BedBlock.PART, BedPart.FOOT), 2);
		level.setBlock(helper.absolutePos(head), bed.setValue(BedBlock.PART, BedPart.HEAD), 2);

		// The night is only skipped if everyone sleeps, so clear out anyone a failed test left behind.
		List.copyOf(level.players()).forEach(TestPlayers::leave);
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(4.5, 2, 3.5)));
		PlayerHorror.set(player, state(0, 1, false, 30));
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					BlockPos pos = helper.absolutePos(head);
					var state = level.getBlockState(pos);
					BedBlock block = (BedBlock) state.getBlock();
					var result = player.startSleepInBed(block, state, block.getBedRule(level, pos), pos);
					helper.assertTrue(result.right().isPresent(), "the player should fall asleep: " + result);
					for (int i = 0; i <= ServerPlayer.SLEEP_DURATION; i++) {
						player.doTick();
					}
				}, player))
				.thenWaitUntil(() -> helper.assertFalse(player.isSleeping(), "the player should wake"))
				.thenIdle(2)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertFalse(NightTracker.isNight(level), "the night should be over");
					assertCount(helper, 1, player);
					// Lying in the open for a few seconds changes it a little too.
					double sanity = PlayerHorror.get(player).sanity();
					helper.assertTrue(Math.abs(sanity - 65) < 0.2, "sanity after sleeping should be about 65: " + sanity);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	/** An omen night, driven by the server's own ticks. */
	@GameTest(environment = "eldritchhorror-gametest:omen_night", maxTicks = 200)
	public void omenNightStillsTheAnimals(GameTestHelper helper) {
		helper.setTime(DUSK);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
		// A cow is driven by goals, a goat by memories.
		List<Animal> animals = List.of(
				helper.spawn(EntityTypes.COW, new BlockPos(5, 2, 5)),
				helper.spawn(EntityTypes.GOAT, new BlockPos(5, 2, 2)));
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
		Omens.begin(player, 2);
		for (Animal animal : animals) {
			animal.ambientSoundTime = 1000;
			animal.getNavigation().moveTo(animal.getX() + 20, animal.getY(), animal.getZ(), 1);
		}

		List<Vec3> start = new ArrayList<>();
		helper.startSequence()
				.thenIdle(40)
				.thenExecute(() -> animals.forEach(animal -> start.add(animal.position())))
				.thenIdle(100)
				.thenExecute(TestPlayers.step(() -> {
					for (int i = 0; i < animals.size(); i++) {
						Animal animal = animals.get(i);
						String name = animal.getPlainTextName();
						helper.assertTrue(animal.position().distanceTo(start.get(i)) < 0.1, name + " should stand still");
						Vec3 toPlayer = player.position().subtract(animal.position());
						float wanted = (float) (Mth.atan2(toPlayer.z, toPlayer.x) * Mth.RAD_TO_DEG) - 90;
						helper.assertTrue(Math.abs(Mth.wrapDegrees(wanted - animal.getYHeadRot())) < 5,
								name + " should face the player");
						helper.assertTrue(animal.ambientSoundTime < 0, name + " should be silent");
					}
					helper.setTime(DAWN);
				}, player))
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					for (Animal animal : animals) {
						helper.assertTrue(animal.getGoalSelector().getAvailableGoals().stream()
								.noneMatch(goal -> goal.isRunning() && goal.getPriority() < 0),
								animal.getPlainTextName() + " should be free again by day");
					}
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}
}
