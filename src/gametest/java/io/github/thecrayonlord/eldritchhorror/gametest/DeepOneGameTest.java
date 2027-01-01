package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.DeepOneScene.GROUND;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.DAWN;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tests of the Deep One itself: the hunt, the drag, the way back, and what it leaves alone. */
public class DeepOneGameTest {
	private static final int TIMEOUT = 2000;
	private static final HorrorConfig CONFIG = EldritchHorror.config();
	private static final int LIVE_LAND = 21;
	private static final long NIGHT_TIME = 15000;
	private static final int DRAIN = CONFIG.deepOneAirDrainSeconds() * TICKS_PER_SECOND;

	/* The hunt */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesOutOfTheWaterAndAttacks(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(1, deepOne::isUnderWater), "it should start under water");
			helper.assertTrue(scene.passUntil(20, () -> scene.player.getHealth() < health), "it should reach and hurt them");
			helper.assertFalse(deepOne.isInWater(), "on land");
			helper.assertTrue(deepOne.isAlive(), "and be none the worse for it");
		});
	}

	/** With time passing as it does in a game, and not in a scene, in which the game's own clock stands still. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void huntsAgainOnceItHasBeenBack(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos center = GauntScene.center(helper, LIVE_LAND);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, center);
		Map<BlockPos, BlockState> before = new HashMap<>();
		AtomicReference<ServerPlayer> player = new AtomicReference<>();
		AtomicReference<DeepOneEntity> deepOne = new AtomicReference<>();
		Runnable cleanUp = () -> {
			if (player.get() != null) {
				TestPlayers.leave(player.get());
				deepOne.get().discard();
				before.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			}
		};
		helper.runBeforeTestEnd(cleanUp);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(() -> {
					helper.setTime(NIGHT_TIME);
					Vec3 start = GauntScene.start(level, center);
					BlockPos water = BlockPos.containing(start).offset(0, -1, 9);
					for (BlockPos pos : BlockPos.betweenClosed(water.offset(-6, -3, -3), water.offset(6, 0, 9))) {
						before.put(pos.immutable(), level.getBlockState(pos));
						BlockPos in = pos.subtract(water);
						boolean wet = Math.abs(in.getX()) < 6 && in.getZ() > -3 && in.getZ() < 9 && in.getY() > -3;
						level.setBlock(pos, (wet ? Blocks.WATER : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
					}
					player.set(GauntScene.joinAnywhere(helper, start, 1));
					DeepOneEntity spawned = ModEntities.DEEP_ONE.create(level, EntitySpawnReason.EVENT);
					spawned.snapTo(Vec3.atBottomCenterOf(water.below(2)));
					spawned.setHomeWater(water);
					deepOne.set(spawned);
					level.addFreshEntity(spawned);
				})
				.thenWaitUntil(() -> helper.assertTrue(player.get().getHealth() < player.get().getMaxHealth(),
						"it should reach and hurt them"))
				.thenExecute(() -> player.get().setGameMode(GameType.CREATIVE))
				.thenWaitUntil(() -> helper.assertTrue(deepOne.get().isReturning() && deepOne.get().isUnderWater(),
						"it should go back with nobody to hunt"))
				.thenExecute(() -> {
					helper.assertFalse(deepOne.get().isRemoved(), "and wait there");
					player.get().setGameMode(GameType.SURVIVAL);
					player.get().setHealth(player.get().getMaxHealth());
				})
				.thenWaitUntil(() -> helper.assertTrue(player.get().getHealth() < player.get().getMaxHealth(),
						"it should come for them again"))
				.thenExecute(cleanUp)
				.thenSucceed();
	}

	/** Through open water, so that only its swimming counts. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void swimsFasterThanItWalks(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-4, 2, 4, 40, 3);
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 1));
			DeepOneEntity swimmer = scene.spawn(scene.spot(0, GROUND - 1, 30));
			swimmer.setHomeWater(scene.at(0, GROUND, 20));
			double swum = blocksCovered(scene, swimmer);
			swimmer.discard();
			DeepOneEntity walker = scene.spawn(scene.spot(0, 0, -18));
			walker.setHomeWater(scene.at(0, GROUND, 2));
			double walked = blocksCovered(scene, walker);
			helper.assertTrue(walked > 2 && swum > walked * 1.2, "in 2 seconds it swam " + swum + " and walked " + walked);
		});
	}

	private static double blocksCovered(DeepOneScene scene, DeepOneEntity deepOne) {
		scene.helper.assertTrue(scene.passUntil(5, () -> deepOne.getTarget() != null), "it should notice them");
		scene.pass(1);
		Vec3 from = deepOne.position();
		scene.pass(2);
		return deepOne.position().subtract(from).horizontalDistance();
	}

	/* The blow */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBlowTakesAirByTheSetting(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity deepOne = scene.spawn(scene.spot(1, 0, 0));
			deepOne.setHomeWater(scene.at(0, GROUND, 10));
			int full = scene.player.getMaxAirSupply();
			float health = scene.player.getHealth();
			strike(scene, deepOne, scene.player);
			helper.assertValueEqual(scene.player.getAirSupply(), full - DRAIN, "air after a blow");
			helper.assertTrue(scene.player.getHealth() < health, "it should hurt them too");
			Vec3 thrown = scene.player.getDeltaMovement();
			helper.assertTrue(Math.abs(thrown.z - CONFIG.deepOnePull()) < 1e-6 && Math.abs(thrown.x) < 1e-6,
					"they should be thrown straight towards the water: " + thrown);
			scene.player.setAirSupply(10);
			strike(scene, deepOne, scene.player);
			helper.assertValueEqual(scene.player.getAirSupply(), -20, "air after a blow that takes the last of it");
			deepOne.discard();
			scene.pass(1);
			helper.assertTrue(scene.player.getAirSupply() > 0, "on land it should come back: " + scene.player.getAirSupply());
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBlowInTheWaterDragsThemUnder(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			TestPlayers.moveTo(scene.player, scene.spot(0, GROUND, 15));
			scene.scene.tick();
			helper.assertTrue(scene.player.isInWater(), "the player should be swimming");
			strike(scene, scene.inLake(), scene.player);
			helper.assertValueEqual(scene.player.getDeltaMovement(), new Vec3(0, -CONFIG.deepOnePull(), 0), "speed");
		});
	}

	private static void strike(DeepOneScene scene, DeepOneEntity deepOne, ServerPlayer victim) {
		victim.damageCooldownTime = 0;
		scene.helper.assertTrue(deepOne.doHurtTarget(scene.level, victim), "the blow should land");
	}

	/** The player's client is told, and where it then says that they are is nearer to the water. */
	@GameTest(environment = NIGHT)
	public void aBlowMovesThePlayerTowardsTheWater(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		GauntScene.awaken(player);
		BlockPos.betweenClosed(0, 1, 0, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		Vec3 start = helper.absoluteVec(new Vec3(2.5, 2, 2.5));
		TestPlayers.acceptTeleport(player);
		TestPlayers.moveTo(player, start);
		DeepOneEntity deepOne = helper.spawn(ModEntities.DEEP_ONE, new Vec3(4.5, 2, 2.5));
		deepOne.setNoAi(true);
		BlockPos water = helper.absolutePos(new BlockPos(7, 1, 2));
		deepOne.setHomeWater(water);
		AtomicReference<Vec3> told = new AtomicReference<>();
		helper.startSequence()
				.thenIdle(2)
				.thenExecute(TestPlayers.step(() -> {
					TestPlayers.takePacketsSentTo(player, ClientboundSetEntityMotionPacket.class);
					helper.assertTrue(deepOne.doHurtTarget(helper.getLevel(), player), "the blow should land");
				}, player))
				.thenWaitUntil(() -> {
					TestPlayers.takePacketsSentTo(player, ClientboundSetEntityMotionPacket.class).stream()
							.filter(packet -> packet.id() == player.getId()).forEach(packet -> told.set(packet.movement()));
					helper.assertTrue(told.get() != null, "the client should be told of its speed");
				})
				.thenExecute(TestPlayers.step(() -> {
					// Away from the Deep One, which is on the side of the water, is where a blow would send them.
					Vec3 speed = told.get();
					// The test area may be turned any way round.
					Vec3 pull = Vec3.atCenterOf(water).subtract(start).horizontal().normalize().scale(CONFIG.deepOnePull());
					helper.assertTrue(speed.horizontal().closerThan(pull, 0.01), "speed: " + speed + ", not " + pull);
					Vec3 next = player.position().add(speed);
					player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(next.x, next.y, next.z, false, false));
					double nearer = start.distanceTo(Vec3.atCenterOf(water)) - player.position().distanceTo(Vec3.atCenterOf(water));
					helper.assertTrue(nearer > CONFIG.deepOnePull() * 0.9, "blocks nearer to the water: " + nearer);
					deepOne.discard();
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	/** Two players on the bed of the lake, one in diamond with the best there is against drowning, each with a Deep One. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void armourIsNoHelpAgainstDrowning(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			ServerPlayer bare = scene.player;
			ServerPlayer armoured = scene.scene.join(scene.spot(8, GROUND - 2, 15), 1);
			TestPlayers.moveTo(bare, scene.spot(-8, GROUND - 2, 15));
			Holder<Enchantment> respiration = scene.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(Enchantments.RESPIRATION);
			ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
			helmet.enchant(respiration, respiration.value().getMaxLevel());
			armoured.setItemSlot(EquipmentSlot.HEAD, helmet);
			armoured.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			armoured.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			armoured.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
			scene.scene.tick();

			int alone = secondsOfAir(scene, bare);
			int armouredAlone = secondsOfAir(scene, armoured);
			int bareTicks = ticksOfAirFromTheFirstBlow(scene, bare);
			int armouredTicks = ticksOfAirFromTheFirstBlow(scene, armoured);
			helper.assertTrue(armouredAlone > 2 * alone, "the helmet should help a diver: " + armouredAlone + " to " + alone);
			helper.assertTrue(armouredTicks < bareTicks * 1.5, "ticks of air: " + armouredTicks + " to " + bareTicks);
		});
	}

	/** How long a full breath lasts with a Deep One at them. How soon that notices them is chance, so it does not count. */
	private static int ticksOfAirFromTheFirstBlow(DeepOneScene scene, ServerPlayer victim) {
		DeepOneEntity deepOne = scene.spawn(victim.position().add(0, 0, 2));
		deepOne.setHomeWater(scene.lakeWater());
		victim.setHealth(victim.getMaxHealth());
		scene.helper.assertTrue(scene.passUntil(20, () -> {
			boolean struck = victim.getHealth() < victim.getMaxHealth();
			victim.setAirSupply(victim.getMaxAirSupply() - (struck ? DRAIN : 0));
			return struck;
		}), "it should strike");
		int ticks = 0;
		while (victim.getAirSupply() > 0 && ticks < 300) {
			// The blows would otherwise kill one without armour first.
			victim.setHealth(victim.getMaxHealth());
			scene.tick();
			ticks++;
		}
		deepOne.discard();
		return ticks;
	}

	private static int secondsOfAir(DeepOneScene scene, ServerPlayer diver) {
		diver.setAirSupply(diver.getMaxAirSupply());
		int seconds = 0;
		while (diver.getAirSupply() > 0 && seconds < 300) {
			for (int i = 0; i < TICKS_PER_SECOND; i++) {
				scene.player.setHealth(scene.player.getMaxHealth());
				diver.setHealth(diver.getMaxHealth());
				scene.scene.tick();
			}
			seconds++;
		}
		return seconds;
	}

	/* The way back */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goesNoFartherInlandThanItsRange(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			int range = CONFIG.deepOneLandRange();
			DeepOneEntity deepOne = scene.inLake();
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 11 - range - 5));
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(10, () -> deepOne.getTarget() != null), "it should notice them");
			double farthest = 0;
			for (int i = 0; i < 40 * TICKS_PER_SECOND && (i < 2 || !deepOne.isReturning()); i++) {
				scene.tick();
				farthest = Math.max(farthest, fromWater(scene, deepOne));
			}
			helper.assertTrue(deepOne.isReturning(), "it should turn back");
			helper.assertTrue(farthest > range - 1 && farthest < range + 1, "blocks from its water: " + farthest);
			helper.assertTrue(deepOne.getTarget() == scene.player, "with the player still in its sight");
			boolean back = false;
			for (int i = 0; i < 30 * TICKS_PER_SECOND && !back; i++) {
				scene.tick();
				helper.assertTrue(fromWater(scene, deepOne) < range + 1, "it should not go on");
				back = deepOne.isInWater();
			}
			helper.assertTrue(back, "it should go all the way back");
			helper.assertTrue(scene.player.getHealth() == health, "and the player be unharmed");
		});
	}

	private static double fromWater(DeepOneScene scene, DeepOneEntity deepOne) {
		return Vec3.atCenterOf(scene.lakeWater()).subtract(deepOne.position()).horizontalDistance();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goneUnderWaterAtDawn(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			helper.assertTrue(scene.passUntil(20, () -> fromWater(scene, deepOne) > 8), "it should come ashore");
			helper.setTime(DAWN);
			scene.tick();
			helper.assertFalse(deepOne.isRemoved(), "it should not vanish on land");
			float health = scene.player.getHealth();
			boolean wentIn = false;
			for (int i = 0; i < 20 * TICKS_PER_SECOND && !deepOne.isRemoved(); i++) {
				wentIn |= deepOne.isInWater();
				helper.assertFalse(deepOne.isOnFire(), "nor burn");
				scene.tick();
			}
			helper.assertTrue(deepOne.isRemoved(), "it should be gone by now");
			helper.assertTrue(wentIn && deepOne.isUnderWater(), "under water");
			helper.assertTrue(scene.player.getHealth() == health, "without a last blow");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goneAfterAWhileWithNobodyToHunt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			helper.assertTrue(scene.passUntil(20, () -> fromWater(scene, deepOne) > 8), "it should come ashore");
			scene.player.setGameMode(GameType.CREATIVE);
			int patience = CONFIG.deepOnePatienceSeconds();
			helper.assertFalse(scene.passUntil(patience - 1, deepOne::isRemoved), "it should wait for a while");
			helper.assertTrue(deepOne.isUnderWater(), "under water");
			helper.assertTrue(scene.passUntil(3, deepOne::isRemoved), "and then be gone");
		});
	}

	/* What stops it */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aWoodenDoorStopsIt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> assertDoorHolds(scene, Blocks.OAK_DOOR));
	}

	/** With a pressure plate before it, which opens it to anything else that steps there. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anIronDoorStopsIt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.scene.set(scene.at(0, 0, 3), Blocks.STONE_PRESSURE_PLATE);
			assertDoorHolds(scene, Blocks.IRON_DOOR);
		});
	}

	private static void assertDoorHolds(DeepOneScene scene, Block door) {
		GameTestHelper helper = scene.helper;
		scene.lake();
		// A hut of stone round the player, 3 blocks wide inside, with the door on the side of the water.
		for (BlockPos pos : BlockPos.betweenClosed(-2, 0, -2, 2, 3, 2)) {
			if (Math.abs(pos.getX()) == 2 || Math.abs(pos.getZ()) == 2 || pos.getY() == 3) {
				scene.scene.set(scene.at(pos.getX(), pos.getY(), pos.getZ()), Blocks.STONE);
			}
		}
		BlockState lower = door.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
		BlockState upper = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
		scene.scene.set(scene.at(0, 0, 2), lower);
		scene.scene.set(scene.at(0, 1, 2), upper);
		// Just inside, so that it would reach them if it could do anything about the door.
		TestPlayers.moveTo(scene.player, scene.spot(0, 0, 1));
		float health = scene.player.getHealth();
		DeepOneEntity deepOne = scene.inLake();
		int ticksAtTheDoor = 0;
		for (int i = 0; i < 60 * TICKS_PER_SECOND; i++) {
			scene.tick();
			helper.assertTrue(scene.level.getBlockState(scene.at(0, 0, 2)) == lower
					&& scene.level.getBlockState(scene.at(0, 1, 2)) == upper, "the door should stay as it is");
			ticksAtTheDoor += deepOne.position().closerThan(scene.spot(0, 0, 3), 2) ? 1 : 0;
		}
		helper.assertFalse(deepOne.isRemoved(), "it should still be there");
		helper.assertTrue(ticksAtTheDoor > 30 * TICKS_PER_SECOND, "and have waited at the door; ticks there: " + ticksAtTheDoor);
		helper.assertTrue(scene.player.getHealth() == health, "but not have reached them");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void picksNothingUp(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.player.setGameMode(GameType.CREATIVE);
			DeepOneEntity deepOne = scene.spawn(scene.spot(2, 0, 2));
			deepOne.setCanPickUpLoot(true);
			ItemEntity sword = new ItemEntity(scene.level, deepOne.getX(), deepOne.getY(), deepOne.getZ(),
					new ItemStack(Items.DIAMOND_SWORD));
			sword.setNoPickUpDelay();
			scene.level.addFreshEntity(sword);
			scene.pass(2);
			helper.assertTrue(!sword.isRemoved() && deepOne.getMainHandItem().isEmpty(), "the sword should be left alone");
		});
	}

	/* What it leaves, and what it does to those who see it */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void dropsScalesWithinTheLimits(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			Set<Integer> counts = new HashSet<>();
			for (int i = 0; i < 100; i++) {
				DeepOneEntity deepOne = scene.spawn(scene.spot(3, 0, 3));
				deepOne.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 1000);
				helper.assertTrue(deepOne.isDeadOrDying(), "it should die");
				deepOne.discard();
				int scales = 0;
				for (ItemEntity item : scene.level.getEntitiesOfClass(ItemEntity.class,
						new AABB(scene.at(3, 0, 3)).inflate(4))) {
					helper.assertTrue(item.getItem().is(ModItems.DEEP_SCALE), "only scales should drop: " + item.getItem());
					scales += item.getItem().getCount();
					item.discard();
				}
				counts.add(scales);
			}
			Set<Integer> expected = new HashSet<>();
			for (int count = CONFIG.deepOneScaleMin(); count <= CONFIG.deepOneScaleMax(); count++) {
				expected.add(count);
			}
			helper.assertValueEqual(counts, expected, "numbers of scales dropped");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void seeingItWearsOnTheMind(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			int range = CONFIG.deepOneHorrorDistance();
			ServerPlayer behindAWall = scene.scene.join(scene.spot(-6, 0, 0), 1);
			scene.fill(-4, 0, -5, -4, 5, 5, Blocks.STONE);
			ServerPlayer farOff = scene.scene.join(scene.spot(0, 0, -range - 2), 1);
			List.of(scene.player, behindAWall, farOff).forEach(player -> player.setGameMode(GameType.CREATIVE));
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 3));
			deepOne.setHomeWater(scene.at(0, GROUND, 3));
			double before = sanityLostInASecond(scene.player);
			double beforeBehind = sanityLostInASecond(behindAWall);
			double beforeFar = sanityLostInASecond(farOff);
			for (int i = 0; i < TICKS_PER_SECOND; i++) {
				scene.tick();
			}
			helper.assertTrue(sanityLostInASecond(scene.player) > before, "the one who sees it should lose more");
			helper.assertTrue(sanityLostInASecond(behindAWall) == beforeBehind, "but not the one behind a wall");
			helper.assertTrue(sanityLostInASecond(farOff) == beforeFar, "nor the one too far off");
		});
	}

	private static double sanityLostInASecond(ServerPlayer player) {
		PlayerHorror.set(player, PlayerHorror.get(player).withSanity(CONFIG.sanityMax()));
		SanityTicker.tick(player);
		return CONFIG.sanityMax() - PlayerHorror.get(player).sanity();
	}

	/* The game's own rules */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void notInPeaceful(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			Difficulty before = scene.level.getDifficulty();
			DeepOneEntity deepOne = scene.spawn(scene.spot(5, 0, 0));
			try {
				scene.level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
				scene.tick();
				helper.assertTrue(deepOne.isRemoved(), "it should be gone");
				helper.assertTrue(ModEntities.DEEP_ONE.create(scene.level, EntitySpawnReason.EVENT) == null, "none should come");
			} finally {
				scene.level.getServer().setDifficulty(before, true);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void savedWithItsWater(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity deepOne = scene.spawn(scene.spot(5, 0, 0));
			deepOne.setHomeWater(scene.at(1, 2, 3));
			TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, scene.level.registryAccess());
			helper.assertTrue(deepOne.save(saved), "it should be saved");
			DeepOneEntity loaded = ModEntities.DEEP_ONE.create(scene.level, EntitySpawnReason.LOAD);
			loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, scene.level.registryAccess(), saved.buildResult()));
			assertHome(helper, loaded, scene.at(1, 2, 3), "what it was told");
			helper.assertFalse(loaded.isPersistenceRequired(), "and like any monster it may despawn");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void findsItsOwnWaterIfToldOfNone(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity stray = scene.spawn(scene.spot(0, 0, 4));
			scene.tick();
			assertHome(helper, stray, scene.at(0, 0, 4), "with no water about, where it stands");
			scene.lake();
			DeepOneEntity lucky = scene.spawn(scene.spot(0, 0, 4));
			scene.tick();
			assertHome(helper, lucky, scene.at(0, GROUND, 8), "the nearest water");
		});
	}

	private static void assertHome(GameTestHelper helper, DeepOneEntity deepOne, BlockPos expected, String what) {
		helper.assertTrue(expected.equals(deepOne.homeWater()), what + " should be its water, not " + deepOne.homeWater());
	}
}
