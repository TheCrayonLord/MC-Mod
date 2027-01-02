package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.ENVIRONMENT;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.HEAD;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.MIDNIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.NOON;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.WALL_DISTANCE;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.actions;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.assertFreshCountdown;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.configWith;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.setSanity;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.startVisit;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.withPlayer;

import com.mojang.authlib.GameProfile;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.core.StrangerPlace;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.world.Lands;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.Shoreline;
import io.github.thecrayonlord.eldritchhorror.world.StrangerCover;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the stranger's sightings. Each waits for the land around its player, then does everything
 * within one tick, in which it runs the player's sightings itself, and leaves no trace.
 */
public class StrangerGameTest {
	private static final long DUSK = 12600;

	/** Runs the body by day for a player in open land, with a wall in front of them and no visit on. */
	private static void withWall(GameTestHelper helper, Consumer<StrangerScene> body) {
		withPlayer(helper, scene -> {
			scene.build(Blocks.STONE);
			body.accept(scene);
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void appearsHalfHiddenBehindCover(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			for (int i = 0; i < 20; i++) {
				StrangerPayload seen = scene.appear();
				assertHalfHidden(scene, seen, StrangerForm.HAT_AND_COAT);
				double distance = seen.peek().distanceTo(scene.player().position());
				helper.assertTrue(distance >= c.stranger().minDistance() && distance <= c.stranger().maxDistance(),
						"wrong distance: " + distance);
				helper.assertTrue(seen.peek().y == scene.start().y && seen.hide().y == scene.start().y,
						"it should stand on the ground");
				Vec3 toStranger = seen.peek().subtract(scene.player().position()).normalize();
				helper.assertTrue(Vec3.directionFromRotation(0, seen.yaw()).dot(toStranger) < -0.999, "it should face them");
				helper.assertValueEqual(seen.slipTicks(), c.stranger().slipTicks(), "ticks the slip takes");
				StrangerDirector.end(scene.player());
				helper.assertFalse(StrangerDirector.hasSighting(scene.player()), "the sighting should be over");
				helper.assertValueEqual(actions(TestPlayers.takeStrangersSentTo(scene.player())),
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
			scene.wall().stream().filter(pos -> pos.getY() > scene.start().y)
					.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			assertNone(scene, "behind a wall one block high");
			scene.build(Blocks.STONE);
			scene.player().setYRot(180);
			assertNone(scene, "with the cover behind the player");
			scene.moveTo(scene.start().add(0, 0, WALL_DISTANCE - EldritchHorror.config().stranger().minDistance() + 1));
			assertNone(scene, "with the cover too near");
			scene.moveTo(scene.start().add(0, 0, WALL_DISTANCE - EldritchHorror.config().stranger().maxDistance()));
			assertNone(scene, "with the cover too far away");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void commandBringsTheStranger(GameTestHelper helper) {
		withWall(helper, scene -> {
			helper.assertValueEqual(command(scene), "commands.eldritchhorror.stranger.watching", "reply");
			helper.assertTrue(StrangerDirector.hasSighting(scene.player()), "the sighting should be on");
			helper.assertValueEqual(command(scene), "commands.eldritchhorror.stranger.already_watching", "second reply");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void hidesBehindASingleTrunkFromAnyDirection(GameTestHelper helper) {
		List<BlockPos> directions = List.of(new BlockPos(0, 0, 30), new BlockPos(30, 0, 0), new BlockPos(21, 0, 21),
				new BlockPos(-21, 0, 21), new BlockPos(15, 0, 26), new BlockPos(-28, 0, -10));
		withPlayer(helper, scene -> {
			for (BlockPos direction : directions) {
				BlockPos foot = BlockPos.containing(scene.start()).offset(direction);
				List<BlockPos> trunk = BlockPos.betweenClosedStream(foot, foot.above(3)).map(BlockPos::immutable).toList();
				try {
					trunk.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState()));
					scene.player().setYRot((float) Math.toDegrees(Math.atan2(-direction.getX(), direction.getZ())));
					assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
					StrangerDirector.end(scene.player());
				} finally {
					trunk.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
				}
			}
		});
	}

	private static void assertHalfHidden(StrangerScene scene, StrangerPayload seen, StrangerForm form) {
		double head = form.height() - 0.2;
		scene.helper().assertValueEqual(StrangerForm.values()[seen.form()], form, "form");
		for (double height : new double[] {0.1, form.height() / 2, head}) {
			scene.helper().assertFalse(StrangerCover.canSee(scene.player(), seen.hide(), height),
					"the hiding spot should be out of sight at height " + height);
		}
		scene.helper().assertTrue(StrangerCover.canSee(scene.player(), seen.peek(), head), "its head should be in sight");
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void coverMustBeAsTallAsTheForm(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			setSanity(scene, c.sanity().tier2Below() - 1);
			assertHalfHidden(scene, scene.appear(), StrangerForm.STITCHED_HIDE);
			scene.topOfWall(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once the wall is too low");
			assertNone(scene, "in its tall form behind a wall two blocks high");

			setSanity(scene, c.sanity().sanityMax());
			assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
			StrangerDirector.end(scene.player());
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
			BlockPos behind = BlockPos.containing(scene.start()).offset(0, 2, WALL_DISTANCE + 1);
			List<BlockPos> roof = BlockPos.betweenClosedStream(behind.offset(-2, 0, 0), behind.offset(3, 0, 1))
					.map(BlockPos::immutable).toList();
			try {
				roof.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState()));
				setSanity(scene, c.sanity().tier2Below() - 1);
				assertNone(scene, "in its tall form under leaves two blocks up");
				setSanity(scene, c.sanity().sanityMax());
				assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
			} finally {
				roof.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			}
		});
	}

	/** None appears while there is one already. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void oneSightingAtATime(GameTestHelper helper) {
		withWall(helper, scene -> {
			scene.appear();
			helper.assertFalse(StrangerDirector.appear(scene.player()), "a second should not appear");
			helper.assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player()), List.of(), "sent for a second");
		});
	}

	private static void assertNone(StrangerScene scene, String where) {
		TestPlayers.takeStrangersSentTo(scene.player());
		scene.helper().assertFalse(StrangerDirector.appear(scene.player()), "it should not appear " + where);
		scene.helper().assertFalse(StrangerDirector.hasSighting(scene.player()), "there should be no sighting " + where);
		scene.helper().assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player()), List.of(), "sent " + where);
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void slipsAwayWhenApproached(GameTestHelper helper) {
		int slipTicks = EldritchHorror.config().stranger().slipTicks();
		withWall(helper, scene -> {
			scene.appear();
			helper.assertValueEqual(scene.pass(100), List.of(), "sent while they keep away");
			scene.approach();
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.SLIP), "sent as they come near");
			helper.assertValueEqual(scene.pass(slipTicks - 1), List.of(), "sent during the slip");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent at the end of the slip");
			helper.assertFalse(StrangerDirector.hasSighting(scene.player()), "the sighting should be over");
			helper.assertValueEqual(scene.pass(100), List.of(), "sent afterwards");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void leavesInTheEndIfLeftAlone(GameTestHelper helper) {
		int lifetime = EldritchHorror.config().stranger().lifetimeSeconds() * TICKS_PER_SECOND;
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
			helper.assertTrue(StrangerCover.canSee(scene.player(), seen.hide(), HEAD), "the hiding spot should be in view");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they see behind the wall");
		});
	}

	/** Walking sideways would otherwise bring the whole of it into view beside its cover. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void slipsBehindWhenItsCoveredSideComesIntoView(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			BlockPos foot = BlockPos.containing(scene.start()).offset(21, 0, 21);
			List<BlockPos> trunk = BlockPos.betweenClosedStream(foot, foot.above(3)).map(BlockPos::immutable).toList();
			try {
				trunk.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState()));
				// Often enough for it to peek out on both sides.
				for (int i = 0; i < 10; i++) {
					scene.moveTo(scene.start());
					scene.player().setYRot(-45);
					walkRound(scene, Vec3.atBottomCenterOf(foot), scene.appear());
				}
			} finally {
				trunk.forEach(pos -> scene.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
			}
		});
	}

	/** Takes the player round the trunk towards the side on which the stranger peeks out, until it slips away. */
	private static void walkRound(StrangerScene scene, Vec3 trunk, StrangerPayload seen) {
		Vec3 toTrunk = trunk.subtract(scene.start());
		Vec3 peekingSide = seen.peek().subtract(seen.hide()).normalize().scale(toTrunk.length());
		for (double angle = 0.25; angle <= 25; angle += 0.25) {
			double radians = Math.toRadians(angle);
			scene.moveTo(trunk.subtract(toTrunk.scale(Math.cos(radians))).add(peekingSide.scale(Math.sin(radians))));
			boolean exposed = isCoveredSideInView(scene, seen);
			List<Integer> sent = scene.pass(1);
			scene.helper().assertValueEqual(sent, exposed ? List.of(StrangerPayload.SLIP) : List.of(),
					"sent after " + angle + " degrees");
			if (exposed) {
				scene.helper().assertValueEqual(scene.pass(EldritchHorror.config().stranger().slipTicks()),
						List.of(StrangerPayload.GONE), "sent at the end of the slip");
				return;
			}
		}
		scene.helper().fail("its covered side should come into view within 25 degrees");
	}

	private static boolean isCoveredSideInView(StrangerScene scene, StrangerPayload seen) {
		Vec3 side = seen.peek().add(seen.hide().subtract(seen.peek()).normalize().scale(0.3));
		double height = StrangerForm.values()[seen.form()].height();
		return StrangerCover.canSee(scene.player(), side, height / 2) || StrangerCover.canSee(scene.player(), side, height - 0.2);
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void goneAtOnceWhenThePlayerLandsBesideIt(GameTestHelper helper) {
		HorrorConfig always = configWith("{\"strangerLeaveChance\": 1}");
		withWall(helper, scene -> {
			// On the near side of the wall, from where the hiding spot is out of sight.
			StrangerPayload seen = scene.appear();
			scene.moveTo(seen.peek().subtract(0, 0, 5));
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent as they land beside it");

			scene.moveTo(scene.start());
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
			ScreecherDirector.dismiss(scene.level().getServer());

			scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(2, always), List.of(StrangerPayload.SLIP), "sent as they come near");
			startVisit(scene);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent if that is during the slip");
			helper.assertValueEqual(scene.pages().size(), 0, "pages");
		});
	}

	private static String command(StrangerScene scene) {
		return CommandGameTest.run(scene.helper(), "eldritch stranger appear " + scene.player().getGameProfile().name());
	}

	/** What is sent at the end is what was sent at the start, whatever the settings are by then. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void everyPayloadCarriesTheSameSighting(GameTestHelper helper) {
		HorrorConfig slow = configWith("{\"strangerSlipTicks\": 31}");
		withWall(helper, scene -> {
			StrangerDirector.setTicksUntilNext(scene.player(), 1);
			TestPlayers.takeStrangersSentTo(scene.player());
			StrangerDirector.tick(scene.player(), slow);
			StrangerDirector.end(scene.player());
			List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(scene.player());
			helper.assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR, StrangerPayload.GONE), "actions");
			helper.assertValueEqual(sent.stream().map(StrangerPayload::slipTicks).toList(), List.of(31, 31), "slip ticks");
		});
	}

	/** From farther off than it slips away at, it would otherwise be seen standing in the open. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesIfCircledFromAfar(GameTestHelper helper) {
		withWall(helper, scene -> {
			StrangerPayload seen = scene.appear();
			scene.moveTo(scene.start().add(-25, 0, WALL_DISTANCE + 5));
			helper.assertTrue(seen.peek().distanceTo(scene.player().position())
					> EldritchHorror.config().stranger().slipDistance(), "they should not be near");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they see behind the wall");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void vanishesOnceThePlayerIsNotThere(GameTestHelper helper) {
		withWall(helper, scene -> {
			scene.appear();
			scene.player().setGameMode(GameType.SPECTATOR);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent to a spectator");
			assertNone(scene, "to a spectator");
			scene.player().setGameMode(GameType.SURVIVAL);

			scene.appear();
			scene.player().setHealth(0);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent to the dead");
			assertNone(scene, "to the dead");
			scene.player().setHealth(20);

			scene.appear();
			scene.player().teleportTo(scene.level().getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.GONE), "sent once they are in the Nether");
			assertNone(scene, "in the Nether");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void seenByOnePlayerOnly(GameTestHelper helper) {
		withWall(helper, scene -> {
			ServerPlayer friend = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(friend, scene.start().add(1, 0, 0));
				TestPlayers.takeStrangersSentTo(friend);
				scene.appear();
				scene.approach();
				helper.assertValueEqual(scene.pass(EldritchHorror.config().stranger().slipTicks() + 1),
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
		int untilGone = always.stranger().slipTicks() + 1;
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

			scene.moveTo(scene.start());
			scene.appear();
			scene.approach();
			helper.assertValueEqual(scene.pass(untilGone, never), List.of(StrangerPayload.SLIP, StrangerPayload.GONE),
					"sent when it never leaves any");
			helper.assertValueEqual(scene.pages().size(), 0, "pages when it never leaves any");

			scene.moveTo(scene.start());
			scene.appear();
			scene.approach();
			scene.pass(2, always);
			scene.build(Blocks.AIR);
			helper.assertValueEqual(scene.pass(1, always), List.of(StrangerPayload.GONE), "sent once the wall is gone");
			helper.assertValueEqual(scene.pages().size(), 0, "pages after broken cover");

			scene.build(Blocks.STONE);
			scene.moveTo(scene.start());
			scene.appear();
			scene.pass(always.stranger().lifetimeSeconds() * TICKS_PER_SECOND, always);
			helper.assertFalse(StrangerDirector.hasSighting(scene.player()), "its time should be up");
			helper.assertValueEqual(scene.pages().size(), 0, "pages when its time is up");

			scene.appear();
			scene.approach();
			scene.pass(2, always);
			scene.player().setGameMode(GameType.SPECTATOR);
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
			ScreecherDirector.dismiss(scene.level().getServer());
			scene.appear();
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void countdownRunsOnlyOnTheSurface(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			ServerPlayer player = scene.player();
			StrangerDirector.setTicksUntilNext(player, 1000);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left after ten on the surface");

			scene.moveTo(new Vec3(scene.start().x, scene.level().getMinY() - 1, scene.start().z));
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left underground");
			scene.moveTo(scene.start());

			player.setGameMode(GameType.SPECTATOR);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left as a spectator");
			player.setGameMode(GameType.SURVIVAL);

			player.setHealth(0);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left while dead");
			player.setHealth(20);

			player.teleportTo(scene.level().getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			scene.pass(10);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(player), 990, "ticks left in the Nether");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void comesWhenTheCountdownEnds(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withPlayer(helper, scene -> {
			StrangerDirector.setTicksUntilNext(scene.player(), 2);
			helper.assertValueEqual(scene.pass(2), List.of(), "sent with no cover about");
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(scene.player()),
					c.stranger().retrySeconds() * TICKS_PER_SECOND, "ticks until it tries again");

			scene.build(Blocks.STONE);
			StrangerDirector.setTicksUntilNext(scene.player(), 2);
			helper.assertValueEqual(scene.pass(1), List.of(), "sent a tick early");
			helper.assertValueEqual(scene.pass(1), List.of(StrangerPayload.APPEAR), "sent when it is time");
			assertFreshCountdown(helper, scene.player());
		});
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
			StrangerDirector.setTicksUntilNext(scene.player(), 12345);
			scene.appear();
			scene.player().setHealth(0);
			ServerPlayer respawned = scene.level().getServer().getPlayerList()
					.respawn(scene.player(), false, Entity.RemovalReason.KILLED);
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(respawned), 12345, "ticks left after death");
			helper.assertFalse(StrangerDirector.hasSighting(respawned), "a sighting should not outlive them");

			respawned.snapTo(scene.start().x, scene.start().y, scene.start().z, 0, 0);
			helper.assertTrue(StrangerDirector.appear(respawned), "it should appear again");
			TestPlayers.leave(respawned);
			ServerPlayer rejoined = TestPlayers.join(helper, scene.player().getGameProfile());
			helper.assertValueEqual(StrangerDirector.ticksUntilNext(rejoined), 12345, "ticks left after logging in again");
			helper.assertFalse(StrangerDirector.hasSighting(rejoined), "a sighting should not be saved");
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void formFollowsSanityAndTime(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withWall(helper, scene -> {
			assertForm(scene, NOON, c.sanity().sanityMax(), StrangerForm.HAT_AND_COAT);
			assertForm(scene, NOON, c.sanity().tier2Below() - 1, StrangerForm.STITCHED_HIDE);
			assertForm(scene, DUSK, c.sanity().sanityMax(), StrangerForm.ALMOST_VILLAGER);
			assertForm(scene, DUSK + c.stranger().duskTicks(), c.sanity().sanityMax(), StrangerForm.STITCHED_HIDE);
			assertForm(scene, MIDNIGHT, c.sanity().sanityMax(), StrangerForm.STITCHED_HIDE);
		});
	}

	private static void assertForm(StrangerScene scene, long time, double sanity, StrangerForm form) {
		scene.helper().setTime(time);
		setSanity(scene, sanity);
		scene.helper().assertValueEqual(StrangerForm.values()[scene.appear().form()], form,
				"form at " + time + " with sanity " + sanity);
		StrangerDirector.end(scene.player());
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void almostAVillagerNearAVillage(GameTestHelper helper) {
		int distance = EldritchHorror.config().stranger().villageDistance();
		withWall(helper, scene -> {
			// Beyond the wall and to the side, so that it is not in the way.
			BlockPos lectern = BlockPos.containing(scene.start()).offset(20, 0, WALL_DISTANCE + 10);
			try {
				scene.level().setBlockAndUpdate(lectern, Blocks.LECTERN.defaultBlockState());
				assertForm(scene, NOON, EldritchHorror.config().sanity().sanityMax(), StrangerForm.HAT_AND_COAT);
				helper.assertTrue(scene.level().getPoiManager().take(type -> type.is(PoiTypeTags.VILLAGE),
						(type, pos) -> pos.equals(lectern), lectern, 1).isPresent(), "a villager should be able to claim it");
				helper.assertTrue(StrangerCover.nearVillage(scene.level(), lectern.offset(distance, 0, 0), distance), "near");
				helper.assertFalse(StrangerCover.nearVillage(scene.level(), lectern.offset(distance + 1, 0, 0), distance), "far");
				assertForm(scene, NOON, EldritchHorror.config().sanity().sanityMax(), StrangerForm.ALMOST_VILLAGER);
			} finally {
				scene.level().setBlockAndUpdate(lectern, Blocks.AIR.defaultBlockState());
			}
		});
	}

	/** Blocks that a test changes round the player, counted from the one that the player stands in. */
	private record Land(StrangerScene scene, Map<BlockPos, BlockState> before) {
		private static final int GROUND = -1;

		void fill(BlockPos from, BlockPos to, Block block) {
			BlockPos feet = BlockPos.containing(scene.start());
			BlockPos.betweenClosedStream(feet.offset(from), feet.offset(to)).map(BlockPos::immutable).forEach(pos -> {
				before.putIfAbsent(pos, scene.level().getBlockState(pos));
				scene.level().setBlockAndUpdate(pos, block.defaultBlockState());
			});
		}

		/** Water one block deep, level with the ground. */
		void dig(int x0, int z0, int x1, int z1) {
			fill(new BlockPos(x0, GROUND, z0), new BlockPos(x1, GROUND, z1), Blocks.WATER);
		}

		void restore() {
			before.forEach(scene.level()::setBlockAndUpdate);
			before.clear();
		}

		/** Digs this water, says whether it makes the place one by the water, and fills it up again. */
		void assertWater(boolean expected, String what, int x0, int z0, int x1, int z1) {
			dig(x0, z0, x1, z1);
			assertPlace(expected ? StrangerPlace.WATER : StrangerPlace.ELSEWHERE, what);
			restore();
		}

		void assertPlace(StrangerPlace place, String what) {
			scene.helper().assertValueEqual(Lands.strangerPlace(scene.player(), EldritchHorror.config()), place, what);
		}
	}

	private static void withLand(GameTestHelper helper, Consumer<Land> body) {
		withWall(helper, scene -> {
			Land land = new Land(scene, new LinkedHashMap<>());
			float rain = scene.level().getRainLevel(1);
			try {
				scene.level().setRainLevel(0);
				body.accept(land);
			} finally {
				scene.level().setRainLevel(rain);
				land.restore();
			}
		});
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void eachSkinHasItsPlace(GameTestHelper helper) {
		withLand(helper, land -> {
			StrangerScene scene = land.scene();
			assertSkin(scene, Biomes.PLAINS, StrangerForm.STITCHED_HIDE);
			assertSkin(scene, Biomes.SWAMP, StrangerForm.MOURNER);
			assertSkin(scene, Biomes.MANGROVE_SWAMP, StrangerForm.MOURNER);
			assertSkin(scene, Biomes.FOREST, StrangerForm.BRANCH_CROWN);
			assertSkin(scene, Biomes.TAIGA, StrangerForm.BRANCH_CROWN);

			land.dig(-10, 6, 10, 16);
			assertSkin(scene, Biomes.PLAINS, StrangerForm.MOURNER);
			assertForm(scene, NOON, EldritchHorror.config().sanity().sanityMax(), StrangerForm.HAT_AND_COAT);
			land.restore();
			land.dig(4, 4, 6, 6);
			assertSkin(scene, Biomes.FOREST, StrangerForm.MOURNER);
			land.restore();

			scene.level().setRainLevel(1);
			assertSkin(scene, Biomes.PLAINS, StrangerForm.MOURNER);
			assertSkin(scene, Biomes.FOREST, StrangerForm.MOURNER);
			assertSkin(scene, Biomes.SNOWY_PLAINS, StrangerForm.STITCHED_HIDE);
			assertSkin(scene, Biomes.SNOWY_TAIGA, StrangerForm.BRANCH_CROWN);
			assertSkin(scene, Biomes.DESERT, StrangerForm.STITCHED_HIDE);
			scene.level().setRainLevel(0);
			assertSkin(scene, Biomes.PLAINS, StrangerForm.STITCHED_HIDE);
		});
	}

	/** The form at midnight, while the land round the player is of this kind. */
	private static void assertSkin(StrangerScene scene, ResourceKey<Biome> biome, StrangerForm form) {
		scene.inBiome(biome, () -> {
			scene.helper().setTime(MIDNIGHT);
			scene.helper().assertValueEqual(StrangerForm.values()[scene.appear().form()], form,
					"skin in " + biome.identifier() + " with rain at " + scene.level().getRainLevel(1));
			StrangerDirector.end(scene.player());
		});
	}

	/** Rain on the roof still brings the one that it drips from. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void rainCountsIndoors(GameTestHelper helper) {
		withLand(helper, land -> land.scene().inBiome(Biomes.PLAINS, () -> {
			land.fill(new BlockPos(-1, 3, -1), new BlockPos(1, 3, 1), Blocks.STONE);
			land.scene().level().setRainLevel(1);
			land.assertPlace(StrangerPlace.WATER, "a roof in the rain");
			land.scene().level().setRainLevel(0);
			land.assertPlace(StrangerPlace.ELSEWHERE, "a roof with no rain");
		}));
	}

	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void aPuddleIsNotWater(GameTestHelper helper) {
		int reach = EldritchHorror.config().stranger().waterDistance();
		withLand(helper, land -> {
			land.assertPlace(StrangerPlace.ELSEWHERE, "dry land");
			land.assertWater(false, "one block of water", 3, 3, 3, 3);
			land.assertWater(false, "a pool 2 by 2", 3, 3, 4, 4);
			land.assertWater(false, "a ditch 2 wide", -8, 3, 8, 4);
			land.assertWater(true, "a pool 3 by 3", 3, 3, 5, 5);
			land.assertWater(true, "a pool whose near edge is just within reach", -1, reach - 1, 1, reach + 1);
			land.assertWater(false, "a pool just beyond reach", -1, reach + 1, 1, reach + 3);

			land.dig(3, 3, 5, 5);
			land.fill(new BlockPos(4, Land.GROUND, 4), new BlockPos(4, Land.GROUND, 4), Blocks.STONE);
			land.assertPlace(StrangerPlace.ELSEWHERE, "a ditch round a stone");
			land.restore();

			land.dig(3, 3, 5, 5);
			land.fill(new BlockPos(3, 3, 3), new BlockPos(5, 3, 5), Blocks.STONE);
			land.assertPlace(StrangerPlace.ELSEWHERE, "a pool under a roof");
		});
	}

	/** One chunk of land with none loaded round it, and water at its edge that would go on beyond. */
	@GameTest
	public void placeIsJudgedWithoutLoadingLand(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO).offset(320_000, 0, 320_000));
		level.getChunk(chunk.x(), chunk.z());
		int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, chunk.getMinBlockX(), chunk.getMinBlockZ()) - 1;
		BlockPos corner = new BlockPos(chunk.getMinBlockX(), ground, chunk.getMinBlockZ());
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		player.setPos(Vec3.atBottomCenterOf(corner.offset(5, 1, 8)));
		Map<BlockPos, BlockState> before = new LinkedHashMap<>();
		try {
			for (int width = 2; width <= 3; width++) {
				for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(width - 1, 0, 15))) {
					before.putIfAbsent(pos.immutable(), level.getBlockState(pos));
					setQuietly(level, pos, Blocks.WATER.defaultBlockState());
				}
				boolean wide = width == 3;
				helper.assertTrue(Shoreline.isPoolNear(level, player.position(), 12, 3) == wide,
						width + " blocks of water at the edge should " + (wide ? "" : "not ") + "count");
				StrangerPlace place = Lands.strangerPlace(player, EldritchHorror.config());
				helper.assertTrue((place == StrangerPlace.WATER) == wide, "nor make it " + place);
			}
			ChunkPos.rangeClosed(chunk, 3).filter(other -> !other.equals(chunk)).forEach(other -> helper.assertFalse(
					level.hasChunk(other.x(), other.z()), "asking should not load " + other + " by " + chunk));
		} finally {
			before.forEach((pos, state) -> setQuietly(level, pos, state));
		}
		helper.succeed();
	}

	/** Without these, the game itself would look at the blocks beyond the edge. */
	private static void setQuietly(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
	}

	/** Two friends side by side, of whom one has lost more sanity. */
	@GameTest(environment = ENVIRONMENT, maxTicks = 2000)
	public void onlyTheWatchedPlayerIsSentTheForm(GameTestHelper helper) {
		double low = EldritchHorror.config().sanity().tier2Below() - 1;
		withWall(helper, scene -> scene.inBiome(Biomes.FOREST, () -> {
			ServerPlayer friend = TestPlayers.join(helper, new GameProfile(UUID.randomUUID(), "friend"));
			try {
				friend.snapTo(scene.start().x + 1, scene.start().y, scene.start().z, 0, 0);
				PlayerHorror.set(friend, PlayerHorror.get(friend).withSanity(low));
				TestPlayers.takeStrangersSentTo(friend);
				assertHalfHidden(scene, scene.appear(), StrangerForm.HAT_AND_COAT);
				helper.assertValueEqual(TestPlayers.takeStrangersSentTo(friend), List.of(), "sent to the friend");

				helper.assertTrue(StrangerDirector.appear(friend), "it should appear to the friend too");
				List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(friend);
				helper.assertValueEqual(sent.size(), 1, "messages to the friend");
				helper.assertValueEqual(StrangerForm.values()[sent.getFirst().form()], StrangerForm.BRANCH_CROWN, "form");
				helper.assertValueEqual(TestPlayers.takeStrangersSentTo(scene.player()), List.of(), "sent to the first");
			} finally {
				TestPlayers.leave(friend);
			}
		}));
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
				new Vec3(-1000.5, 64, 2001.1), -123.5F, StrangerForm.STITCHED_HIDE.ordinal(), 30);
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		StrangerPayload.CODEC.encode(buffer, sent);
		helper.assertValueEqual(StrangerPayload.CODEC.decode(buffer), sent, "what arrives");
		helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
		helper.succeed();
	}
}
