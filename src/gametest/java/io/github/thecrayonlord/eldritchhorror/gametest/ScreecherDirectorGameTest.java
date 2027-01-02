package io.github.thecrayonlord.eldritchhorror.gametest;

import com.mojang.datafixers.util.Either;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StageRules;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector.Start;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherSpawnPoint;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the screecher's visits. There is one director for the whole server, so all but the
 * last test wait for the land around their player and then do everything within one tick, in
 * which they run the director themselves and leave no trace.
 */
public class ScreecherDirectorGameTest {
	private static final String NIGHT = "eldritchhorror-gametest:director_night";
	private static final String SLEEP = "eldritchhorror-gametest:director_sleep";
	private static final long DAY = 24000;
	private static final long DUSK = 13000;
	private static final long NIGHT_TIME = 15000;
	private static final int TICKS_PER_SECOND = 20;
	private static final Adaptations ADAPTED = new Adaptations(List.of(DamageKind.FIRE), 1);

	private record Scene(GameTestHelper helper, MinecraftServer server, ServerLevel level, ServerPlayer player,
			WorldHorror world) {
		/** Lets this much time pass for the director alone. */
		void pass(int seconds) {
			for (int i = 0; i < seconds * TICKS_PER_SECOND; i++) {
				ScreecherDirector.tick(server);
			}
		}

		List<ScreecherEntity> screechers() {
			return List.copyOf(level.getEntities(ModEntities.SCREECHER, player.getBoundingBox().inflate(150),
					entity -> !entity.isRemoved()));
		}

		ScreecherEntity screecher() {
			helper.assertValueEqual(screechers().size(), 1, "screechers about");
			return screechers().getFirst();
		}

		void start() {
			helper.assertValueEqual(ScreecherDirector.startVisit(server, player), Start.STARTED, "start of the visit");
			helper.assertTrue(world.visitActive(), "the visit should be remembered as soon as it starts");
		}

		ScreecherEntity summon() {
			helper.assertValueEqual(ScreecherDirector.summon(server, player), Start.STARTED, "summoning");
			helper.assertTrue(world.visitActive(), "the visit should be remembered as soon as it starts");
			return screecher();
		}

		void assertOver(boolean dodged, Adaptations adaptations) {
			HorrorConfig c = EldritchHorror.config();
			helper.assertFalse(world.visitActive(), "the visit should be over");
			helper.assertValueEqual(world.lastVisitDodged(), dodged, "dodged");
			helper.assertValueEqual(world.adaptations(), adaptations, "adaptations");
			int least = dodged ? 4 : c.screecher().minNights();
			int most = dodged ? 8 : c.screecher().maxNights();
			helper.assertTrue(world.nightsUntilVisit() >= least && world.nightsUntilVisit() <= most,
					"nights until the next visit: " + world.nightsUntilVisit());
			helper.assertFalse(ScreecherDirector.dismiss(server), "nothing should be left to dismiss");
		}

		/** The screeches heard by this player since they were last asked about. */
		List<String> screeches(ServerPlayer listener) {
			return TestPlayers.takeSoundsSentTo(listener).stream()
					.filter(packet -> name(packet).startsWith("screech"))
					.map(Scene::name).toList();
		}

		private static String name(ClientboundSoundPacket packet) {
			return packet.getSound().value().location().getPath();
		}
	}

	private static void setStage(ServerPlayer player, int stage) {
		PlayerHorror.set(player, PlayerHorror.get(player).withAdvance(new StageRules.Advance(stage, false)));
	}

	/** Runs the body for a player at this stage in open land, with no visit on and FIRE resisted once. */
	private static void withTarget(GameTestHelper helper, int stage, Consumer<Scene> body) {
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
					setStage(player, stage);
					isolated(new Scene(helper, level.getServer(), level, player, WorldHorror.get(level.getServer())), body);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	private static void isolated(Scene scene, Consumer<Scene> body) {
		ScreecherDirector.dismiss(scene.server);
		WorldState before = WorldState.of(scene.world);
		long time = scene.level.getOverworldClockTime();
		try {
			// The clock runs on while the land loads.
			scene.helper.setTime(NIGHT_TIME);
			scene.world.setAdaptations(ADAPTED);
			scene.world.setLastVisitDodged(false);
			scene.world.setNightsUntilVisit(1000);
			scene.world.setLastTickedNight(NightTracker.nightIndex(scene.level));
			body.accept(scene);
		} finally {
			ScreecherDirector.dismiss(scene.server);
			scene.helper.setTime(time);
			before.restore(scene.world);
		}
	}

	/* The schedule */

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void scheduleIgnoresNightsWithNoEligiblePlayer(GameTestHelper helper) {
		withTarget(helper, 1, scene -> {
			scene.world.setNightsUntilVisit(5);
			helper.setTime(10 * DAY + DUSK);
			ScreecherDirector.tick(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 5, "nights left with nobody at stage 2");

			setStage(scene.player, 2);
			ScreecherDirector.tick(scene.server);
			ScreecherDirector.tick(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 4, "nights left after one night");

			helper.setTime(11 * DAY + 6000);
			ScreecherDirector.tick(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 4, "nights left by day");

			helper.setTime(16 * DAY + DUSK);
			ScreecherDirector.tick(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 3, "nights left after a jump of several days");
			helper.assertFalse(scene.world.visitActive(), "no visit is due yet");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void visitStartsWhenDue(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.world.setNightsUntilVisit(1);
			scene.player.setGameMode(GameType.SPECTATOR);
			helper.setTime(10 * DAY + DUSK);
			ScreecherDirector.tick(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 0, "nights left");
			helper.assertFalse(scene.world.visitActive(), "a spectator is no target");

			scene.player.setGameMode(GameType.SURVIVAL);
			helper.setTime(11 * DAY + DUSK);
			ScreecherDirector.tick(scene.server);
			helper.assertTrue(scene.world.visitActive(), "an overdue visit should start on the next night");
			scene.pass(151);
			scene.screecher();
		});
	}

	/** In a new world, for a player whose count has just earned them the second stage. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void firstVisitIsOnlyHeard(GameTestHelper helper) {
		withTarget(helper, 1, scene -> {
			HorrorConfig c = EldritchHorror.config();
			scene.world.setNightsUntilVisit(WorldHorror.TYPE.constructor().get().nightsUntilVisit());
			PlayerHorror.set(scene.player, PlayerHorror.fresh(c).withNightCount(c.nights().stageThresholds().getFirst()));
			int night = 10;
			while (!scene.world.visitActive()) {
				helper.assertTrue(night < 14, "the visit should come at most 3 nights into the second stage");
				helper.setTime(night * DAY + DUSK);
				NightTracker.tick(scene.player);
				TestPlayers.takeSoundsSentTo(scene.player);
				ScreecherDirector.tick(scene.server);
				if (!scene.world.visitActive()) {
					helper.setTime(night * DAY + DAY);
					NightTracker.tick(scene.player);
					night++;
				}
			}
			helper.assertValueEqual(PlayerHorror.get(scene.player).stage(), 2, "stage at the first visit");
			scene.pass(200);
			helper.assertValueEqual(scene.screeches(scene.player), List.of("screech_far", "screech_far"), "what is heard");
			helper.assertTrue(scene.screechers().isEmpty(), "nothing should come");
			scene.assertOver(false, ADAPTED);
		});
	}

	/* The warning */

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void stageTwoOnlyHears(GameTestHelper helper) {
		withTarget(helper, 2, scene -> {
			TestPlayers.takeSoundsSentTo(scene.player);
			scene.start();
			scene.pass(74);
			helper.assertValueEqual(scene.screeches(scene.player), List.of("screech_far"), "first screech");
			helper.assertTrue(scene.world.visitActive(), "a second screech is still to come");
			scene.pass(126);
			helper.assertValueEqual(scene.screeches(scene.player), List.of("screech_far"), "second screech");
			helper.assertTrue(scene.screechers().isEmpty(), "nothing should come");
			scene.assertOver(false, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void stageThreeArrives(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			TestPlayers.takeSoundsSentTo(scene.player);
			scene.start();
			scene.pass(1);
			List<ClientboundSoundPacket> first = TestPlayers.takeSoundsSentTo(scene.player);
			scene.pass(148);
			List<ClientboundSoundPacket> second = TestPlayers.takeSoundsSentTo(scene.player);
			helper.assertValueEqual(first.stream().map(Scene::name).toList(), List.of("screech_far"), "first screech");
			helper.assertValueEqual(second.stream().map(Scene::name).toList(), List.of("screech_near"), "second screech");
			helper.assertTrue(scene.screechers().isEmpty(), "it should not be here yet");

			scene.pass(21);
			ScreecherEntity screecher = scene.screecher();
			assertGoodSpot(helper, screecher, scene.player);
			Vec3 arrival = flatDirection(scene.player.position(), screecher.position());
			for (ClientboundSoundPacket sound : List.of(first.getFirst(), second.getFirst())) {
				Vec3 heardFrom = flatDirection(scene.player.position(), new Vec3(sound.getX(), sound.getY(), sound.getZ()));
				helper.assertTrue(arrival.dot(heardFrom) > 0.9, "the screech should come from where it will arrive");
			}
		});
	}

	private static Vec3 flatDirection(Vec3 from, Vec3 to) {
		return to.subtract(from).horizontal().normalize();
	}

	private static void assertGoodSpot(GameTestHelper helper, ScreecherEntity screecher, ServerPlayer target) {
		ServerLevel level = helper.getLevel();
		double distance = screecher.distanceTo(target);
		helper.assertTrue(distance >= 31 && distance <= 64, "distance from the target: " + distance);
		helper.assertTrue(level.noCollision(screecher), "it should not be inside a block");
		helper.assertTrue(level.getBlockState(screecher.blockPosition().below())
				.isFaceSturdy(level, screecher.blockPosition().below(), Direction.UP), "it should stand on solid ground");
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void screechesCarryAsFarAsTheGroup(GameTestHelper helper) {
		withTarget(helper, 2, scene -> {
			int radius = EldritchHorror.config().nights().groupRadius();
			ServerPlayer near = TestPlayers.join(helper);
			ServerPlayer far = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(near, scene.player.position().add(radius - 1, 0, 0));
				TestPlayers.moveTo(far, scene.player.position().add(radius + 1, 0, 0));
				scene.screeches(near);
				scene.screeches(far);
				scene.start();
				scene.pass(1);
				helper.assertValueEqual(scene.screeches(near), List.of("screech_far"), "heard within the radius");
				helper.assertValueEqual(scene.screeches(far), List.of(), "heard beyond the radius");
			} finally {
				TestPlayers.leave(near);
				TestPlayers.leave(far);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void targetLogsOutEndsVisit(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			scene.pass(10);
			TestPlayers.leave(scene.player);
			scene.pass(1);
			scene.assertOver(true, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void targetDeathEndsVisit(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			scene.pass(10);
			scene.player.setHealth(0);
			scene.pass(1);
			scene.assertOver(false, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void targetChangingDimensionEndsVisit(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			scene.pass(10);
			scene.player.teleportTo(scene.server.getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			scene.pass(1);
			scene.assertOver(true, ADAPTED);
			helper.assertValueEqual(ScreecherDirector.startVisit(scene.server, scene.player), Start.BAD_TARGET,
					"a visit to the Nether");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void dawnEndsTheWarning(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			scene.pass(10);
			helper.setTime(DAY);
			scene.pass(1);
			scene.assertOver(true, ADAPTED);
		});
	}

	/* Arriving */

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void neverAppearsInsideABlock(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			// Rows of pillars, with gaps too narrow for it, over half the land.
			Map<BlockPos, BlockState> changed = new HashMap<>();
			try {
				for (int x = -70; x <= 70; x += 2) {
					for (int z = -70; z <= 0; z += 2) {
						set(scene, changed, scene.player.blockPosition().offset(x, 2, z), Blocks.STONE);
					}
				}
				for (int i = 0; i < 40; i++) {
					assertGoodSpot(helper, scene.summon(), scene.player);
					helper.assertTrue(ScreecherDirector.dismiss(scene.server), "it should be dismissed");
				}
			} finally {
				changed.forEach((pos, state) -> scene.level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void appearsUnderLeaves(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			Map<BlockPos, BlockState> changed = new HashMap<>();
			try {
				BlockPos center = scene.player.blockPosition();
				for (BlockPos pos : BlockPos.betweenClosed(center.offset(-70, 3, -70), center.offset(70, 3, 70))) {
					set(scene, changed, pos.immutable(), Blocks.OAK_LEAVES);
				}
				ScreecherEntity screecher = scene.summon();
				helper.assertValueEqual(screecher.getBlockY(), center.getY(), "height at which it stands");
				helper.assertTrue(ScreecherDirector.dismiss(scene.server), "it should be dismissed");
			} finally {
				changed.forEach((pos, state) -> scene.level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			}
		});
	}

	private static void set(Scene scene, Map<BlockPos, BlockState> changed, BlockPos pos, Block block) {
		changed.putIfAbsent(pos, scene.level.getBlockState(pos));
		scene.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void prefersToAppearUnseen(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = ModEntities.SCREECHER.create(scene.level, EntitySpawnReason.EVENT);
			int distance = EldritchHorror.config().screecher().spawnDistance();
			// The player faces south, over open land.
			scene.player.setYHeadRot(0);
			Vec3 south = new Vec3(0, 0, 1);
			helper.assertTrue(ScreecherSpawnPoint.moveTo(screecher, scene.player, south.reverse()), "a spot behind");
			helper.assertTrue(Math.abs(screecher.distanceTo(scene.player) - distance) < 1, "behind them, it can be exact");
			helper.assertTrue(ScreecherSpawnPoint.moveTo(screecher, scene.player, south), "a spot in plain sight");
			helper.assertTrue(screecher.isInSightOf(scene.player), "with no cover it has to be seen");

			Map<BlockPos, BlockState> changed = new HashMap<>();
			try {
				BlockPos wall = scene.player.blockPosition().offset(8, 0, distance);
				for (BlockPos pos : BlockPos.betweenClosed(wall.offset(-3, 0, 0), wall.offset(3, 7, 0))) {
					set(scene, changed, pos.immutable(), Blocks.STONE);
				}
				helper.assertTrue(ScreecherSpawnPoint.moveTo(screecher, scene.player, south), "a spot behind the wall");
				helper.assertFalse(screecher.isInSightOf(scene.player), "it should use the wall as cover");
			} finally {
				changed.forEach((pos, state) -> scene.level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			}
		});
	}

	/** Puts the player in the lowest layer of the world, the only one below its sea level, in solid rock. */
	private static void bury(Scene scene) {
		BlockPos pos = scene.player.blockPosition();
		TestPlayers.moveTo(scene.player, Vec3.atBottomCenterOf(pos.atY(scene.level.getMinY() - 1)));
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void appearsInACaveNearATargetUnderground(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			bury(scene);
			ScreecherEntity screecher = ModEntities.SCREECHER.create(scene.level, EntitySpawnReason.EVENT);
			Vec3 south = new Vec3(0, 0, 1);
			helper.assertFalse(ScreecherSpawnPoint.moveTo(screecher, scene.player, south), "there is only rock");

			Map<BlockPos, BlockState> changed = new HashMap<>();
			try {
				BlockPos floor = scene.player.blockPosition().offset(0, 10, 50);
				for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-1, 1, -1), floor.offset(1, 5, 1))) {
					set(scene, changed, pos.immutable(), Blocks.AIR);
				}
				helper.assertTrue(ScreecherSpawnPoint.moveTo(screecher, scene.player, south), "there is a cave");
				helper.assertValueEqual(screecher.blockPosition(), floor.above(), "where it appears");
			} finally {
				changed.forEach((pos, state) -> scene.level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void givesUpOnASealedInTarget(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			bury(scene);
			helper.assertValueEqual(ScreecherDirector.summon(scene.server, scene.player), Start.NO_ROOM, "summoning");
			helper.assertFalse(scene.world.visitActive(), "no visit should have started");
			scene.start();
			scene.pass(155);
			helper.assertTrue(scene.world.visitActive(), "it should go on looking for a few seconds");
			scene.pass(10);
			helper.assertTrue(scene.screechers().isEmpty(), "it should not have come");
			scene.assertOver(true, ADAPTED);
		});
	}

	/* The end of a visit */

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void driveOffAddsAdaptation(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			screecher.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 200);
			helper.assertTrue(screecher.isDrivenOff(), "it should be driven off");
			helper.assertTrue(scene.world.visitActive(), "the visit should last until it is gone");
			for (int i = 0; i < 300 && !screecher.isRemoved(); i++) {
				screecher.tick();
			}
			helper.assertTrue(screecher.isRemoved(), "it should be gone");
			scene.assertOver(false, new Adaptations(List.of(DamageKind.FIRE, DamageKind.MELEE), 2));
		});
	}

	/** With nobody's hand in it, and then again with twice as much. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void itComesBackResistantToFire(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.world.setAdaptations(Adaptations.none());
			ScreecherEntity first = scene.summon();
			first.hurtServer(scene.level, first.damageSources().lava(), 600);
			helper.assertTrue(first.isDrivenOff(), "600 points of fire should drive it off");
			untilGone(scene, first);
			scene.assertOver(false, new Adaptations(List.of(DamageKind.FIRE), 1));

			ScreecherEntity second = scene.summon();
			second.hurtServer(scene.level, second.damageSources().lava(), 600);
			helper.assertFalse(second.isDrivenOff(), "the same again should not be enough");
			helper.assertValueEqual(second.damageThisVisit(), Map.of(DamageKind.FIRE, 75.0), "damage counted");
		});
	}

	/** As a world has it whose owner has lowered the limit: two more than that here. All stay saved until the next drive-off. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void onlyTheNewestOfTooManySavedResistancesCount(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			helper.assertValueEqual(EldritchHorror.config().screecher().maxAdaptations(), 5, "the limit");
			Adaptations saved = WorldHorror.TYPE.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
					{"adaptations": {"resisted": ["FIRE", "MELEE", "MELEE", "MAGIC", "FIRE", "OTHER", "OTHER"], "returns": 7}}
					""")).getOrThrow().adaptations();
			helper.assertValueEqual(saved.resisted().size(), 7, "resistances read");
			scene.world.setAdaptations(saved);

			ScreecherEntity screecher = scene.summon();
			DamageSource sword = scene.player.damageSources().playerAttack(scene.player);
			screecher.hurtServer(scene.level, sword, 100);
			screecher.hurtServer(scene.level, scene.player.damageSources().lava(), 100);
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.MELEE, 50.0, DamageKind.FIRE, 12.5),
					"damage counted");

			screecher.damageCooldownTime = 0;
			screecher.hurtServer(scene.level, sword, 1000);
			helper.assertTrue(screecher.isDrivenOff(), "it should be driven off");
			untilGone(scene, screecher);
			scene.assertOver(false, new Adaptations(List.of(DamageKind.MAGIC, DamageKind.FIRE, DamageKind.OTHER,
					DamageKind.OTHER, DamageKind.MELEE), 8));
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void beingRemovedCountsAsDodged(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.summon().discard();
			scene.assertOver(true, ADAPTED);
		});
	}

	/** Lets the screecher leave and its visit end, as the server's ticks would. */
	private static void untilGone(Scene scene, ScreecherEntity screecher) {
		for (int i = 0; i < 300 && !screecher.isRemoved(); i++) {
			screecher.tick();
			ScreecherDirector.tick(scene.server);
		}
		scene.helper.assertTrue(screecher.isRemoved(), "it should be gone");
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void huntingUntilDawnIsNotADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			screecher.tick();
			helper.setTime(DAY);
			untilGone(scene, screecher);
			scene.assertOver(false, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void killingItsTargetIsNotADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			scene.player.setHealth(0);
			untilGone(scene, screecher);
			scene.assertOver(false, ADAPTED);
		});
	}

	/** It is dodged even if dawn comes while it is on its way out. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void loggingOutOfTheHuntIsADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			ServerPlayer witness = TestPlayers.join(helper);
			try {
				TestPlayers.moveTo(witness, screecher.position().add(5, 0, 0));
				TestPlayers.leave(scene.player);
				screecher.tick();
				ScreecherDirector.tick(scene.server);
				helper.assertFalse(screecher.isRemoved(), "it should still be on its way out");
				helper.setTime(DAY);
				untilGone(scene, screecher);
			} finally {
				TestPlayers.leave(witness);
			}
			scene.assertOver(true, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void leavingTheHuntForTheNetherIsADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			scene.player.teleportTo(scene.server.getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			untilGone(scene, screecher);
			scene.assertOver(true, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void peacefulIsADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			Difficulty before = scene.level.getDifficulty();
			try {
				scene.start();
				scene.server.setDifficulty(Difficulty.PEACEFUL, true);
				scene.pass(170);
				scene.assertOver(true, ADAPTED);

				scene.server.setDifficulty(before, true);
				ScreecherEntity screecher = scene.summon();
				scene.server.setDifficulty(Difficulty.PEACEFUL, true);
				screecher.checkDespawn();
				helper.assertTrue(screecher.isRemoved(), "it should be gone");
				scene.assertOver(true, ADAPTED);
			} finally {
				scene.server.setDifficulty(before, true);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void restartAfterADriveOffIsNotADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			screecher.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 200);
			ScreecherDirector.tick(scene.server);
			ScreecherDirector.recover(scene.server);
			scene.assertOver(false, ADAPTED);
			screecher.discard();
		});
	}

	/** Beyond the range in which entities move it could neither hunt nor leave, and the visit would never end. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void visitEndsWhenItIsLeftFarBehind(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity screecher = scene.summon();
			scene.pass(1);
			helper.assertFalse(screecher.isRemoved(), "it should stay while it can move");
			screecher.setPos(screecher.position().add(5000, 0, 0));
			scene.pass(1);
			helper.assertTrue(screecher.isRemoved(), "it should be gone");
			scene.assertOver(true, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void dismissEndsAnyVisit(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			helper.assertTrue(ScreecherDirector.dismiss(scene.server), "a warning can be dismissed");
			scene.assertOver(false, ADAPTED);

			ScreecherEntity screecher = scene.summon();
			screecher.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 200);
			helper.assertTrue(ScreecherDirector.dismiss(scene.server), "a screecher can be dismissed");
			helper.assertTrue(screecher.isRemoved(), "it should be gone at once");
			scene.assertOver(false, ADAPTED);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void restartClearsActiveVisit(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			scene.start();
			ScreecherDirector.recover(scene.server);
			scene.assertOver(true, ADAPTED);
			scene.pass(200);
			helper.assertTrue(scene.screechers().isEmpty(), "the visit should not go on after a restart");

			// One that would only have been heard cannot be dodged.
			setStage(scene.player, 2);
			scene.start();
			ScreecherDirector.recover(scene.server);
			scene.assertOver(false, ADAPTED);

			scene.world.setNightsUntilVisit(2);
			ScreecherDirector.recover(scene.server);
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 2, "nights left after a restart with no visit on");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void restartForgetsAScreecherThatHadArrived(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ScreecherEntity old = scene.summon();
			ScreecherDirector.recover(scene.server);
			scene.assertOver(true, ADAPTED);

			// A real restart does not bring the entity back. One driven off and removed now must count for nothing.
			scene.world.setNightsUntilVisit(777);
			old.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 200);
			helper.assertTrue(old.isDrivenOff(), "it should be driven off");
			old.discard();
			helper.assertValueEqual(scene.world.adaptations(), ADAPTED, "adaptations");
			helper.assertValueEqual(scene.world.nightsUntilVisit(), 777, "nights until the next visit");
			helper.assertFalse(scene.world.visitActive(), "no visit should be on");
		});
	}

	/* Commands */

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void screecherCommands(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			String name = scene.player.getGameProfile().name();
			assertReply(helper, "dismiss", "no_visit");
			assertReply(helper, "visit " + name, "visit");
			assertReply(helper, "visit " + name, "already_active");
			assertReply(helper, "summon " + name, "already_active");
			helper.assertTrue(scene.screechers().isEmpty(), "a visit starts with a warning");
			assertReply(helper, "dismiss", "dismissed");
			assertReply(helper, "summon " + name, "summoned");
			scene.screecher();
			assertReply(helper, "dismiss", "dismissed");
			helper.assertTrue(scene.screechers().isEmpty(), "it should be gone");

			helper.setTime(6000);
			assertReply(helper, "visit " + name, "day");
			helper.setTime(DUSK);
			Difficulty before = scene.level.getDifficulty();
			try {
				scene.server.setDifficulty(Difficulty.PEACEFUL, true);
				assertReply(helper, "summon " + name, "peaceful");
			} finally {
				scene.server.setDifficulty(before, true);
			}
			bury(scene);
			assertReply(helper, "summon " + name, "no_room");
			scene.player.setGameMode(GameType.SPECTATOR);
			assertReply(helper, "summon " + name, "bad_target");
		});
	}

	private static void assertReply(GameTestHelper helper, String command, String key) {
		helper.assertValueEqual(CommandGameTest.run(helper, "eldritch screecher " + command),
				"commands.eldritchhorror.screecher." + key, "reply to " + command);
	}

	/* Sleep */

	private static BlockPos placeBed(ServerLevel level, BlockPos head) {
		BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		level.setBlock(head.south(), bed.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_CLIENTS);
		level.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_CLIENTS);
		return head;
	}

	private static Either<Player.BedSleepingProblem, Unit> goToBed(ServerPlayer player, BlockPos head) {
		ServerLevel level = player.level();
		BlockState state = level.getBlockState(head);
		BedBlock block = (BedBlock) state.getBlock();
		return player.startSleepInBed(block, state, block.getBedRule(level, head), head);
	}

	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void sleepRefusedWhenNear(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			int radius = EldritchHorror.config().screecher().sleepBlockRadius();
			ServerPlayer player = scene.player;
			BlockPos head = placeBed(scene.level, player.blockPosition().east());
			try {
				ScreecherEntity screecher = scene.summon();
				screecher.setPos(player.position().add(0, 0, radius - 1));
				helper.assertTrue(ScreecherDirector.blocksSleep(player), "it is near");
				helper.assertValueEqual(goToBed(player, head), Either.left(Player.BedSleepingProblem.NOT_SAFE),
						"the bed's answer while it is near");
				helper.assertFalse(player.isSleeping(), "the player should still be up");

				screecher.setPos(player.position().add(0, 0, radius + 1));
				helper.assertFalse(ScreecherDirector.blocksSleep(player), "it is far off");
				helper.assertTrue(goToBed(player, head).right().isPresent(), "the bed should take the player");
				player.stopSleepInBed(true, true);
			} finally {
				for (BlockPos pos : List.of(head, head.south())) {
					scene.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		});
	}

	/** A player who was in bed already as it arrived can sleep on. */
	@GameTest(environment = NIGHT, maxTicks = 2000)
	public void sleepingOnAfterItArrivesIsADodge(GameTestHelper helper) {
		withTarget(helper, 3, scene -> {
			ServerPlayer player = scene.player;
			BlockPos head = placeBed(scene.level, player.blockPosition().east());
			try {
				helper.assertTrue(goToBed(player, head).right().isPresent(), "the player should fall asleep");
				ScreecherEntity screecher = scene.summon();
				for (int i = 0; i <= ServerPlayer.SLEEP_DURATION; i++) {
					player.doTick();
				}
				scene.level.clockManager().moveToTimeMarker(scene.level.registryAccess().getOrThrow(WorldClocks.OVERWORLD),
						ClockTimeMarkers.WAKE_UP_FROM_SLEEP);
				player.stopSleepInBed(false, false);
				untilGone(scene, screecher);
				scene.assertOver(true, ADAPTED);
			} finally {
				for (BlockPos pos : List.of(head, head.south())) {
					scene.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		});
	}

	/** A real night skipped in a real bed, driven by the server's own ticks and events. */
	@GameTest(environment = SLEEP, maxTicks = 200)
	public void sleepAllowedWhenFarAndCountsAsDodge(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		WorldHorror world = WorldHorror.get(server);
		// The night is only skipped if everyone sleeps, so clear out anyone a failed test left behind.
		List.copyOf(level.players()).forEach(TestPlayers::leave);
		ScreecherDirector.dismiss(server);
		WorldState before = WorldState.of(world);
		helper.runBeforeTestEnd(() -> {
			ScreecherDirector.dismiss(server);
			before.restore(world);
		});

		helper.setTime(DUSK);
		BlockPos head = new BlockPos(3, 2, 3);
		helper.setBlock(head.below(), Blocks.STONE);
		helper.setBlock(head.south().below(), Blocks.STONE);
		placeBed(level, helper.absolutePos(head));
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(4.5, 2, 3.5)));
		Scene scene = new Scene(helper, server, level, player, world);
		helper.startSequence()
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					world.setAdaptations(ADAPTED);
					world.setLastTickedNight(NightTracker.nightIndex(level));
					setStage(player, 3);
					TestPlayers.takeSoundsSentTo(player);
					scene.start();
				}, player))
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(scene.screeches(player), List.of("screech_far"), "the warning");
					helper.assertTrue(goToBed(player, helper.absolutePos(head)).right().isPresent(),
							"the player should fall asleep during the warning");
					for (int i = 0; i <= ServerPlayer.SLEEP_DURATION; i++) {
						player.doTick();
					}
				}, player))
				.thenWaitUntil(() -> helper.assertFalse(player.isSleeping(), "the player should wake"))
				.thenIdle(2)
				.thenExecute(TestPlayers.step(() -> {
					scene.assertOver(true, ADAPTED);

					// A visit that would only have been heard cannot be dodged.
					helper.setTime(10 * DAY + DUSK);
					setStage(player, 2);
					scene.start();
				}, player))
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(goToBed(player, helper.absolutePos(head)).right().isPresent(), "a second sleep");
					for (int i = 0; i <= ServerPlayer.SLEEP_DURATION; i++) {
						player.doTick();
					}
				}, player))
				.thenWaitUntil(() -> helper.assertFalse(player.isSleeping(), "the player should wake again"))
				.thenExecute(TestPlayers.step(() -> {
					scene.assertOver(false, ADAPTED);
					before.restore(world);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}
}
