package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ConfigIO;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector.Start;
import io.github.thecrayonlord.eldritchhorror.world.StrangerCover;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the stranger's sightings. Each waits for the land around its player, then does everything
 * within one tick, in which it runs the player's sightings itself, and leaves no trace.
 */
public class StrangerGameTest {
	private static final String ENVIRONMENT = "eldritchhorror-gametest:director_night";
	private static final long NOON = 6000;
	private static final long DUSK = 12600;
	private static final long MIDNIGHT = 18000;
	private static final int TICKS_PER_SECOND = 20;
	private static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;
	private static final int WALL_DISTANCE = 30;
	private static final int WALL_HEIGHT = 3;
	private static final double HEAD = 1.7;

	/** A player who looks along +Z, where the wall is if there is one. */
	private record Scene(GameTestHelper helper, ServerLevel level, ServerPlayer player, Vec3 start) {
		List<BlockPos> wall() {
			BlockPos base = BlockPos.containing(start).offset(0, 0, WALL_DISTANCE);
			return BlockPos.betweenClosedStream(base, base.offset(1, WALL_HEIGHT - 1, 0)).map(BlockPos::immutable).toList();
		}

		void build(Block block) {
			wall().forEach(pos -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
		}

		/** Changes the highest layer of the wall, and leaves the two below it. */
		void topOfWall(Block block) {
			wall().stream().filter(pos -> pos.getY() == BlockPos.containing(start).getY() + WALL_HEIGHT - 1)
					.forEach(pos -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
		}

		/** Has the stranger appear, and returns what was sent. */
		StrangerPayload appear() {
			TestPlayers.takeStrangersSentTo(player);
			helper.assertTrue(StrangerDirector.appear(player), "the stranger should appear");
			helper.assertTrue(StrangerDirector.hasSighting(player), "the sighting should be on");
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(player);
			helper.assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR), "what is sent as it appears");
			return sent.getFirst();
		}

		/** Lets this many ticks pass for the player's sightings alone, and returns the actions sent. */
		List<Integer> pass(int ticks, HorrorConfig config) {
			TestPlayers.takeStrangersSentTo(player);
			for (int i = 0; i < ticks; i++) {
				StrangerDirector.tick(player, config);
			}
			return actions(TestPlayers.takeStrangersSentTo(player));
		}

		List<Integer> pass(int ticks) {
			return pass(ticks, EldritchHorror.config());
		}

		/** Walks the player straight towards the wall, to just within the distance at which it slips away. */
		void approach() {
			moveTo(start.add(0, 0, WALL_DISTANCE - 15));
		}

		/** Takes the player to the far side of the wall, with its back in view. */
		void circle() {
			moveTo(start.add(-10, 0, WALL_DISTANCE + 5));
		}

		void moveTo(Vec3 pos) {
			player.snapTo(pos.x, pos.y, pos.z, 0, 0);
		}

		List<ItemEntity> pages() {
			return level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(start)).inflate(80),
					item -> item.getItem().is(ModItems.TORN_PAGE));
		}
	}

	private static List<Integer> actions(List<StrangerPayload> sent) {
		return sent.stream().map(StrangerPayload::action).toList();
	}

	/** Runs the body by day for a player in open land, with a wall in front of them and no visit on. */
	private static void withWall(GameTestHelper helper, Consumer<Scene> body) {
		withPlayer(helper, scene -> {
			scene.build(Blocks.STONE);
			body.accept(scene);
		});
	}

	private static void withPlayer(GameTestHelper helper, Consumer<Scene> body) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.joinFarOff(helper);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, player);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(TestPlayers.step(() -> {
					BlockPos pos = player.blockPosition();
					int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
					Scene scene = new Scene(helper, level, player, Vec3.atBottomCenterOf(pos.atY(ground)));
					scene.moveTo(scene.start);
					isolated(scene, body);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	private static void isolated(Scene scene, Consumer<Scene> body) {
		ScreecherDirector.dismiss(scene.level.getServer());
		WorldHorror world = WorldHorror.get(scene.level.getServer());
		WorldState before = WorldState.of(world);
		long time = scene.level.getOverworldClockTime();
		try {
			scene.helper.setTime(NOON);
			body.accept(scene);
		} finally {
			ScreecherDirector.dismiss(scene.level.getServer());
			scene.build(Blocks.AIR);
			scene.pages().forEach(Entity::discard);
			scene.helper.setTime(time);
			before.restore(world);
		}
	}

	/** The settings with one of them changed. */
	private static HorrorConfig configWith(String json) {
		try {
			Path file = Files.createTempFile("eldritchhorror", ".json");
			try {
				Files.writeString(file, json);
				return ConfigIO.load(file);
			} finally {
				Files.delete(file);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void appearsHalfHiddenBehindCover(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			for (int i = 0; i < 20; i++) {
				StrangerPayload seen = scene.appear();
				assertHalfHidden(scene, seen, StrangerForm.HAT_AND_COAT);
				double distance = seen.peek().distanceTo(scene.player.position());
				helper.assertTrue(distance >= c.strangerMinDistance() && distance <= c.strangerMaxDistance(),
						"wrong distance: " + distance);
				helper.assertTrue(seen.peek().y == scene.start.y && seen.hide().y == scene.start.y,
						"it should stand on the ground");
				Vec3 toStranger = seen.peek().subtract(scene.player.position()).normalize();
				helper.assertTrue(Vec3.directionFromRotation(0, seen.yaw()).dot(toStranger) < -0.999, "it should face them");
				helper.assertValueEqual(seen.slipTicks(), c.strangerSlipTicks(), "ticks the slip takes");
				StrangerDirector.end(scene.player);
				helper.assertFalse(StrangerDirector.hasSighting(scene.player), "the sighting should be over");
				helper.assertValueEqual(actions(TestPlayers.takeStrangersSentTo(scene.player)),
						List.of(StrangerPayload.GONE), "what is sent as it is ended");
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void noCoverNoSighting(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			assertNone(scene, "on bare ground");
			scene.build(Blocks.GLASS);
			assertNone(scene, "behind glass");
			scene.build(Blocks.STONE);
			scene.wall().stream().filter(pos -> pos.getY() > scene.start.y)
					.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			assertNone(scene, "behind a wall one block high");
			scene.build(Blocks.STONE);
			scene.player.setYRot(180);
			assertNone(scene, "with the cover behind the player");
			scene.moveTo(scene.start.add(0, 0, WALL_DISTANCE - EldritchHorror.config().strangerMinDistance() + 1));
			assertNone(scene, "with the cover too near");
			scene.moveTo(scene.start.add(0, 0, WALL_DISTANCE - EldritchHorror.config().strangerMaxDistance()));
			assertNone(scene, "with the cover too far away");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void commandBringsTheStranger(GameTestHelper helper) {
		withWall(helper, scene -> {
			helper.assertValueEqual(command(scene), "commands.eldritchhorror.stranger.watching", "reply");
			helper.assertTrue(StrangerDirector.hasSighting(scene.player), "the sighting should be on");
			helper.assertValueEqual(command(scene), "commands.eldritchhorror.stranger.already_watching", "second reply");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void hidesBehindASingleTrunkFromAnyDirection(GameTestHelper helper) {
		List<BlockPos> directions = List.of(new BlockPos(0, 0, 30), new BlockPos(30, 0, 0), new BlockPos(21, 0, 21),
				new BlockPos(-21, 0, 21), new BlockPos(15, 0, 26), new BlockPos(-28, 0, -10));
		withPlayer(helper, scene -> {
			for (BlockPos direction : directions) {
				BlockPos foot = BlockPos.containing(scene.start).offset(direction);
				List<BlockPos> trunk = BlockPos.betweenClosedStream(foot, foot.above(3)).map(BlockPos::immutable).toList();
				try {
					trunk.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState()));
					scene.player.setYRot((float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ())));
					assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
					StrangerDirector.end(scene.player);
				} finally {
					trunk.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
				}
			}
		});
	}

	private static void assertHalfHidden(Scene scene, StrangerPayload seen, StrangerForm form) {
		double head = form.height() - 0.2;
		scene.helper.assertValueEqual(StrangerForm.values()[seen.form()], form, "form");
		for (double height : new double[] {0.1, form.height() / 2, head}) {
			scene.helper.assertFalse(StrangerCover.canSee(scene.player, seen.hide(), height),
					"the hiding spot should be out of sight at height " + height);
		}
		scene.helper.assertTrue(StrangerCover.canSee(scene.player, seen.peek(), head), "its head should be in sight");
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void coverMustBeAsTallAsTheForm(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			setSanity(scene, c.tier2Below() - 1);
			assertHalfHidden(scene, scene.appear(), StrangerForm.TALL_PALE);
			scene.topOfWall(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once the wall is too low");
			assertNone(scene, "in its tall form behind a wall two blocks high");

			setSanity(scene, c.sanityMax());
			assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
			StrangerDirector.end(scene.player);
			scene.topOfWall(Blocks.STONE);
			assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
		});
	}

	/** The tall form needs a third block of air, where the others would fit under a low roof. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void spotsNeedRoomForTheForm(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			// Leaves, as anything else would be taken for the top of the land.
			BlockPos behind = BlockPos.containing(scene.start).offset(0, 2, WALL_DISTANCE + 1);
			List<BlockPos> roof = BlockPos.betweenClosedStream(behind.offset(-2, 0, 0), behind.offset(3, 0, 1))
					.map(BlockPos::immutable).toList();
			try {
				roof.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState()));
				setSanity(scene, c.tier2Below() - 1);
				assertNone(scene, "in its tall form under leaves two blocks up");
				setSanity(scene, c.sanityMax());
				assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
			} finally {
				roof.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			}
		});
	}

	private static void setSanity(Scene scene, double sanity) {
		PlayerHorror.set(scene.player, PlayerHorror.get(scene.player).withSanity(sanity));
	}

	/** None appears while there is one already. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void oneSightingAtATime(GameTestHelper helper) {
		withWall(helper, scene -> {
			scene.appear();
			helper.assertFalse(StrangerDirector.appear(scene.player), "a second should not appear");
			helper.assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player), List.of(), "sent for a second");
		});
	}

	private static void assertNone(Scene scene, String where) {
		TestPlayers.takeStrangersSentTo(scene.player);
		scene.helper.assertFalse(StrangerDirector.appear(scene.player), "it should not appear " + where);
		scene.helper.assertFalse(StrangerDirector.hasSighting(scene.player), "there should be no sighting " + where);
		scene.helper.assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player), List.of(), "sent " + where);
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void slipsAwayWhenApproached(GameTestHelper helper) {
		int slipTicks = EldritchHorror.config().strangerSlipTicks();
		withWall(helper, scene -> {
			scene.appear();
			helper.assertValueEqual(scene.pass(100), List.of(), "sent while they keep away");
			scene.approach();
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.SLIP), "sent as they come near");
			helper.assertValueEqual(scene.pass(slipTicks - 1), List.of(), "sent during the slip");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent at the end of the slip");
			helper.assertFalse(StrangerDirector.hasSighting(scene.player), "the sighting should be over");
			helper.assertValueEqual(scene.pass(100), List.of(), "sent afterwards");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void leavesInTheEndIfLeftAlone(GameTestHelper helper) {
		int lifetime = EldritchHorror.config().strangerLifetimeSeconds() * TICKS_PER_SECOND;
		withWall(helper, scene -> {
			scene.appear();
			helper.assertValueEqual(scene.pass(lifetime - 1), List.of(), "sent while it waits");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent when its time is up");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesIfCoverIsBroken(GameTestHelper helper) {
		withWall(helper, scene -> {
			scene.appear();
			scene.build(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once the wall is gone");

			scene.build(Blocks.STONE);
			scene.appear();
			scene.approach();
			scene.pass(1);
			scene.build(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent if that is during the slip");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesIfCircledDuringTheSlip(GameTestHelper helper) {
		withWall(helper, scene -> {
			StrangerPayload seen = scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(2), List.of(StrangerPayload.SLIP), "sent as they come near");
			scene.circle();
			helper.assertTrue(StrangerCover.canSee(scene.player, seen.hide(), HEAD), "the hiding spot should be in view");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they see behind the wall");
		});
	}

	/** Walking sideways would otherwise bring the whole of it into view beside its cover. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void slipsBehindWhenItsCoveredSideComesIntoView(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			BlockPos foot = BlockPos.containing(scene.start).offset(21, 0, 21);
			List<BlockPos> trunk = BlockPos.betweenClosedStream(foot, foot.above(3)).map(BlockPos::immutable).toList();
			try {
				trunk.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState()));
				// Often enough for it to peek out on both sides.
				for (int i = 0; i < 10; i++) {
					scene.moveTo(scene.start);
					scene.player.setYRot(-45);
					walkRound(scene, Vec3.atBottomCenterOf(foot), scene.appear());
				}
			} finally {
				trunk.forEach(pos -> scene.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			}
		});
	}

	/** Takes the player round the trunk towards the side on which the stranger peeks out, until it slips away. */
	private static void walkRound(Scene scene, Vec3 trunk, StrangerPayload seen) {
		Vec3 toTrunk = trunk.subtract(scene.start);
		Vec3 peekingSide = seen.peek().subtract(seen.hide()).normalize().scale(toTrunk.length());
		for (double angle = 0.25; angle <= 25; angle += 0.25) {
			double radians = Math.toRadians(angle);
			scene.moveTo(trunk.subtract(toTrunk.scale(Math.cos(radians))).add(peekingSide.scale(Math.sin(radians))));
			boolean exposed = isCoveredSideInView(scene, seen);
			List<Integer> sent = scene.pass(1);
			scene.helper.assertValueEqual(sent, exposed ? List.of(StrangerPayload.SLIP) : List.of(),
					"sent after " + angle + " degrees");
			if (exposed) {
				scene.helper.assertValueEqual(scene.pass(EldritchHorror.config().strangerSlipTicks()),
						List.of(StrangerPayload.GONE), "sent at the end of the slip");
				return;
			}
		}
		scene.helper.fail("its covered side should come into view within 25 degrees");
	}

	private static boolean isCoveredSideInView(Scene scene, StrangerPayload seen) {
		Vec3 side = seen.peek().add(seen.hide().subtract(seen.peek()).normalize().scale(0.3));
		double height = StrangerForm.values()[seen.form()].height();
		return StrangerCover.canSee(scene.player, side, height / 2) || StrangerCover.canSee(scene.player, side, height - 0.2);
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneAtOnceWhenThePlayerLandsBesideIt(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		withWall(helper, scene -> {
			// On the near side of the wall, from where the hiding spot is out of sight.
			StrangerPayload seen = scene.appear();
			scene.moveTo(seen.peek().subtract(0, 0, 5));
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent as they land beside it");

			scene.moveTo(scene.start);
			seen = scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(2, always), List.of(StrangerPayload.SLIP), "sent as they come near");
			scene.moveTo(seen.peek().subtract(0, 0, 5));
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent if that is during the slip");
			helper.assertValueEqual(scene.pages().size(), 0, "pages");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void aVisitEndsASighting(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		withWall(helper, scene -> {
			helper.setTime(MIDNIGHT);
			scene.appear();
			startVisit(scene);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent as a visit begins");
			ScreecherDirector.dismiss(scene.level.getServer());

			scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(2, always), List.of(StrangerPayload.SLIP), "sent as they come near");
			startVisit(scene);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent if that is during the slip");
			helper.assertValueEqual(scene.pages().size(), 0, "pages");
		});
	}

	private static void startVisit(Scene scene) {
		scene.helper.assertValueEqual(ScreecherDirector.startVisit(scene.level.getServer(), scene.player), Start.STARTED,
				"the visit");
	}

	private static String command(Scene scene) {
		return CommandGameTest.run(scene.helper, "eldritch stranger appear " + scene.player.getGameProfile().name());
	}

	/** What is sent at the end is what was sent at the start, whatever the settings are by then. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void everyPayloadCarriesTheSameSighting(GameTestHelper helper) {
		HorrorConfig slow = configWith("{\"strangerSlipTicks\": 31}");
		withWall(helper, scene -> {
			StrangerDirector.setTicksUntilNext(scene.player, 1);
			TestPlayers.takeStrangersSentTo(scene.player);
			StrangerDirector.tick(scene.player, slow);
			StrangerDirector.end(scene.player);
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(scene.player);
			helper.assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR, StrangerPayload.GONE), "actions");
			helper.assertValueEqual(sent.stream().map(StrangerPayload::slipTicks).toList(), List.of(31, 31), "slip ticks");
		});
	}

	/** From farther off than it slips away at, it would otherwise be seen standing in the open. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesIfCircledFromAfar(GameTestHelper helper) {
		withWall(helper, scene -> {
			StrangerPayload seen = scene.appear();
			scene.moveTo(scene.start.add(-25, 0, WALL_DISTANCE + 5));
			helper.assertTrue(seen.peek().distanceTo(scene.player.position())
					> EldritchHorror.config().strangerSlipDistance(), "they should not be near");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they see behind the wall");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesOnceThePlayerIsNotThere(GameTestHelper helper) {
		withWall(helper, scene -> {
			scene.appear();
			scene.player.setGameMode(GameType.SPECTATOR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent to a spectator");
			assertNone(scene, "to a spectator");
			scene.player.setGameMode(GameType.SURVIVAL);

			scene.appear();
			scene.player.setHealth(0);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent to the dead");
			assertNone(scene, "to the dead");
			scene.player.setHealth(20);

			scene.appear();
			scene.player.teleportTo(scene.level.getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are in the Nether");
			assertNone(scene, "in the Nether");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void seenByOnePlayerOnly(GameTestHelper helper) {
		withWall(helper, scene -> {
			ServerPlayer friend = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(friend, scene.start.add(1, 0, 0));
				TestPlayers.takeStrangersSentTo(friend);
				scene.appear();
				scene.approach();
				helper.assertValueEqual(scene.pass(EldritchHorror.config().strangerSlipTicks() + 1),
						List.of(StrangerPayload.SLIP, StrangerPayload.GONE), "sent to the player");
				helper.assertValueEqual(TestPlayers.takeStrangersSentTo(friend), List.of(), "sent to the one beside them");
				helper.assertFalse(StrangerDirector.hasSighting(friend), "the one beside them should have no sighting");
			} finally {
				TestPlayers.leave(friend);
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void leavesAPageSometimes(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		HorrorConfig never = configWith("{\"strangerLeaveChance\": 0}");
		int untilGone = always.strangerSlipTicks() + 1;
		withWall(helper, scene -> {
			StrangerPayload seen = scene.appear();
			scene.approach();
			scene.pass(untilGone - 1, always);
			helper.assertValueEqual(scene.pages().size(), 0, "pages before it is gone");
			scene.pass(1, always);
			helper.assertValueEqual(scene.pages().size(), 1, "pages after the slip");
			ItemEntity page = scene.pages().getFirst();
			helper.assertTrue(page.position().distanceTo(seen.peek()) < 0.01, "it should lie where the stranger stood");
			helper.assertValueEqual(page.getItem().getCount(), 1, "pages in the stack");
			int number = page.getItem().getOrDefault(ModItems.PAGE_NUMBER, 0);
			helper.assertTrue(number >= 1 && number <= 6, "page number: " + number);
			page.discard();

			scene.moveTo(scene.start);
			scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(untilGone, never), List.of(StrangerPayload.SLIP, StrangerPayload.GONE),
					"sent when it never leaves any");
			helper.assertValueEqual(scene.pages().size(), 0, "pages when it never leaves any");

			scene.moveTo(scene.start);
			scene.appear();
			scene.approach();
			scene.pass(2, always);
			scene.build(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent once the wall is gone");
			helper.assertValueEqual(scene.pages().size(), 0, "pages after broken cover");

			scene.build(Blocks.STONE);
			scene.moveTo(scene.start);
			scene.appear();
			scene.pass(always.strangerLifetimeSeconds() * TICKS_PER_SECOND, always);
			helper.assertFalse(StrangerDirector.hasSighting(scene.player), "its time should be up");
			helper.assertValueEqual(scene.pages().size(), 0, "pages when its time is up");

			scene.appear();
			scene.approach();
			scene.pass(2, always);
			scene.player.setGameMode(GameType.SPECTATOR);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent to a spectator");
			helper.assertValueEqual(scene.pages().size(), 0, "pages for a spectator");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void notDuringAVisit(GameTestHelper helper) {
		withWall(helper, scene -> {
			helper.setTime(MIDNIGHT);
			startVisit(scene);
			assertNone(scene, "during a visit");
			helper.assertValueEqual(command(scene), "commands.eldritchhorror.stranger.not_now", "reply during a visit");
			ScreecherDirector.dismiss(scene.level.getServer());
			scene.appear();
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void countdownRunsOnlyOnTheSurface(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			ServerPlayer player = scene.player;
			StrangerDirector.setTicksUntilNext(player, 1000);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left after ten on the surface");

			scene.moveTo(new Vec3(scene.start.x, scene.level.getMinY() - 1, scene.start.z));
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left underground");
			scene.moveTo(scene.start);

			player.setGameMode(GameType.SPECTATOR);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left as a spectator");
			player.setGameMode(GameType.SURVIVAL);

			player.setHealth(0);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left while dead");
			player.setHealth(20);

			player.teleportTo(scene.level.getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left in the Nether");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void comesWhenTheCountdownEnds(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withPlayer(helper, scene -> {
			StrangerDirector.setTicksUntilNext(scene.player, 2);
			helper.assertValueEqual(scene.pass(2), List.of(), "sent with no cover about");
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(scene.player),
					c.strangerRetrySeconds() * TICKS_PER_SECOND, "ticks until it tries again");

			scene.build(Blocks.STONE);
			StrangerDirector.setTicksUntilNext(scene.player, 2);
			helper.assertValueEqual(scene.pass(1), List.of(), "sent a tick early");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.APPEAR), "sent when it is time");
			assertFreshCountdown(helper, scene.player);
		});
	}

	private static void assertFreshCountdown(GameTestHelper helper, ServerPlayer player) {
		HorrorConfig c = EldritchHorror.config();
		int ticks = StrangerDirector.ticksUntilNext(player);
		helper.assertTrue(ticks >= c.strangerMinMinutes() * TICKS_PER_MINUTE
				&& ticks <= c.strangerMaxMinutes() * TICKS_PER_MINUTE, "ticks until the next: " + ticks);
	}

	/** As for anyone whose world was saved before there was a stranger. */
	@GameTest
	public void playerWithoutACountdownDrawsOne(GameTestHelper helper) {
		// Not on the server's player list, so nothing has given them one.
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		assertFreshCountdown(helper, player);
		helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), StrangerDirector.ticksUntilNext(player),
				"ticks left when asked again");
		helper.succeed();
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void countdownSurvivesDeathAndRelog(GameTestHelper helper) {
		withWall(helper, scene -> {
			StrangerDirector.setTicksUntilNext(scene.player, 12345);
			scene.appear();
			scene.player.setHealth(0);
			ServerPlayer respawned = scene.level.getServer().getPlayerList()
					.respawn(scene.player, false, Entity.RemovalReason.KILLED);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(respawned), 12345, "ticks left after death");
			helper.assertFalse(StrangerDirector.hasSighting(respawned), "a sighting should not outlive them");

			respawned.snapTo(scene.start.x, scene.start.y, scene.start.z, 0, 0);
			helper.assertTrue(StrangerDirector.appear(respawned), "it should appear again");
			TestPlayers.leave(respawned);
			ServerPlayer rejoined = TestPlayers.join(helper, scene.player.getGameProfile());
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(rejoined), 12345, "ticks left after logging in again");
			helper.assertFalse(StrangerDirector.hasSighting(rejoined), "a sighting should not be saved");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void formFollowsSanityAndTime(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			assertForm(scene, NOON, c.sanityMax(), StrangerForm.HAT_AND_COAT);
			assertForm(scene, NOON, c.tier2Below() - 1, StrangerForm.TALL_PALE);
			assertForm(scene, DUSK, c.sanityMax(), StrangerForm.ALMOST_VILLAGER);
			assertForm(scene, DUSK + c.strangerDuskTicks(), c.sanityMax(), StrangerForm.TALL_PALE);
			assertForm(scene, MIDNIGHT, c.sanityMax(), StrangerForm.TALL_PALE);
		});
	}

	private static void assertForm(Scene scene, long time, double sanity, StrangerForm form) {
		scene.helper.setTime(time);
		setSanity(scene, sanity);
		scene.helper.assertValueEqual(StrangerForm.values()[scene.appear().form()], form,
				"form at " + time + " with sanity " + sanity);
		StrangerDirector.end(scene.player);
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void almostAVillagerNearAVillage(GameTestHelper helper) {
		int distance = EldritchHorror.config().strangerVillageDistance();
		withWall(helper, scene -> {
			// Beyond the wall and to the side, so that it is not in the way.
			BlockPos lectern = BlockPos.containing(scene.start).offset(20, 0, WALL_DISTANCE + 10);
			try {
				scene.level.setBlockAndUpdate(lectern, Blocks.LECTERN.defaultBlockState());
				assertForm(scene, NOON, EldritchHorror.config().sanityMax(), StrangerForm.HAT_AND_COAT);
				helper.assertTrue(scene.level.getPoiManager().take(type -> type.is(PoiTypeTags.VILLAGE),
						(type, pos) -> pos.equals(lectern), lectern, 1).isPresent(), "a villager should be able to claim it");
				helper.assertTrue(StrangerCover.nearVillage(scene.level, lectern.offset(distance, 0, 0), distance), "near");
				helper.assertFalse(StrangerCover.nearVillage(scene.level, lectern.offset(distance + 1, 0, 0), distance), "far");
				assertForm(scene, NOON, EldritchHorror.config().sanityMax(), StrangerForm.ALMOST_VILLAGER);
			} finally {
				scene.level.setBlockAndUpdate(lectern, Blocks.AIR.defaultBlockState());
			}
		});
	}

	/* At the window */

	/**
	 * A roofed hut round the player, with no door and one window, which they face. Positions in it count
	 * from the block that the player's feet are in, and whatever was there before is put back.
	 */
	private record Hut(Scene scene, Map<BlockPos, BlockState> before) {
		static final BlockPos WINDOW = new BlockPos(0, 1, 7);
		/** Where the stranger's feet are when it looks in. */
		static final BlockPos OUTSIDE = new BlockPos(0, 0, 8);
		private static final int ROOF = 3;

		BlockPos at(BlockPos pos) {
			return BlockPos.containing(scene.start).offset(pos);
		}

		void set(BlockPos pos, Block block) {
			before.putIfAbsent(at(pos), scene.level.getBlockState(at(pos)));
			scene.level.setBlockAndUpdate(at(pos), block.defaultBlockState());
		}

		void fill(BlockPos from, BlockPos to, Block block) {
			BlockPos.betweenClosedStream(from, to).map(BlockPos::immutable).forEach(pos -> set(pos, block));
		}

		void build() {
			fill(new BlockPos(-2, 0, -2), new BlockPos(2, ROOF, 7), Blocks.STONE);
			fill(new BlockPos(-1, 0, -1), new BlockPos(1, ROOF - 1, 6), Blocks.AIR);
			set(WINDOW, Blocks.GLASS);
			settleLight();
		}

		void roof(Block block) {
			fill(new BlockPos(-1, ROOF, -1), new BlockPos(1, ROOF, 6), block);
			settleLight();
		}

		/** Puts up or takes down a wall inside, between the player and the window. */
		void partition(Block block) {
			fill(new BlockPos(-1, 0, 5), new BlockPos(1, ROOF - 1, 5), block);
		}

		/** Waits for the light, which is worked out on another thread, as the sky can seem to reach indoors until then. */
		void settleLight() {
			ThreadedLevelLightEngine light = scene.level.getChunkSource().getLightEngine();
			Stream.of(at(BlockPos.ZERO), at(OUTSIDE)).map(ChunkPos::containing).distinct().forEach(chunk -> {
				CompletableFuture<?> lit = light.waitForPendingTasks(chunk.x(), chunk.z());
				long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
				while (!lit.isDone()) {
					scene.helper.assertTrue(System.nanoTime() < deadline, "the light should settle");
					light.tryScheduleUpdate();
					LockSupport.parkNanos(100_000);
				}
			});
		}

		void remove() {
			before.forEach(scene.level::setBlockAndUpdate);
			before.clear();
			settleLight();
		}

		StrangerPayload appear() {
			TestPlayers.takeStrangersSentTo(scene.player);
			scene.helper.assertTrue(StrangerDirector.appearAtWindow(scene.player), "the stranger should come to the window");
			scene.helper.assertTrue(StrangerDirector.hasSighting(scene.player), "the sighting should be on");
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(scene.player);
			scene.helper.assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR), "what is sent as it appears");
			return sent.getFirst();
		}

		void assertNone(String where) {
			TestPlayers.takeStrangersSentTo(scene.player);
			scene.helper.assertFalse(StrangerDirector.appearAtWindow(scene.player), "it should not come " + where);
			scene.helper.assertFalse(StrangerDirector.hasSighting(scene.player), "there should be no sighting " + where);
			scene.helper.assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player), List.of(), "sent " + where);
		}
	}

	private static void withHut(GameTestHelper helper, Consumer<Hut> body) {
		withPlayer(helper, scene -> {
			Hut hut = new Hut(scene, new LinkedHashMap<>());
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
			ServerPlayer player = hut.scene.player;
			StrangerPayload seen = hut.appear();
			helper.assertValueEqual(seen.peek(), Vec3.atBottomCenterOf(hut.at(Hut.OUTSIDE)), "where it stands");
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
		int vanish = EldritchHorror.config().strangerWindowVanishDistance();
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

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneWhenLookedAwayFromAfterBeingSeen(GameTestHelper helper) {
		int angle = EldritchHorror.config().strangerSeenAngle();
		withHut(helper, hut -> {
			hut.appear();
			for (float yaw : new float[] {180, angle + 2, -angle - 2}) {
				hut.scene.player.setYRot(yaw);
				helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while they look " + yaw + " degrees off");
				hut.partition(Blocks.STONE);
				helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent once it is out of sight, never seen at " + yaw);
				hut.partition(Blocks.AIR);
			}
			hut.partition(Blocks.STONE);
			hut.scene.player.setYRot(0);
			helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while they look its way through a wall");
			hut.partition(Blocks.AIR);

			hut.scene.player.setYRot(angle - 1);
			hut.scene.pass(1);
			hut.scene.player.setYRot(180);
			helper.assertValueEqual(hut.scene.pass(5), List.of(), "sent while it is in view, though their back is turned");
			hut.partition(Blocks.STONE);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once it is out of sight");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneWhenTheGlassIsBroken(GameTestHelper helper) {
		withHut(helper, hut -> {
			hut.scene.player.setYRot(180);
			for (Block block : List.of(Blocks.AIR, Blocks.STONE)) {
				hut.appear();
				hut.set(Hut.WINDOW, block);
				helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent with " + block + " for glass");
				hut.set(Hut.WINDOW, Blocks.GLASS);
			}
			hut.appear();
			hut.set(Hut.OUTSIDE, Blocks.STONE);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent with a block where it stands");
		});
	}

	/** A player who goes out, or sees round the glass, would find it standing in the open. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void neverSeenButThroughGlass(GameTestHelper helper) {
		BlockPos belowWindow = Hut.WINDOW.below();
		withHut(helper, hut -> {
			StrangerPayload seen = hut.appear();
			hut.scene.moveTo(hut.scene.start.add(10, 0, 12));
			helper.assertTrue(StrangerCover.canSee(hut.scene.player, seen.peek(), HEAD), "it should be in view from outside");
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are outside");

			hut.scene.moveTo(hut.scene.start);
			seen = hut.appear();
			hut.scene.moveTo(hut.scene.start.add(0, 0, -6));
			helper.assertFalse(StrangerCover.canSee(hut.scene.player, seen.peek(), HEAD), "the hut should hide it");
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are out behind the hut");

			hut.scene.moveTo(hut.scene.start);
			hut.appear();
			hut.set(belowWindow, Blocks.AIR);
			helper.assertValueEqual(hut.scene.pass(1), List.of(StrangerPayload.GONE), "sent once its feet show under the glass");
			hut.assertNone("where its feet would show under the glass");
			hut.set(belowWindow, Blocks.GLASS);
			hut.appear();
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void noWindowNoSighting(GameTestHelper helper) {
		BlockPos ground = Hut.OUTSIDE.below();
		BlockPos porch = Hut.OUTSIDE.above(4);
		withHut(helper, hut -> {
			ServerPlayer player = hut.scene.player;
			hut.set(Hut.WINDOW, Blocks.STONE);
			hut.assertNone("to a hut with no glass");
			hut.set(Hut.WINDOW, Blocks.BARRIER);
			hut.assertNone("to a barrier");
			hut.set(Hut.WINDOW, Blocks.GLASS);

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
				hut.set(Hut.WINDOW, block);
				hut.appear();
				helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while it looks in through " + block);
				StrangerDirector.end(hut.scene.player);
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void lastsNoLongerThanItsLifetime(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		int lifetime = always.strangerWindowLifetimeSeconds() * TICKS_PER_SECOND;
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
		BlockPos aboveItsShoulders = Hut.OUTSIDE.above(2);
		withHut(helper, hut -> {
			setSanity(hut.scene, c.tier2Below() - 1);
			StrangerPayload seen = hut.appear();
			helper.assertValueEqual(StrangerForm.values()[seen.form()], StrangerForm.TALL_PALE, "form");
			helper.assertFalse(StrangerCover.canSee(hut.scene.player, seen.peek(), StrangerForm.TALL_PALE.height() - 0.2),
					"its head should be out of sight");
			helper.assertValueEqual(hut.scene.pass(10), List.of(), "sent while they look at it");
			StrangerDirector.end(hut.scene.player);

			// Glass, as anything else would keep the sky from the spot.
			hut.set(aboveItsShoulders, Blocks.GLASS);
			hut.settleLight();
			hut.assertNone("in its tall form where there is room for two blocks only");
			setSanity(hut.scene, c.sanityMax());
			hut.appear();
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void leavesTheWindowWhenItWouldNotCome(GameTestHelper helper) {
		withHut(helper, hut -> {
			ServerPlayer player = hut.scene.player;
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
			helper.assertTrue(StrangerDirector.hasSighting(hut.scene.player), "the sighting should be on");
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.already_watching", "second reply");
			StrangerDirector.end(hut.scene.player);
			hut.set(Hut.WINDOW, Blocks.STONE);
			helper.assertValueEqual(windowCommand(hut), "commands.eldritchhorror.stranger.no_window", "reply with no window");
		});
	}

	private static String windowCommand(Hut hut) {
		return CommandGameTest.run(hut.scene.helper,
				"eldritch stranger window " + hut.scene.player.getGameProfile().name());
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
				boolean window = RandomSource.create(seed).nextDouble() < c.strangerWindowChance();
				assertFallsDue(hut.scene, c, RandomSource.create(seed), window);
				outcomes.add(window);
			}
			helper.assertValueEqual(outcomes.size(), 2, "kinds of sighting tried");
			assertFallsDue(hut.scene, never, RandomSource.create(), false);
			assertFallsDue(hut.scene, always, RandomSource.create(), true);

			StrangerDirector.setTicksUntilNext(hut.scene.player, 1);
			helper.assertValueEqual(hut.scene.pass(1, always), List.of(StrangerPayload.APPEAR), "sent when it is time");
			assertFreshCountdown(helper, hut.scene.player);
			StrangerDirector.end(hut.scene.player);

			hut.scene.build(Blocks.AIR);
			assertFallsDue(hut.scene, never, RandomSource.create(), true);

			hut.set(Hut.WINDOW, Blocks.STONE);
			helper.assertFalse(StrangerDirector.fallDue(hut.scene.player, always, RandomSource.create()),
					"it should not come with neither window nor cover");
			hut.remove();
			hut.scene.build(Blocks.STONE);
			assertFallsDue(hut.scene, always, RandomSource.create(), false);
		});
	}

	private static void assertFallsDue(Scene scene, HorrorConfig config, RandomSource random, boolean atWindow) {
		TestPlayers.takeStrangersSentTo(scene.player);
		scene.helper.assertTrue(StrangerDirector.fallDue(scene.player, config, random), "the stranger should come");
		StrangerPayload seen = TestPlayers.takeStrangersSentTo(scene.player).getFirst();
		scene.helper.assertValueEqual(seen.peek().equals(seen.hide()), atWindow, "whether it is at the window");
		StrangerDirector.end(scene.player);
	}

	@GameTest
	public void tornPageShowsItsLine(GameTestHelper helper) {
		helper.assertValueEqual(ModItems.TORN_PAGE.getDefaultMaxStackSize(), 1, "largest stack");
		for (int number = 1; number <= 6; number++) {
			String key = "item.eldritchhorror.torn_page.line." + number;
			ItemStack page = ModItems.tornPage(number);
			List<Component> tooltip = page.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null,
					TooltipFlag.NORMAL);
			helper.assertTrue(tooltip.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents contents
					&& contents.getKey().equals(key)), "page " + number + " should show its line");
			helper.assertTrue(Language.getInstance().has(key), "there should be words for page " + number);
		}
		helper.succeed();
	}

	@GameTest
	public void strangerSurvivesTheConnection(GameTestHelper helper) {
		StrangerPayload sent = new StrangerPayload(StrangerPayload.SLIP, new Vec3(-1000.4, 64, 2000.5),
				new Vec3(-1000.5, 64, 2001.1), -123.5F, StrangerForm.TALL_PALE.ordinal(), 30);
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		StrangerPayload.CODEC.encode(buffer, sent);
		helper.assertValueEqual(StrangerPayload.CODEC.decode(buffer), sent, "what arrives");
		helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
		helper.succeed();
	}
}
