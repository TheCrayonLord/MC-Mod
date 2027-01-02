package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.ENVIRONMENT;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.HEAD;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.MIDNIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.SKINS;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.actions;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.assertFreshCountdown;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.configWith;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.setSanity;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.startVisit;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.withPlayer;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.world.StrangerCover;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the stranger's sightings at a window. As in {@link StrangerGameTest}, each does everything within one tick
 * and leaves no trace.
 */
public class StrangerWindowGameTest {
	/**
	 * A roofed hut round the player, with no door and one window, which they face. Positions in it count
	 * from the block that the player's feet are in, and whatever was there before is put back. The room reaches
	 * {@code halfWidth} blocks to either side, and from {@code back} to the wall with the window at {@code front}.
	 */
	private record Hut(StrangerScene scene, int halfWidth, int back, int front, Map<BlockPos, BlockState> before) {
		private static final int ROOF = 3;

		BlockPos window() {
			return new BlockPos(0, 1, front);
		}

		/** Where the stranger's feet are when it looks in. */
		BlockPos outside() {
			return new BlockPos(0, 0, front + 1);
		}

		BlockPos at(BlockPos pos) {
			return BlockPos.containing(scene.start()).offset(pos);
		}

		void set(BlockPos pos, Block block) {
			set(pos, block.defaultBlockState());
		}

		void set(BlockPos pos, BlockState state) {
			before.putIfAbsent(at(pos), scene.level().getBlockState(at(pos)));
			scene.level().setBlockAndUpdate(at(pos), state);
		}

		void fill(BlockPos from, BlockPos to, Block block) {
			BlockPos.betweenClosedStream(from, to).map(BlockPos::immutable).forEach(pos -> set(pos, block));
		}

		void build() {
			fill(new BlockPos(-halfWidth - 1, 0, back - 1), new BlockPos(halfWidth + 1, ROOF, front), Blocks.STONE);
			fill(new BlockPos(-halfWidth, 0, back), new BlockPos(halfWidth, ROOF - 1, front - 1), Blocks.AIR);
			set(window(), Blocks.GLASS);
			settleLight();
		}

		void roof(Block block) {
			fill(new BlockPos(-halfWidth, ROOF, back), new BlockPos(halfWidth, ROOF, front - 1), block);
			settleLight();
		}

		/** Puts up or takes down a wall inside, between the player and the window. */
		void partition(Block block) {
			fill(new BlockPos(-halfWidth, 0, front - 2), new BlockPos(halfWidth, ROOF - 1, front - 2), block);
		}

		/**
		 * Waits for the light, which is worked out on another thread, as the sky can seem to reach indoors until then.
		 * Each chunk has to be waited for by itself, and a hut can stand in as many as four.
		 */
		void settleLight() {
			ThreadedLevelLightEngine light = scene.level().getChunkSource().getLightEngine();
			BlockPos from = at(new BlockPos(-halfWidth - 1, 0, back - 1));
			BlockPos to = at(new BlockPos(halfWidth + 1, 0, front + 1));
			ChunkPos.rangeClosed(ChunkPos.containing(from), ChunkPos.containing(to)).forEach(chunk -> {
				CompletableFuture<?> lit = light.waitForPendingTasks(chunk.x(), chunk.z());
				long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
				while (!lit.isDone()) {
					scene.helper().assertTrue(System.nanoTime() < deadline, "the light should settle");
					light.tryScheduleUpdate();
					LockSupport.parkNanos(100_000);
				}
			});
		}

		void remove() {
			before.forEach(scene.level()::setBlockAndUpdate);
			before.clear();
			settleLight();
		}

		StrangerPayload appear() {
			TestPlayers.takeStrangersSentTo(scene.player());
			scene.helper().assertTrue(StrangerDirector.appearAtWindow(scene.player()), "the stranger should come to the window");
			scene.helper().assertTrue(StrangerDirector.hasSighting(scene.player()), "the sighting should be on");
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(scene.player());
			scene.helper().assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR), "what is sent as it appears");
			return sent.getFirst();
		}

		void assertNone(String where) {
			TestPlayers.takeStrangersSentTo(scene.player());
			scene.helper().assertFalse(StrangerDirector.appearAtWindow(scene.player()), "it should not come " + where);
			scene.helper().assertFalse(StrangerDirector.hasSighting(scene.player()), "there should be no sighting " + where);
			scene.helper().assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player()), List.of(), "sent " + where);
		}
	}

	private static void withHut(GameTestHelper helper, Consumer<Hut> body) {
		withHut(helper, 1, -1, 7, body);
	}

	private static void withHut(GameTestHelper helper, int halfWidth, int back, int front, Consumer<Hut> body) {
		withPlayer(helper, scene -> {
			Hut hut = new Hut(scene, halfWidth, back, front, new LinkedHashMap<>());
			try {
				hut.build();
				body.accept(hut);
			} finally {
				hut.remove();
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void standsOutsideTheGlass(GameTestHelper helper) {
		withHut(helper, hut -> {
			ServerPlayer player = hut.scene.player();
			StrangerPayload seen = hut.appear();
			helper.assertValueEqual(seen.peek(), Vec3.atBottomCenterOf(hut.at(hut.outside())), "where it stands");
			helper.assertValueEqual(seen.hide(), seen.peek(), "where it would hide");
			Vec3 toStranger = seen.peek().subtract(player.position()).normalize();
			helper.assertTrue(Vec3.directionFromRotation(0, seen.yaw()).dot(toStranger) < -0.999, "it should face them");
			helper.assertTrue(StrangerCover.canSee(player, seen.peek(), HEAD), "its head should be in sight");
			helper.assertValueEqual(hut.scene.pass(100), List.of(), "sent while it looks in");

			StrangerDirector.end(player);
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(player);
			helper.assertValueEqual(sent, List.of(new StrangerPayload(StrangerPayload.GONE, seen.peek(), seen.hide(),
					seen.yaw(), seen.form(), seen.slipTicks())), "what is sent as it is ended");
		});
	}

	/** From nearer than it leaves at, it would be gone as soon as it came. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneWhenThePlayerComesClose(GameTestHelper helper) {
		int vanish = EldritchHorror.config().stranger().windowVanishDistance();
		withHut(helper, hut -> {
			StrangerPayload seen = hut.appear();
			hut.scene.moveTo(seen.peek().subtract(0, 0, vanish + 0.1));
			helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while they are not yet close");
			hut.scene.moveTo(seen.peek().subtract(0, 0, vanish));
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent as they come close");
			helper.assertValueEqual(hut.scene.pass(100), List.of(), "sent afterwards");
			hut.assertNone("to a window that they are close to");
		});
	}

	/** Five blocks by five, as an early house may be. The player has their back to the wall across from the window. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void worksInASmallRoom(GameTestHelper helper) {
		withHut(helper, 2, 0, 5, hut -> {
			hut.scene.moveTo(hut.scene.start().subtract(0, 0, 0.2));
			StrangerPayload seen = hut.appear();
			helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while they keep to the wall");
			hut.scene.moveTo(seen.peek().subtract(0, 0, 3.1));
			helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent as they cross the room");
			hut.scene.moveTo(seen.peek().subtract(0, 0, 3));
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent within three blocks of it");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneWhenLookedAwayFromAfterBeingSeen(GameTestHelper helper) {
		int angle = EldritchHorror.config().stranger().seenAngle();
		withHut(helper, hut -> {
			hut.appear();
			for (float yaw : new float[] {180, angle + 2, -angle - 2}) {
				hut.scene.player().setYRot(yaw);
				helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while they look " + yaw + " degrees off");
				hut.partition(Blocks.STONE);
				helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent once it is out of sight, never seen at " + yaw);
				hut.partition(Blocks.AIR);
			}
			hut.partition(Blocks.STONE);
			hut.scene.player().setYRot(0);
			helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while they look its way through a wall");
			hut.partition(Blocks.AIR);

			hut.scene.player().setYRot(angle - 1);
			hut.scene.pass(1);
			hut.scene.player().setYRot(180);
			helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while it is in view, though their back is turned");
			hut.partition(Blocks.STONE);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once it is out of sight");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneWhenTheGlassIsBroken(GameTestHelper helper) {
		withHut(helper, hut -> {
			hut.scene.player().setYRot(180);
			for (Block block : List.of(Blocks.AIR, Blocks.STONE)) {
				hut.appear();
				hut.set(hut.window(), block);
				helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent with " + block + " for glass");
				hut.set(hut.window(), Blocks.GLASS);
			}
			hut.appear();
			hut.set(hut.outside(), Blocks.STONE);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent with a block where it stands");
		});
	}

	/** A player who goes out, or sees round the glass, would find it standing in the open. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void neverSeenButThroughGlass(GameTestHelper helper) {
		withHut(helper, hut -> {
			BlockPos belowWindow = hut.window().below();
			StrangerPayload seen = hut.appear();
			hut.scene.moveTo(hut.scene.start().add(10, 0, 12));
			helper.assertTrue(StrangerCover.canSee(hut.scene.player(), seen.peek(), HEAD), "it should be in view from outside");
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are outside");

			hut.scene.moveTo(hut.scene.start());
			seen = hut.appear();
			hut.scene.moveTo(hut.scene.start().add(0, 0, -6));
			helper.assertFalse(StrangerCover.canSee(hut.scene.player(), seen.peek(), HEAD), "the hut should hide it");
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are out behind the hut");

			hut.scene.moveTo(hut.scene.start());
			hut.appear();
			hut.set(belowWindow, Blocks.AIR);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once its feet show under the glass");
			hut.assertNone("where its feet would show under the glass");
			hut.set(belowWindow, Blocks.GLASS);
			hut.appear();
		});
	}

	/**
	 * From off to that side, the glass covers the middle of it, but not its near edge. From the lesser offset,
	 * no more than a hat brim or an arm would show.
	 */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void neverSeenThroughABrokenPaneBesideTheGlass(GameTestHelper helper) {
		withHut(helper, 3, -1, 7, hut -> {
			for (double offset : new double[] {-2.6, -2, 2, 2.6}) {
				int side = (int) Math.signum(offset);
				BlockPos beside = hut.window().east(side);
				// Nowhere to stand outside the other pane, so that it always comes to the same one.
				BlockPos groundBeside = hut.outside().offset(side, -1, 0);
				hut.set(groundBeside, Blocks.AIR);
				hut.set(beside, Blocks.GLASS);
				hut.scene.moveTo(hut.scene.start().add(offset, 0, 2.6));
				hut.appear();
				helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while both panes are whole, from " + offset);
				hut.set(beside, Blocks.AIR);
				helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE),
						"sent once the pane beside it is broken, from " + offset);
				hut.assertNone("where its edge would show beside the glass, from " + offset);
				hut.set(beside, Blocks.STONE);
				hut.set(groundBeside, Blocks.STONE);
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void neverSeenThroughADoorwayBesideTheGlass(GameTestHelper helper) {
		withHut(helper, 3, -1, 7, hut -> {
			for (int side : new int[] {-1, 1}) {
				BlockPos doorway = hut.window().east(side);
				hut.fill(doorway.below(), doorway, Blocks.AIR);
				hut.scene.moveTo(hut.scene.start());
				hut.appear();
				helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while they face the glass, side " + side);
				hut.scene.moveTo(hut.scene.start().add(2.6 * side, 0, 2.6));
				helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE),
						"sent once its edge shows in the doorway, side " + side);
				hut.assertNone("where its edge would show in the doorway, side " + side);
				hut.fill(doorway.below(), doorway, Blocks.STONE);
			}
		});
	}

	/** The lower half of an opening shows its shoulders and hides its head, and the upper half shows only the top of it. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void theTallFormIsNeverSeenAboveTheGlass(GameTestHelper helper) {
		BlockState upperHalf = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
		BlockState lowerHalf = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
		withHut(helper, hut -> {
			setSanity(hut.scene, EldritchHorror.config().sanity().tier2Below() - 1);
			SKINS.forEach((biome, form) -> hut.scene.inBiome(biome, () -> {
				for (BlockState opening : List.of(Blocks.AIR.defaultBlockState(), upperHalf, lowerHalf)) {
					helper.assertValueEqual(StrangerForm.values()[hut.appear().form()], form, "form");
					helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while the wall above the glass is whole");
					hut.set(hut.window().above(), opening);
					helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent with " + opening + " above");
					hut.assertNone("with " + opening + " above the glass");
					hut.set(hut.window().above(), Blocks.STONE);
				}
			}));
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void noWindowNoSighting(GameTestHelper helper) {
		withHut(helper, hut -> {
			BlockPos porch = hut.outside().above(4);
			BlockPos ground = hut.outside().below();
			ServerPlayer player = hut.scene.player();
			hut.set(hut.window(), Blocks.STONE);
			hut.assertNone("to a hut with no glass");
			hut.set(hut.window(), Blocks.BARRIER);
			hut.assertNone("to a barrier");
			hut.set(hut.window(), Blocks.GLASS);

			hut.set(ground, Blocks.AIR);
			hut.assertNone("where there is no floor outside");
			hut.set(ground, Blocks.STONE);

			hut.set(porch, Blocks.STONE);
			hut.settleLight();
			hut.assertNone("where there is a roof outside");
			hut.set(porch, Blocks.AIR);
			hut.settleLight();

			hut.partition(Blocks.STONE);
			hut.assertNone("to a window that they cannot see");
			hut.partition(Blocks.AIR);

			hut.roof(Blocks.AIR);
			hut.assertNone("to a player under open sky");
			hut.roof(Blocks.STONE);

			helper.assertTrue(StrangerCover.findWindow(player, StrangerForm.HAT_AND_COAT,
					configWith("{\"strangerWindowReach\": 6}")).isEmpty(), "a window out of reach should not be found");
			hut.appear();
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void aPaneCountsAsAWindow(GameTestHelper helper) {
		withHut(helper, hut -> {
			for (Block block : List.of(Blocks.GLASS_PANE, Blocks.STAINED_GLASS_PANE.red(), Blocks.STAINED_GLASS.blue())) {
				hut.set(hut.window(), block);
				hut.appear();
				helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while it looks in through " + block);
				StrangerDirector.end(hut.scene.player());
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void lastsNoLongerThanItsLifetime(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		int lifetime = always.stranger().windowLifetimeSeconds() * TICKS_PER_SECOND;
		withHut(helper, hut -> {
			hut.appear();
			helper.assertValueEqual(hut.scene.pass(lifetime - 1, always), List.of(), "sent while it waits");
			helper.assertValueEqual(hut.scene.pass(1, always), List.of(StrangerPayload.GONE), "sent when its time is up");
			helper.assertValueEqual(hut.scene.pages().size(), 0, "pages");
		});
	}

	/** Its head is above the window, which frames its chest. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void theTallFormFillsTheWindow(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withHut(helper, hut -> {
			BlockPos aboveItsShoulders = hut.outside().above(2);
			SKINS.forEach((biome, form) -> hut.scene.inBiome(biome, () -> {
				setSanity(hut.scene, c.sanity().tier2Below() - 1);
				StrangerPayload seen = hut.appear();
				helper.assertValueEqual(StrangerForm.values()[seen.form()], form, "form");
				helper.assertFalse(StrangerCover.canSee(hut.scene.player(), seen.peek(), form.height() - 0.2),
						"its head should be out of sight");
				helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while they look at it");
				StrangerDirector.end(hut.scene.player());

				// Glass, as anything else would keep the sky from the spot.
				hut.set(aboveItsShoulders, Blocks.GLASS);
				hut.settleLight();
				hut.assertNone("as " + form + " where there is room for two blocks only");
				setSanity(hut.scene, c.sanity().sanityMax());
				hut.appear();
				StrangerDirector.end(hut.scene.player());
				hut.set(aboveItsShoulders, Blocks.AIR);
				hut.settleLight();
			}));
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void leavesTheWindowWhenItWouldNotCome(GameTestHelper helper) {
		withHut(helper, hut -> {
			ServerPlayer player = hut.scene.player();
			hut.appear();
			player.setGameMode(GameType.SPECTATOR);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent to a spectator");
			hut.assertNone("to a spectator");
			player.setGameMode(GameType.SURVIVAL);

			helper.setTime(MIDNIGHT);
			hut.appear();
			startVisit(hut.scene);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent as a visit begins");
			hut.assertNone("during a visit");
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.not_now", "reply during a visit");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void commandBringsTheStrangerToTheWindow(GameTestHelper helper) {
		withHut(helper, hut -> {
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.at_window", "reply");
			helper.assertTrue(StrangerDirector.hasSighting(hut.scene.player()), "the sighting should be on");
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.already_watching", "second reply");
			StrangerDirector.end(hut.scene.player());
			hut.set(hut.window(), Blocks.STONE);
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.no_window", "reply with no window");
		});
	}

	private static String windowCommand(Hut hut) {
		return CommandGameTest.run(hut.scene.helper(),
				"eldritch stranger window " + hut.scene.player().getGameProfile().name());
	}

	/** The wall that serves as cover is in view through the window. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void chanceDecidesBetweenWindowAndCover(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		HorrorConfig never = configWith("{\"strangerWindowChance\": 0}");
		HorrorConfig always = configWith("{\"strangerWindowChance\": 1}");
		withHut(helper, hut -> {
			hut.scene.build(Blocks.STONE);
			Set<Boolean> outcomes = new HashSet<>();
			RandomSource seeds = RandomSource.create(1);
			for (int i = 0; i < 20; i++) {
				long seed = seeds.nextLong();
				boolean window = RandomSource.create(seed).nextDouble() < c.stranger().windowChance();
				assertFallsDue(hut.scene, c, RandomSource.create(seed), window);
				outcomes.add(window);
			}
			helper.assertValueEqual(outcomes.size(), 2, "kinds of sighting tried");
			assertFallsDue(hut.scene, never, RandomSource.create(), false);
			assertFallsDue(hut.scene, always, RandomSource.create(), true);

			StrangerDirector.setTicksUntilNext(hut.scene.player(), 1);
			helper.assertValueEqual(hut.scene.pass(1, always), List.of(StrangerPayload.APPEAR), "sent when it is time");
			assertFreshCountdown(helper, hut.scene.player());
			StrangerDirector.end(hut.scene.player());

			hut.scene.build(Blocks.AIR);
			assertFallsDue(hut.scene, never, RandomSource.create(), true);

			hut.set(hut.window(), Blocks.STONE);
			helper.assertFalse(StrangerDirector.fallDue(hut.scene.player(), always, RandomSource.create()),
					"it should not come with neither window nor cover");
			hut.remove();
			hut.scene.build(Blocks.STONE);
			assertFallsDue(hut.scene, always, RandomSource.create(), false);
		});
	}

	private static void assertFallsDue(StrangerScene scene, HorrorConfig config, RandomSource random, boolean atWindow) {
		TestPlayers.takeStrangersSentTo(scene.player());
		scene.helper().assertTrue(StrangerDirector.fallDue(scene.player(), config, random), "the stranger should come");
		StrangerPayload seen = TestPlayers.takeStrangersSentTo(scene.player()).getFirst();
		scene.helper().assertValueEqual(seen.peek().equals(seen.hide()), atWindow, "whether it is at the window");
		StrangerDirector.end(scene.player());
	}
}
