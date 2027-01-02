package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.DeepOneScene.GROUND;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.DAWN;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneVariant;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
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
	private static final int DRAIN = CONFIG.deepOne().airDrainSeconds() * TICKS_PER_SECOND;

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
					player.set(GauntScene.joinAnywhere(helper, start, CONFIG.deepOne().fromStage()));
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

	/** From farther along the shore than it goes inland. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void huntsFarAlongTheShore(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-4, 2, 40, 10, 3);
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 0));
			BlockPos entry = scene.at(35, GROUND, 6);
			DeepOneEntity deepOne = scene.spawn(Vec3.atBottomCenterOf(entry.below()));
			deepOne.setHomeWater(entry);
			deepOne.setTarget(scene.player);
			float health = scene.player.getHealth();
			for (int i = 0; i < 40 * TICKS_PER_SECOND && scene.player.getHealth() == health; i++) {
				helper.assertFalse(deepOne.isReturning(), "it should not give up, " + deepOne.position());
				scene.tick();
			}
			helper.assertTrue(scene.player.getHealth() < health, "it should reach and hurt them");
			helper.assertFalse(deepOne.isInWater(), "on land");
			helper.assertTrue(Vec3.atCenterOf(deepOne.homeWater()).closerThan(scene.player.position(), 8),
					"its water should be what it came out of last, not " + deepOne.homeWater());
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 0));
			strike(scene, deepOne, scene.player);
			Vec3 pull = scene.player.getDeltaMovement();
			helper.assertTrue(pull.z > Math.abs(pull.x), "they should be pulled into the water before them: " + pull);
		});
	}

	/** Out of the lake, through a garden pond, and on: the pond does not become its water. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aPondIsNotItsWater(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			scene.pool(-1, 3, 1, 5, 3);
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, GROUND - 1, 4));
			deepOne.setHomeWater(scene.lakeWater());
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, -4));
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(1, deepOne::isInWater), "it should start in the pond");
			helper.assertTrue(scene.passUntil(20, () -> scene.player.getHealth() < health), "it should reach and hurt them");
			assertHome(helper, deepOne, scene.lakeWater(), "the lake");
		});
	}

	/** Through open water, so that only its swimming counts, and at other speeds on land than the usual one too. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void swimsFasterThanItWalksByTheSetting(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-4, 2, 4, 40, 3);
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 1));
			for (double landSpeed : new double[] {CONFIG.deepOne().landSpeed(), 0.15, 0.3}) {
				DeepOneEntity swimmer = scene.spawn(scene.spot(0, GROUND - 1, 30));
				swimmer.setHomeWater(scene.at(0, GROUND, 20));
				swimmer.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(landSpeed);
				double swum = topPace(scene, swimmer);
				swimmer.discard();
				DeepOneEntity walker = scene.spawn(scene.spot(0, 0, -18));
				walker.setHomeWater(scene.at(0, GROUND, 2));
				walker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(landSpeed);
				double walked = topPace(scene, walker);
				walker.discard();
				helper.assertTrue(walked > 0.03 && Math.abs(swum / walked / CONFIG.deepOne().swimSpeed() - 1) < 0.05,
						"at " + landSpeed + ", in a tick it swam " + swum + " and walked " + walked);
			}
		});
	}

	/** The most that it covers in a tick. Over a longer time, it loses some to finding its way afresh, by chance. */
	private static double topPace(DeepOneScene scene, DeepOneEntity deepOne) {
		// When it notices them by itself is up to chance, and has tests of its own.
		deepOne.setTarget(scene.player);
		double top = 0;
		for (int i = 0; i < 3 * TICKS_PER_SECOND; i++) {
			Vec3 from = deepOne.position();
			scene.tick();
			top = Math.max(top, deepOne.position().subtract(from).horizontalDistance());
		}
		return top;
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
			helper.assertTrue(Math.abs(thrown.z - CONFIG.deepOne().pull()) < 1e-6 && Math.abs(thrown.x) < 1e-6,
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
			helper.assertValueEqual(scene.player.getDeltaMovement(), new Vec3(0, -CONFIG.deepOne().pull(), 0), "speed");
		});
	}

	/** Standing in water with the ground right under it, and on the bed of deeper water: along, and not into the ground. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBlowInTheShallowsPullsThemOut(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			scene.pool(-3, 3, 3, 7, 1);
			for (BlockPos feet : List.of(scene.at(0, GROUND, 4), scene.at(0, GROUND - 2, 9))) {
				TestPlayers.moveTo(scene.player, Vec3.atBottomCenterOf(feet));
				scene.scene.tick();
				helper.assertTrue(scene.player.isInWater(), "the player should be in water");
				DeepOneEntity deepOne = scene.inLake();
				strike(scene, deepOne, scene.player);
				deepOne.discard();
				Vec3 thrown = scene.player.getDeltaMovement();
				helper.assertTrue(thrown.closerThan(new Vec3(0, 0, CONFIG.deepOne().pull()), 1e-6),
						"they should be pulled level towards its water: " + thrown);
			}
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
					Vec3 pull = Vec3.atCenterOf(water).subtract(start).horizontal().normalize().scale(CONFIG.deepOne().pull());
					helper.assertTrue(speed.horizontal().closerThan(pull, 0.01), "speed: " + speed + ", not " + pull);
					Vec3 next = player.position().add(speed);
					player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(next.x, next.y, next.z, false, false));
					double nearer = start.distanceTo(Vec3.atCenterOf(water)) - player.position().distanceTo(Vec3.atCenterOf(water));
					helper.assertTrue(nearer > CONFIG.deepOne().pull() * 0.9, "blocks nearer to the water: " + nearer);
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
			ServerPlayer armoured = scene.scene.join(scene.spot(8, GROUND - 2, 15), CONFIG.deepOne().fromStage());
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

	/**
	 * How long a full breath lasts with a Deep One at them. It is given its target, as how soon it notices them is chance,
	 * and if it is late it is on its way back by then, and may come upon the other player first.
	 */
	private static int ticksOfAirFromTheFirstBlow(DeepOneScene scene, ServerPlayer victim) {
		DeepOneEntity deepOne = scene.spawn(victim.position().add(0, 0, 2));
		deepOne.setHomeWater(scene.lakeWater());
		deepOne.setTarget(victim);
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
			int range = CONFIG.deepOne().landRange();
			DeepOneEntity deepOne = scene.inLake();
			// Measured from where it comes out, at 8 blocks.
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 8 - range - 4));
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(10, () -> deepOne.getTarget() != null), "it should notice them");
			double farthest = 0;
			for (int i = 0; i < 40 * TICKS_PER_SECOND && (i < 2 || !deepOne.isReturning()); i++) {
				scene.tick();
				farthest = Math.max(farthest, fromItsWater(deepOne));
			}
			helper.assertTrue(deepOne.isReturning(), "it should turn back");
			helper.assertTrue(farthest > range - 1 && farthest < range + 1, "blocks from its water: " + farthest);
			helper.assertTrue(deepOne.getTarget() == scene.player, "with the player still in its sight");
			boolean back = false;
			for (int i = 0; i < 30 * TICKS_PER_SECOND && !back; i++) {
				scene.tick();
				helper.assertTrue(fromItsWater(deepOne) < range + 1, "it should not go on");
				back = deepOne.isInWater();
			}
			helper.assertTrue(back, "it should go all the way back");
			helper.assertTrue(scene.player.getHealth() == health, "and the player be unharmed");
		});
	}

	private static double fromItsWater(DeepOneEntity deepOne) {
		return Vec3.atCenterOf(deepOne.homeWater()).subtract(deepOne.position()).horizontalDistance();
	}

	/** One that has gone too far inland, with the player who led it there still before it. */
	private static DeepOneEntity ledTooFar(DeepOneScene scene) {
		scene.lake();
		DeepOneEntity deepOne = scene.inLake();
		TestPlayers.moveTo(scene.player, scene.spot(0, 0, 8 - CONFIG.deepOne().landRange() - 4));
		scene.helper.assertTrue(scene.passUntil(40, () -> deepOne.getTarget() != null && deepOne.isReturning()),
				"it should turn back");
		scene.pass(1);
		scene.helper.assertTrue(deepOne.isReturning() && !deepOne.isInWater(), "and be on its way");
		return deepOne;
	}

	private static void hit(DeepOneScene scene, DeepOneEntity deepOne, ServerPlayer player) {
		scene.helper.assertTrue(deepOne.hurtServer(scene.level, player.damageSources().playerAttack(player), 1),
				"the player's blow should land");
		scene.tick();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void fightsBackOnItsWayHome(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			DeepOneEntity deepOne = ledTooFar(scene);
			hit(scene, deepOne, scene.player);
			helper.assertTrue(deepOne.isReturning(), "one who is out of its range should not stop it");
			ServerPlayer other = scene.scene.join(scene.spot(0, 0, 8 - CONFIG.deepOne().landRange() + 6), 1);
			scene.pass(1);
			helper.assertTrue(deepOne.isReturning(), "nor one who leaves it alone");
			hit(scene, deepOne, other);
			helper.assertFalse(deepOne.isReturning(), "one within its range should");
			helper.assertTrue(deepOne.getTarget() == other, "and be its target");
		});
	}

	/** Struck by one within its range while it is itself just beyond that. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void fightsBackFromBeyondItsRange(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			int range = CONFIG.deepOne().landRange();
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 8 - range - 2));
			deepOne.setHomeWater(scene.at(0, GROUND, 8));
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 8 - range + 5));
			scene.tick();
			helper.assertTrue(deepOne.isReturning(), "it should be on its way");
			hit(scene, deepOne, scene.player);
			helper.assertTrue(!deepOne.isReturning() && deepOne.getTarget() == scene.player, "it should turn on them");
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(10, () -> deepOne.isReturning() || scene.player.getHealth() < health), "and come");
			helper.assertTrue(scene.player.getHealth() < health, "and hurt them, without giving up first");
			TestPlayers.moveTo(scene.player, scene.spot(0, 0, 8 - range - 4));
			helper.assertTrue(scene.passUntil(20, deepOne::isReturning), "but they should not lead it too far");
			helper.assertTrue(fromItsWater(deepOne) < range + 1, "blocks from its water: " + fromItsWater(deepOne));
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leavesANewcomerAloneUntilTheyStrikeIt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			GauntScene.setStage(scene.player, CONFIG.deepOne().fromStage() - 1);
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 5));
			deepOne.setHomeWater(scene.lakeWater());
			float health = scene.player.getHealth();
			for (int i = 0; i < 10 * TICKS_PER_SECOND; i++) {
				scene.tick();
				helper.assertTrue(deepOne.getTarget() == null, "it should not go for them");
			}
			hit(scene, deepOne, scene.player);
			helper.assertTrue(deepOne.getTarget() == scene.player, "it should turn on them once struck");
			helper.assertTrue(scene.passUntil(20, () -> scene.player.getHealth() < health), "and hurt them");
			// As after losing sight of them for a while.
			deepOne.setTarget(null);
			helper.assertTrue(scene.passUntil(10, () -> deepOne.getTarget() == scene.player), "and not forget who it was");
		});
	}

	/** Else a friend could kill a whole raid while it goes for the one whom it came for. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void turnsOnWhoeverStrikesIt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			ServerPlayer newcomer = scene.scene.join(scene.spot(3, 0, 0), CONFIG.deepOne().fromStage() - 1);
			DeepOneEntity deepOne = scene.inLake();
			deepOne.setTarget(scene.player);
			hit(scene, deepOne, newcomer);
			helper.assertTrue(deepOne.getTarget() == newcomer, "it should turn on them, a newcomer too");
			float health = newcomer.getHealth();
			helper.assertTrue(scene.passUntil(20, () -> newcomer.getHealth() < health), "and hurt them");
			scene.pass(1);
			hit(scene, deepOne, scene.player);
			helper.assertTrue(deepOne.getTarget() == scene.player, "and back on the first once they strike it");
			newcomer.setGameMode(GameType.CREATIVE);
			scene.pass(1);
			hit(scene, deepOne, newcomer);
			helper.assertTrue(deepOne.getTarget() == scene.player, "but not on one whom it cannot hurt");
			newcomer.setGameMode(GameType.SURVIVAL);
			TestPlayers.moveTo(newcomer, scene.spot(0, 0, 8 - CONFIG.deepOne().landRange() - 8));
			scene.pass(1);
			hit(scene, deepOne, newcomer);
			helper.assertTrue(deepOne.getTarget() == scene.player, "nor on one who shoots from farther inland than it goes");
		});
	}

	/** From high up, so as near to its water as ever, and yet farther off than it hunts anyone. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFarArcherDoesNotDrawItOffItsPrey(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			int reach = Math.max(CONFIG.deepOne().followRange(), CONFIG.deepOne().spawnMaxDistance());
			ServerPlayer archer = scene.scene.join(scene.spot(3, reach + 6, 0), CONFIG.deepOne().fromStage());
			DeepOneEntity deepOne = scene.inLake();
			deepOne.setTarget(scene.player);
			scene.tick();
			shoot(scene, deepOne, archer);
			helper.assertTrue(deepOne.getTarget() == scene.player, "it should keep to its prey, not to "
					+ deepOne.getTarget());
			scene.pass(1);
			helper.assertTrue(deepOne.getTarget() == scene.player, "and go on with that");
			TestPlayers.moveTo(archer, scene.spot(3, reach - 6, 0));
			shoot(scene, deepOne, archer);
			helper.assertTrue(deepOne.getTarget() == archer, "but turn on one who is near enough");
		});
	}

	private static void shoot(DeepOneScene scene, DeepOneEntity deepOne, ServerPlayer archer) {
		Arrow arrow = new Arrow(scene.level, archer, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
		scene.helper.assertTrue(deepOne.hurtServer(scene.level, scene.level.damageSources().arrow(arrow, archer), 1),
				"the arrow should tell");
		scene.tick();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void fightsNobodyAtDawn(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			helper.assertTrue(scene.passUntil(20, () -> fromWater(scene, deepOne) > 8), "it should come ashore");
			helper.setTime(DAWN);
			scene.tick();
			float health = scene.player.getHealth();
			hit(scene, deepOne, scene.player);
			helper.assertTrue(deepOne.isReturning(), "it should keep going");
			helper.assertTrue(scene.passUntil(20, deepOne::isRemoved), "until it is gone");
			helper.assertTrue(scene.player.getHealth() == health, "without a blow");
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

	/** With nowhere to be gone to, it must not stand about for ever. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goneAfterAWhileAtDawnIfItsWaterIsGone(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			for (Block instead : new Block[] {Blocks.AIR, Blocks.ICE}) {
				helper.setTime(NIGHT_TIME);
				scene.lake();
				DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 4));
				deepOne.setHomeWater(scene.lakeWater());
				scene.fill(-10, GROUND - 2, 8, 10, GROUND, 21, instead);
				scene.player.setGameMode(GameType.CREATIVE);
				int patience = CONFIG.deepOne().patienceSeconds();
				helper.assertFalse(scene.passUntil(patience + 5, deepOne::isRemoved), "by night it should stay");
				helper.setTime(DAWN);
				helper.assertFalse(scene.passUntil(patience - 1, deepOne::isRemoved), "it should look for its water for a while");
				helper.assertTrue(scene.passUntil(3, deepOne::isRemoved), "and then be gone, with " + instead);
			}
		});
	}

	/** Only a command can put one there, and whoever gave that would take its going for a fault. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneCalledFarFromWaterStays(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-10, 41, 10, 54, 3);
			helper.setTime(DAWN);
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 0));
			TestPlayers.moveTo(scene.player, scene.spot(3, 0, 0));
			int wait = CONFIG.deepOne().patienceSeconds() + 10;
			helper.assertFalse(scene.passUntil(wait, deepOne::isRemoved), "it should stay by day");
			DeepOneEntity loaded = reload(scene, deepOne);
			helper.assertFalse(scene.passUntil(wait, loaded::isRemoved), "also once it was saved and loaded");
			loaded.hurtServer(scene.level, scene.level.damageSources().genericKill(), Float.MAX_VALUE);
			helper.assertFalse(loaded.isAlive(), "until it is killed");
		});
	}

	/** One that was told of no water, but found some. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoseWaterIsDrainedStillGoes(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			helper.setTime(DAWN);
			scene.player.setGameMode(GameType.CREATIVE);
			DeepOneEntity deepOne = scene.spawn(scene.spot(0, 0, 4));
			scene.tick();
			scene.fill(-10, GROUND - 2, 8, 10, GROUND, 21, Blocks.AIR);
			DeepOneEntity loaded = reload(scene, deepOne);
			int patience = CONFIG.deepOne().patienceSeconds();
			helper.assertFalse(scene.passUntil(patience - 1, loaded::isRemoved), "it should look for its water for a while");
			helper.assertTrue(scene.passUntil(3, loaded::isRemoved), "and then be gone");
		});
	}

	/** Has another take its place, as it is after it was saved and loaded. */
	private static DeepOneEntity reload(DeepOneScene scene, DeepOneEntity deepOne) {
		CompoundTag saved = save(scene, deepOne);
		deepOne.discard();
		DeepOneEntity loaded = load(scene, saved);
		scene.level.addFreshEntity(loaded);
		return loaded;
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goneAfterAWhileWithNobodyToHunt(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			helper.assertTrue(scene.passUntil(20, () -> fromWater(scene, deepOne) > 8), "it should come ashore");
			scene.player.setGameMode(GameType.CREATIVE);
			int patience = CONFIG.deepOne().patienceSeconds();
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
					boolean scale = item.getItem().is(ModItems.DEEP_SCALE);
					helper.assertTrue(scale || item.getItem().is(ModItems.SEA_IDOL), "nothing else should drop: " + item.getItem());
					scales += scale ? item.getItem().getCount() : 0;
					item.discard();
				}
				counts.add(scales);
			}
			Set<Integer> expected = new HashSet<>();
			for (int count = CONFIG.deepOne().scaleMin(); count <= CONFIG.deepOne().scaleMax(); count++) {
				expected.add(count);
			}
			helper.assertValueEqual(counts, expected, "numbers of scales dropped");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void seeingItWearsOnTheMind(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			int range = CONFIG.deepOne().horrorDistance();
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
		PlayerHorror.set(player, PlayerHorror.get(player).withSanity(CONFIG.sanity().sanityMax()));
		SanityTicker.tick(player);
		return CONFIG.sanity().sanityMax() - PlayerHorror.get(player).sanity();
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
			DeepOneEntity loaded = load(scene, save(scene, deepOne));
			assertHome(helper, loaded, scene.at(1, 2, 3), "what it was told");
			helper.assertFalse(loaded.isPersistenceRequired(), "and like any monster it may despawn");
		});
	}

	/* What clients see and hear of it */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void savedWithItsVariant(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			Set<DeepOneVariant> seen = EnumSet.noneOf(DeepOneVariant.class);
			for (int i = 0; i < 200 && seen.size() < DeepOneVariant.values().length; i++) {
				DeepOneEntity deepOne = ModEntities.DEEP_ONE.create(scene.level, EntitySpawnReason.EVENT);
				if (seen.add(deepOne.variant())) {
					CompoundTag saved = save(scene, deepOne);
					// Each is made with a variant of its own, so once could be luck.
					for (int again = 0; again < 10; again++) {
						helper.assertValueEqual(load(scene, saved).variant(), deepOne.variant(), "variant once loaded");
					}
					saved.remove("variant");
					helper.assertValueEqual(load(scene, saved).variant(), DeepOneVariant.DEFAULT, "variant if none was saved");
				}
			}
			helper.assertValueEqual(seen.size(), DeepOneVariant.values().length, "variants");
		});
	}

	/** The command loads each from a tag that has no variant, and finishes its spawn only if it was given no data. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void summonedInEveryVariant(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			CompoundTag bare = new CompoundTag();
			Set<DeepOneVariant> seen = EnumSet.noneOf(DeepOneVariant.class);
			for (int i = 0; i < 200 && seen.size() < DeepOneVariant.values().length; i++) {
				DeepOneEntity deepOne = load(scene, bare);
				helper.assertValueEqual(deepOne.variant(), DeepOneVariant.DEFAULT, "variant before it is finished");
				deepOne.finalizeSpawn(scene.level, scene.level.getCurrentDifficultyAt(deepOne.blockPosition()),
						EntitySpawnReason.COMMAND, null);
				seen.add(deepOne.variant());
			}
			helper.assertValueEqual(seen.size(), DeepOneVariant.values().length, "variants");
		});
	}

	private static CompoundTag save(DeepOneScene scene, DeepOneEntity deepOne) {
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, scene.level.registryAccess());
		scene.helper.assertTrue(deepOne.save(saved), "it should be saved");
		return saved.buildResult();
	}

	private static DeepOneEntity load(DeepOneScene scene, CompoundTag saved) {
		DeepOneEntity loaded = ModEntities.DEEP_ONE.create(scene.level, EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, scene.level.registryAccess(), saved));
		return loaded;
	}

	/** From the lake to the player, by what a client is told: swimming under water, not on land, and each blow. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void clientsAreToldHowItMoves(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			DeepOneEntity deepOne = scene.inLake();
			giveVariant(scene, deepOne, DeepOneVariant.DARK_BRINE);
			helper.assertTrue(scene.passUntil(1, deepOne::isUnderWater), "it should start under water");
			// What it is in is worked out early in its tick, and the flag after its move of the tick before.
			scene.tick();
			assertToldOfSwimming(helper, deepOne, true, "under water");
			float health = scene.player.getHealth();
			helper.assertTrue(scene.passUntil(20, () -> !deepOne.isInWater() && deepOne.onGround()), "it should come ashore");
			scene.tick();
			assertToldOfSwimming(helper, deepOne, false, "on land");
			helper.assertTrue(scene.passUntil(20, () -> scene.player.getHealth() < health), "it should reach and hurt them");

			scene.pool(-4, -8, 4, -4, 1);
			DeepOneEntity wading = scene.spawn(scene.spot(0, GROUND, -6));
			giveVariant(scene, wading, DeepOneVariant.PALE_BELLY);
			wading.setNoAi(true);
			scene.tick();
			scene.tick();
			helper.assertTrue(wading.isInWater(), "it should stand in the shallow pool");
			assertToldOfSwimming(helper, wading, false, "in water that it can stand in");
		});
	}

	/** By the data that a client would be sent of it, read as the client reads it, into one of its own. */
	private static void assertToldOfSwimming(GameTestHelper helper, DeepOneEntity deepOne, boolean swimming, String where) {
		DeepOneEntity shown = ModEntities.DEEP_ONE.create(helper.getLevel(), EntitySpawnReason.LOAD);
		// Only what differs from how any entity starts is sent.
		List<SynchedEntityData.DataValue<?>> sent = deepOne.getEntityData().getNonDefaultValues();
		if (sent != null) {
			shown.getEntityData().assignValues(sent);
		}
		helper.assertValueEqual(shown.isSwimming(), swimming, "swimming " + where);
		helper.assertTrue(deepOne.variant() != DeepOneVariant.DEFAULT, "it should have a variant that has to be sent");
		helper.assertValueEqual(shown.variant(), deepOne.variant(), "variant");
	}

	/** Loads it again from its own data with this variant, as nothing else can change it. */
	private static void giveVariant(DeepOneScene scene, DeepOneEntity deepOne, DeepOneVariant variant) {
		CompoundTag saved = save(scene, deepOne);
		saved.putString("variant", variant.getSerializedName());
		deepOne.load(TagValueInput.create(ProblemReporter.DISCARDING, scene.level.registryAccess(), saved));
	}

	/** A player who can see it is sent the attack at the blow, and not before. */
	@GameTest(environment = NIGHT, maxTicks = 100)
	public void clientsAreToldOfItsBlows(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		GauntScene.awaken(player);
		BlockPos.betweenClosed(0, 1, 0, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		TestPlayers.acceptTeleport(player);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
		// A client is told only of what is on land that it has been sent, which goes by where its player is known to be.
		helper.getLevel().getChunkSource().move(player);
		DeepOneEntity deepOne = helper.spawn(ModEntities.DEEP_ONE, new Vec3(4.5, 2, 2.5));
		deepOne.setNoAi(true);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(PlayerLookup.tracking(deepOne).contains(player),
						"the player's client should know of it"))
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(TestPlayers.takeBlowsSentTo(player, deepOne), 0L, "blows before it strikes");
					helper.assertTrue(deepOne.doHurtTarget(helper.getLevel(), player), "the blow should land");
					helper.assertValueEqual(TestPlayers.takeBlowsSentTo(player, deepOne), 1L, "blows once it has");
					deepOne.discard();
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	/** One on land and one under water, both struck and both at the moment of a croak. */
	@GameTest(environment = NIGHT)
	public void silentInWater(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		TestPlayers.acceptTeleport(player);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
		BlockPos.betweenClosed(0, 1, 0, 7, 4, 7).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		BlockPos.betweenClosed(1, 2, 1, 2, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
		BlockPos.betweenClosed(5, 2, 1, 6, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
		DeepOneEntity ashore = helper.spawn(ModEntities.DEEP_ONE, new Vec3(2, 2, 5));
		DeepOneEntity sunk = helper.spawn(ModEntities.DEEP_ONE, new Vec3(6, 2, 5));
		ashore.setNoAi(true);
		sunk.setNoAi(true);
		helper.startSequence()
				.thenIdle(2)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(sunk.isInWater() && !ashore.isInWater(), "one in water and one not");
					TestPlayers.takeSoundsSentTo(player);
					voice(helper, sunk);
					helper.assertTrue(TestPlayers.takeSoundsSentTo(player).isEmpty(), "nothing should be heard in water");
					voice(helper, ashore);
					List<SoundEvent> heard = TestPlayers.takeSoundsSentTo(player).stream().map(sent -> sent.getSound().value())
							.toList();
					helper.assertValueEqual(heard, List.of(ModSounds.DEEP_ONE_CROAK.value(), ModSounds.DEEP_ONE_HURT.value()),
							"sounds on land");
					ashore.discard();
					sunk.discard();
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	private static void voice(GameTestHelper helper, DeepOneEntity deepOne) {
		deepOne.playAmbientSound();
		deepOne.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1);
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
