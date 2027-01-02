package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.net.PhantomPayload;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector.Start;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the phantoms that the server sends. Each waits for the land around its player, then does
 * everything within one tick and leaves no trace.
 */
public class PhantomGameTest {
	private static final String NIGHT = "eldritchhorror-gametest:director_night";
	private static final long NOON = 6000;
	private static final long MIDNIGHT = 18000;
	/** Just above and below where the third tier begins. The first stays above it through a second of the night. */
	private static final double TIER_TWO = 20.5;
	private static final double TIER_THREE = 19;

	private static final int ROOM_HEIGHT = 7;
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;

	private record Scene(GameTestHelper helper, ServerLevel level, ServerPlayer player) {
		/** Brings on every false thing that this player's sanity allows, and returns the phantoms among them. */
		List<PhantomPayload> force(double sanity) {
			TestPlayers.takePhantomsSentTo(player);
			setSanity(player, sanity);
			SanityTicker.forceEffects(player);
			return TestPlayers.takePhantomsSentTo(player);
		}

		/** Lets this many seconds pass for the player, holding their sanity still. */
		List<PhantomPayload> pass(int seconds, double sanity) {
			TestPlayers.takePhantomsSentTo(player);
			for (int i = 0; i < seconds; i++) {
				setSanity(player, sanity);
				SanityTicker.tick(player);
			}
			return TestPlayers.takePhantomsSentTo(player);
		}

		MinecraftServer server() {
			return level.getServer();
		}
	}

	private static void setSanity(ServerPlayer player, double sanity) {
		PlayerHorror.set(player, PlayerHorror.get(player).withSanity(sanity));
	}

	/** Runs the body at midnight for a player in open land, with no visit on. */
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
					TestPlayers.moveTo(player, Vec3.atBottomCenterOf(pos.atY(ground)));
					isolated(new Scene(helper, level, player), body);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	private static void isolated(Scene scene, Consumer<Scene> body) {
		ScreecherDirector.dismiss(scene.server());
		WorldHorror world = WorldHorror.get(scene.server());
		WorldState before = WorldState.of(world);
		long time = scene.level.getOverworldClockTime();
		try {
			scene.helper.setTime(MIDNIGHT);
			body.accept(scene);
		} finally {
			ScreecherDirector.dismiss(scene.server());
			scene.helper.setTime(time);
			before.restore(world);
		}
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void tierThreeSendsPhantomOnlyToThatPlayer(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			ServerPlayer calm = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(calm, scene.player.position());
				TestPlayers.takePhantomsSentTo(calm);
				List<PhantomPayload> seen = scene.force(TIER_THREE);
				helper.assertValueEqual(seen.size(), 1, "phantoms sent to the player");
				helper.assertValueEqual(seen.getFirst().lifetimeTicks(), 400, "lifetime");
				helper.assertValueEqual(seen.getFirst().vanishDistance(), 6, "distance at which it vanishes");
				helper.assertValueEqual(seen.getFirst().stareTicks(), 40, "ticks it can be stared at");
				helper.assertValueEqual(TestPlayers.takePhantomsSentTo(calm), List.of(), "phantoms sent to the one beside them");
			} finally {
				TestPlayers.leave(calm);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void noPhantomAboveTierThree(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			helper.assertValueEqual(scene.force(TIER_TWO), List.of(), "phantoms when forced in the second tier");
			helper.assertValueEqual(scene.pass(EldritchHorror.config().falseSenses().phantomMaxSeconds(), TIER_TWO), List.of(),
					"phantoms over time in the second tier");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void phantomNeverCreatesServerEntity(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			long before = entitiesAbout(scene);
			for (int i = 0; i < 20; i++) {
				helper.assertValueEqual(scene.force(TIER_THREE).size(), 1, "phantoms sent");
			}
			helper.assertValueEqual(entitiesAbout(scene), before, "entities in the world");
			helper.assertTrue(scene.level.getEntities(ModEntities.SCREECHER, everywhereNear(scene), entity -> true).isEmpty(),
					"there should be no screecher on the server");
			helper.assertFalse(WorldHorror.get(scene.server()).visitActive(), "it should not count as a visit");
		});
	}

	private static AABB everywhereNear(Scene scene) {
		return scene.player.getBoundingBox().inflate(100);
	}

	private static long entitiesAbout(Scene scene) {
		return StreamSupport.stream(scene.level.getAllEntities().spliterator(), false)
				.filter(entity -> everywhereNear(scene).contains(entity.position())).count();
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void phantomsComeAtTheirIntervals(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withPlayer(helper, scene -> {
			helper.assertValueEqual(scene.pass(c.falseSenses().phantomMinSeconds() - 1, TIER_THREE), List.of(),
				"phantoms too early");
			int seen = scene.pass(10 * c.falseSenses().phantomMaxSeconds(), TIER_THREE).size();
			int most = 10 * c.falseSenses().phantomMaxSeconds() / c.falseSenses().phantomMinSeconds() + 1;
			helper.assertTrue(seen >= 10 && seen <= most, "wrong number of phantoms: " + seen);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void noPhantomByDayOrForSomeoneNotThere(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			helper.setTime(NOON);
			helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms by day");
			helper.setTime(MIDNIGHT);

			scene.player.setGameMode(GameType.SPECTATOR);
			helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms for a spectator");
			scene.player.setGameMode(GameType.SURVIVAL);
			helper.assertValueEqual(scene.force(TIER_THREE).size(), 1, "phantoms once they are back");

			scene.player.setHealth(0);
			helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms for the dead");
			scene.player.setHealth(20);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void noPhantomNearAVisit(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			int radius = EldritchHorror.config().nights().groupRadius();
			ServerPlayer hunted = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(hunted, scene.player.position().add(radius - 1, 0, 0));
				helper.assertValueEqual(ScreecherDirector.startVisit(scene.server(), hunted), Start.STARTED, "the visit");
				helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms near the one it comes for");
				TestPlayers.moveTo(hunted, scene.player.position().add(radius + 1, 0, 0));
				helper.assertValueEqual(scene.force(TIER_THREE).size(), 1, "phantoms far from the one it comes for");
				ScreecherDirector.dismiss(scene.server());

				TestPlayers.moveTo(hunted, scene.player.position());
				helper.assertValueEqual(ScreecherDirector.summon(scene.server(), hunted), Start.STARTED, "summoning");
				TestPlayers.moveTo(hunted, scene.player.position().add(2 * radius, 0, 0));
				helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms near the real one");

				hunted.teleportTo(scene.server().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
				helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms near one whose target has just left");
			} finally {
				TestPlayers.leave(hunted);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void phantomStandsNearbyOutOfView(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		withPlayer(helper, scene -> {
			ServerPlayer player = scene.player;
			double nearest = Double.MAX_VALUE;
			double farthest = 0;
			for (int i = 0; i < 100; i++) {
				player.setYRot(i * 37);
				player.setYHeadRot(i * 37);
				player.setXRot(i % 3 * 80 - 80);
				List<PhantomPayload> seen = scene.force(TIER_THREE);
				helper.assertValueEqual(seen.size(), 1, "phantoms sent");
				Vec3 pos = seen.getFirst().pos();
				double distance = pos.distanceTo(player.position());
				nearest = Math.min(nearest, distance);
				farthest = Math.max(farthest, distance);
				helper.assertTrue(distance >= c.falseSenses().phantomMinDistance()
				&& distance <= c.falseSenses().phantomMaxDistance(),
						"wrong distance: " + distance);

				Vec3 toPhantom = pos.subtract(player.position()).horizontal().normalize();
				helper.assertTrue(Vec3.directionFromRotation(0, player.getYRot()).dot(toPhantom) <= 1e-6,
						"it should not appear in front of them");
				helper.assertTrue(Vec3.directionFromRotation(0, seen.getFirst().yaw()).dot(toPhantom) < -0.999,
						"it should face them");

				BlockPos floor = BlockPos.containing(pos).below();
				helper.assertTrue(scene.level.getBlockState(floor).isFaceSturdy(scene.level, floor, Direction.UP),
						"it should stand on solid ground");
				helper.assertTrue(scene.level.noCollision(ModEntities.SCREECHER.getDimensions().makeBoundingBox(pos)),
						"it should not be inside a block");
			}
			helper.assertTrue(farthest - nearest > 8, "the distance should vary: " + nearest + " to " + farthest);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void aHallucinationHasTheSameColour(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			try (LandsGameTest.Land land = new LandsGameTest.Land(scene.level, scene.player.blockPosition(), 48)) {
				land.set(Biomes.PLAINS);
				helper.assertValueEqual(scene.force(TIER_THREE).getFirst().colour(), ScreecherColour.BONE_GREY,
						"colour on the plains");
				land.set(Biomes.DESERT);
				helper.assertValueEqual(scene.force(TIER_THREE).getFirst().colour(), ScreecherColour.ASH_BLACK,
						"colour in the desert");
				land.set(Biomes.GROVE);
				helper.assertValueEqual(scene.force(TIER_THREE).getFirst().colour(), ScreecherColour.GRAVE_PALE,
						"colour in a grove");
			}
		});
	}

	/** On bare ground that is made for it, as most of the End is a void. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void hallucinationsComeInTheEnd(GameTestHelper helper) {
		inARoom(helper, Level.END, false);
	}

	/** In a cavern, as all of the Nether lies under a roof. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void hallucinationsComeInTheNether(GameTestHelper helper) {
		inARoom(helper, Level.NETHER, true);
	}

	/**
	 * Takes a player to a floor in another dimension, with or without walls and a roof, and checks that phantoms come
	 * there by night, at the slower rate, and only where there is room.
	 */
	private static void inARoom(GameTestHelper helper, ResourceKey<Level> dimension, boolean closed) {
		HorrorConfig c = EldritchHorror.config();
		ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
		BlockPos spot = new BlockPos(4008, 70, 4008);
		ChunkPos center = ChunkPos.containing(spot);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, center);
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		Map<BlockPos, BlockState> changed = new HashMap<>();
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(TestPlayers.step(() -> isolated(new Scene(helper, helper.getLevel(), player), scene -> {
					player.teleportTo(level, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), 0, 0, true);
					helper.assertTrue(player.level() == level, "they should be elsewhere");
					try {
						room(level, spot, 3, closed, changed);
						helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms where there is no room");
						room(level, spot, c.falseSenses().phantomMaxDistance() + 1, closed, changed);
						List<PhantomPayload> seen = scene.force(TIER_THREE);
						helper.assertValueEqual(seen.size(), 1, "phantoms where there is room");
						helper.assertValueEqual(seen.getFirst().pos().y, (double) spot.getY(), "the height of its feet");

						helper.assertValueEqual(scene.pass(4 * c.falseSenses().phantomMinSeconds() - 1, TIER_THREE),
								List.of(), "phantoms too early");
						helper.assertFalse(scene.pass(4 * c.falseSenses().phantomMaxSeconds(), TIER_THREE).isEmpty(),
								"one should come in the end");

						helper.setTime(NOON);
						helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms by day");
					} finally {
						changed.forEach((pos, state) -> level.setBlock(pos, state, QUIETLY));
						TestPlayers.leave(player);
						TestPlayers.unloadLandAround(level, center);
					}
				}), player))
				.thenSucceed();
	}

	/** Empties a room this far to each side, and clears away all else within a phantom's reach of it. */
	private static void room(ServerLevel level, BlockPos spot, int reach, boolean closed,
			Map<BlockPos, BlockState> changed) {
		BlockState fill = (closed ? Blocks.BEDROCK : Blocks.AIR).defaultBlockState();
		int most = EldritchHorror.config().falseSenses().phantomMaxDistance() + 2;
		for (BlockPos pos : BlockPos.betweenClosed(spot.offset(-most, closed ? -most : -1, -most),
				spot.offset(most, closed ? most : ROOM_HEIGHT, most))) {
			boolean inside = Math.abs(pos.getX() - spot.getX()) <= reach && Math.abs(pos.getZ() - spot.getZ()) <= reach;
			int up = pos.getY() - spot.getY();
			BlockState state = inside && up >= 0 && up < ROOM_HEIGHT ? Blocks.AIR.defaultBlockState()
					: inside && up == -1 ? Blocks.BEDROCK.defaultBlockState() : fill;
			BlockState before = level.getBlockState(pos);
			if (before != state) {
				changed.putIfAbsent(pos.immutable(), before);
				level.setBlock(pos, state, QUIETLY);
			}
		}
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void waitsAgainWhenThereIsNoRoom(GameTestHelper helper) {
		withPlayer(helper, scene -> {
			// In solid rock, in the lowest layer of the world.
			Vec3 surface = scene.player.position();
			TestPlayers.moveTo(scene.player,
					Vec3.atBottomCenterOf(scene.player.blockPosition().atY(scene.level.getMinY() - 1)));
			helper.assertValueEqual(scene.force(TIER_THREE), List.of(), "phantoms in solid rock");
			TestPlayers.moveTo(scene.player, surface);
			helper.assertValueEqual(scene.pass(EldritchHorror.config().falseSenses().phantomMinSeconds() - 1, TIER_THREE), List.of(),
					"phantoms before the next interval is over");
			helper.assertFalse(scene.pass(EldritchHorror.config().falseSenses().phantomMaxSeconds(), TIER_THREE).isEmpty(),
					"one should come after the next interval");
		});
	}

	@GameTest
	public void phantomSurvivesTheConnection(GameTestHelper helper) {
		PhantomPayload sent = new PhantomPayload(new Vec3(-1000.5, 64, 2000.5), -123.5F, 400, 6, 40,
				ScreecherColour.ASH_BLACK);
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
		PhantomPayload.CODEC.encode(buffer, sent);
		helper.assertValueEqual(PhantomPayload.CODEC.decode(buffer), sent, "what arrives");
		helper.assertValueEqual(buffer.readableBytes(), 0, "bytes left over");
		helper.succeed();
	}
}
