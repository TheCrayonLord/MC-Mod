package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.configWith;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.GauntFlight;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDropPoint;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Tests of the night-gaunt itself: the hunt, the snatch, the carry and every way that it can end. */
public class NightGauntGameTest {
	private static final int LIVE_LAND = 1;
	private static final int ROOFED_LAND = 2;
	private static final int HUT_LAND = 3;
	private static final int EDGE_LAND = 4;
	private static final int UNLOADED_LAND = 5;
	private static final int TIMEOUT = 2000;
	private static final int RAVINE_DEPTH = 60;
	/** A carry as short as the land that a test loads. */
	private static final HorrorConfig SHORT = configWith("{\"gauntCarryMinDistance\": 40, \"gauntCarryMaxDistance\": 40}");
	/** By default there may be none. */
	private static final HorrorConfig HIDES = configWith("{\"gauntHideMin\": 2, \"gauntHideMax\": 3}");

	/* The hunt and the snatch */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void takesAPlayerUnderOpenSky(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summon();
			HorrorConfig c = EldritchHorror.config();
			helper.assertTrue(gaunt.position().subtract(scene.start).horizontalDistance() > c.gauntSpawnDistance() - 1,
					"it should come from far off");
			helper.assertTrue(gaunt.getY() >= scene.start.y + c.gauntSpawnHeight(), "and from high up");
			Vec3 last = gaunt.position();
			while (gaunt.distanceTo(scene.player) > 16) {
				scene.tick();
				double above = gaunt.getY() - scene.start.y;
				helper.assertTrue(above >= 8 - 1e-6 || gaunt.distanceTo(scene.player) < 16, "height on its way: " + above);
				double flown = gaunt.position().distanceTo(last);
				helper.assertTrue(Math.abs(flown - c.gauntFlySpeed()) < 1e-3, "blocks flown in a tick: " + flown);
				last = gaunt.position();
				helper.assertTrue(gaunt.tickCount < 30 * TICKS_PER_SECOND, "it should be there by now");
			}
			helper.assertTrue(scene.passUntil(30, () -> GauntDirector.isCarried(scene.player)), "it should take them");
			helper.assertTrue(gaunt.tickCount <= 30 * TICKS_PER_SECOND, "within 30 seconds");
			helper.assertTrue(scene.player.getY() < gaunt.getY(), "they should hang below it");
		});
	}

	/** What its clients are told, from which they choose how it moves. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void showsThatItSwoopsOnlyWhileItDoes(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summon(scene.player, SHORT);
			helper.assertFalse(gaunt.isSwooping(), "it should come flying");
			helper.assertTrue(scene.passUntil(30, gaunt::isSwooping), "it should swoop");
			helper.assertFalse(gaunt.isVehicle(), "before it has them");
			helper.assertTrue(gaunt.distanceTo(scene.player) > EldritchHorror.config().gauntSwoopDistance() - 2,
					"from as far off as it swoops: " + gaunt.distanceTo(scene.player));
			helper.assertTrue(scene.passUntil(30, gaunt::isVehicle), "it should take them");
			helper.assertFalse(gaunt.isSwooping(), "and carry them rather than swoop");
			helper.assertTrue(scene.passUntil(90, gaunt::isLeaving), "it should let go");
			helper.assertFalse(gaunt.isSwooping() || gaunt.isVehicle(), "and fly away");
		});
	}

	/** If it flies higher than it swoops from, it swoops once it is right above them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void swoopsFromAnyHeight(GameTestHelper helper) {
		GauntScene.run(helper, scene -> scene.summonAndBeCarried(
				configWith("{\"gauntApproachHeight\": 30, \"gauntSwoopDistance\": 4}")));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void armourMakesNoDifference(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			scene.player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			scene.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			scene.player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
			scene.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
			scene.summonAndBeCarried(EldritchHorror.config());
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void pullsThePlayerOffWhatTheyRide(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			Pig pig = mountPig(scene);
			NightGauntEntity gaunt = scene.summon();
			boolean taken = scene.passUntil(30, () -> scene.player.getVehicle() == gaunt);
			pig.discard();
			helper.assertTrue(taken, "it should take them from the pig");
		});
	}

	private static Pig mountPig(GauntScene scene) {
		Pig pig = EntityTypes.PIG.create(scene.level, EntitySpawnReason.EVENT);
		pig.snapTo(scene.start);
		scene.level.addFreshEntity(pig);
		scene.helper.assertTrue(scene.player.startRiding(pig, true, false), "the player should mount");
		return pig;
	}

	/** One block over their head, and nothing at the sides. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRoofIsProtection(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GauntScene.run(helper, ROOFED_LAND,
				start -> level.setBlockAndUpdate(roof(start), Blocks.STONE.defaultBlockState()),
				start -> !NightTracker.hasOpenSky(level, BlockPos.containing(start).above()), scene -> {
					int patience = EldritchHorror.config().gauntPatienceSeconds();
					try {
						NightGauntEntity gaunt = scene.summon();
						double angle = 0;
						Vec3 before = gaunt.position();
						while (!gaunt.isLeaving()) {
							scene.tick();
							helper.assertFalse(GauntDirector.isCarried(scene.player), "the roof should keep it off");
							helper.assertTrue(gaunt.tickCount <= patience * TICKS_PER_SECOND + 1, "it should give up");
							Vec3 now = gaunt.position();
							if (gaunt.tickCount > patience * TICKS_PER_SECOND / 2) {
								angle += angleBetween(before.subtract(scene.start), now.subtract(scene.start));
								helper.assertTrue(Math.abs(now.y - scene.start.y - 12) < 2, "height: " + (now.y - scene.start.y));
							}
							before = now;
						}
						helper.assertTrue(angle > 2 * Math.PI, "it should circle; it went round by " + angle);
						helper.assertTrue(gaunt.tickCount >= patience * TICKS_PER_SECOND, "but not give up early");
						helper.assertTrue(scene.passUntil(11, gaunt::isRemoved), "then it should be gone");
						scene.summon();
						scene.pass(40 * TICKS_PER_SECOND);
						helper.assertFalse(GauntDirector.isCarried(scene.player), "nor does the next one take them");
					} finally {
						level.setBlockAndUpdate(roof(scene.start), Blocks.AIR.defaultBlockState());
					}
				});
	}

	private static BlockPos roof(Vec3 start) {
		return BlockPos.containing(start).above(2);
	}

	private static double angleBetween(Vec3 a, Vec3 b) {
		return Math.abs(Math.atan2(a.x * b.z - a.z * b.x, a.x * b.x + a.z * b.z));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void notASleepingPlayer(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
			BlockPos head = BlockPos.containing(scene.start);
			scene.set(head.south(), bed.setValue(BedBlock.PART, BedPart.FOOT));
			scene.set(head, bed.setValue(BedBlock.PART, BedPart.HEAD));
			scene.player.startSleeping(head);
			helper.assertTrue(scene.player.isSleeping(), "the player should be asleep");
			assertNotTaken(scene, "a sleeping player");
			scene.player.stopSleepInBed(true, false);
			TestPlayers.moveTo(scene.player, scene.start);
			helper.assertTrue(scene.passUntil(30, () -> GauntDirector.isCarried(scene.player)), "but once they get up it does");
		});
	}

	private static void assertNotTaken(GauntScene scene, String whom) {
		scene.summon();
		scene.pass(15 * TICKS_PER_SECOND);
		scene.helper.assertFalse(GauntDirector.isCarried(scene.player), "it should not take " + whom);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void secondOneDoesNotTakeACarriedPlayer(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity first = scene.summonAndBeCarried(EldritchHorror.config());
			NightGauntEntity second = scene.summon();
			scene.pass(5 * TICKS_PER_SECOND);
			helper.assertTrue(scene.player.getVehicle() == first, "the first should still have them");
			helper.assertFalse(second.isVehicle(), "the second should not");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void notTakenAgainAtOnce(GameTestHelper helper) {
		int grace = 20;
		HorrorConfig c = configWith("{\"gauntCarryMinDistance\": 40, \"gauntCarryMaxDistance\": 40, \"gauntGraceSeconds\": "
				+ grace + ", \"gauntPatienceSeconds\": 600}");
		GauntScene.run(helper, scene -> {
			NightGauntEntity first = scene.summonAndBeCarried(c);
			NightGauntEntity second = scene.summon(scene.player, c);
			helper.assertTrue(scene.passUntil(90, () -> !scene.player.isPassenger()), "the first should let go");
			helper.assertTrue(first.isLeaving() && !second.isLeaving(), "and leave, but not the second");
			// The tick in which it let go was the first of them.
			for (int i = 1; i < grace * TICKS_PER_SECOND; i++) {
				helper.assertFalse(GauntDirector.isCarried(scene.player), "the second should spare them, not take them after " + i);
				helper.assertFalse(GauntDirector.mayTake(scene.player, c), "none may take them after " + i);
				if (i == 1) {
					TestPlayers.moveTo(scene.player, new Vec3(scene.player.getX(), scene.start.y, scene.player.getZ()));
				}
				scene.tick();
			}
			helper.assertTrue(scene.passUntil(30, () -> scene.player.getVehicle() == second), "until the time is up");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leavesWhenItsTargetIsGone(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summon();
			scene.pass(10);
			scene.player.setHealth(0);
			scene.pass(1);
			helper.assertTrue(gaunt.isLeaving(), "it should leave");
		});
	}

	/* The carry */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void carriesFarAndSetsDownAlive(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(SHORT);
			double highest = 0;
			while (GauntDirector.isCarried(scene.player)) {
				scene.tick();
				highest = Math.max(highest, scene.height());
				helper.assertTrue(scene.level.noBlockCollision(scene.player, scene.player.getBoundingBox()), "not into a block");
				helper.assertTrue(gaunt.tickCount < 90 * TICKS_PER_SECOND, "it should let go");
			}
			helper.assertTrue(Math.abs(highest - SHORT.gauntCarryHeight()) < 1, "carried at a height of " + highest);
			helper.assertTrue(scene.height() <= SHORT.gauntDropHeight() + 0.1 && scene.height() > SHORT.gauntDropHeight() - 1,
					"let go at a height of " + scene.height());
			assertSetDownAlive(helper, scene.level, scene.player, scene.start);
			helper.assertTrue(gaunt.isLeaving(), "it should leave");
			double height = gaunt.getY();
			scene.pass(20);
			helper.assertTrue(gaunt.getY() > height + 1, "climbing away");
			helper.assertTrue(scene.passUntil(10, gaunt::isRemoved), "and then be gone");
			helper.assertFalse(GauntDirector.isCarried(scene.player), "having left the player be");
		});
	}

	private static void assertSetDownAlive(GameTestHelper helper, ServerLevel level, ServerPlayer player, Vec3 start) {
		GauntScene.fall(level, player);
		double away = player.position().subtract(start).horizontalDistance();
		helper.assertTrue(away >= 35, "blocks from the start: " + away);
		helper.assertTrue(player.onGround() && level.noBlockCollision(player, player.getBoundingBox()),
				"they should stand on the ground");
		float lost = player.getMaxHealth() - player.getHealth();
		helper.assertTrue(player.isAlive() && lost > 0 && lost <= 7, "health lost: " + lost);
	}

	/** The one test in which the server itself moves everything, a tick at a time. */
	@GameTest(environment = NIGHT, maxTicks = 2 * TIMEOUT)
	public void carriesInTheRunningGame(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos center = GauntScene.center(helper, LIVE_LAND);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, center);
		List<ServerPlayer> joined = new ArrayList<>();
		helper.runBeforeTestEnd(() -> joined.forEach(TestPlayers::leave));
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(() -> {
					helper.setTime(15000);
					joined.add(GauntScene.joinAnywhere(helper, GauntScene.start(level, center), SHORT.gauntFromStage()));
					helper.assertTrue(GauntDirector.summon(joined.getFirst(), SHORT) != null, "one should come");
				})
				.thenWaitUntil(() -> {
					clearOtherMobs(joined.getFirst());
					helper.assertTrue(GauntDirector.isCarried(joined.getFirst()), "it should take them");
				})
				.thenWaitUntil(() -> {
					clearOtherMobs(joined.getFirst());
					helper.assertFalse(GauntDirector.isCarried(joined.getFirst()), "it should let go");
				})
				.thenExecute(() -> {
					try {
						assertSetDownAlive(helper, level, joined.getFirst(), GauntScene.start(level, center));
					} finally {
						joined.forEach(TestPlayers::leave);
					}
				})
				.thenSucceed();
	}

	/** Or a creeper or a skeleton of this land could hurt the player too. */
	private static void clearOtherMobs(ServerPlayer player) {
		player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(128),
				mob -> !(mob instanceof NightGauntEntity)).forEach(Entity::discard);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void neverDropsIntoLava(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(SHORT);
			GauntFlight.Plan plan = gaunt.course();
			Vec3 planned = scene.player.position().add(plan.dirX() * 40, 0, plan.dirZ() * 40);
			BlockPos pool = BlockPos.containing(planned.x, scene.start.y - 1, planned.z);
			BlockPos.betweenClosed(pool.offset(-6, 0, -6), pool.offset(6, 0, 6)).forEach(pos -> scene.set(pos, Blocks.LAVA));
			boolean overThePool = false;
			while (GauntDirector.isCarried(scene.player)) {
				scene.tick();
				overThePool |= scene.level.getBlockState(pool.atY(pool.getY())
						.offset(scene.player.getBlockX() - pool.getX(), 0, scene.player.getBlockZ() - pool.getZ())).is(Blocks.LAVA);
				helper.assertTrue(gaunt.tickCount < 90 * TICKS_PER_SECOND, "it should let go");
			}
			helper.assertTrue(overThePool, "it should have come over the lava");
			helper.assertTrue(GauntDropPoint.isSafeBelow(scene.level, scene.player.getX(), scene.player.getY(),
					scene.player.getZ()), "what is below should be safe");
			scene.fall();
			helper.assertFalse(scene.player.isInLava(), "the player should not be in lava");
		});
	}

	/** The land falls away below them, and they free themselves before it has come down. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aReleaseOverARavineIsSurvivable(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		GauntScene.run(helper, scene -> {
			ServerPlayer player = scene.player;
			NightGauntEntity gaunt = scene.summonAndBeCarried(c);
			scene.pass(5);
			// Lifting them has the same effect as a shaft below them, and the world is not deep enough for one.
			gaunt.setPos(gaunt.getX(), scene.start.y + RAVINE_DEPTH + 5, gaunt.getZ());
			gaunt.positionRider(player);
			gaunt.hurtServer(scene.level, player.damageSources().playerAttack(player), (float) c.gauntReleaseDamage());
			scene.pass(1);
			helper.assertFalse(player.isPassenger(), "they should be free");
			helper.assertTrue(scene.height() > RAVINE_DEPTH, "high up, not at " + scene.height());
			helper.assertTrue(player.getHealth() == player.getMaxHealth(), "and in full health");
			scene.fall();
			float lost = player.getMaxHealth() - player.getHealth();
			helper.assertTrue(player.isAlive(), "they should live");
			helper.assertTrue(lost == c.gauntCarryHeight() - 3, "as after a fall of the carrying height; health lost: " + lost);

			// The same fall again, and this time nothing had let go of them.
			player.setHealth(player.getMaxHealth());
			player.setOnGround(false);
			TestPlayers.moveTo(player, scene.start.add(0, RAVINE_DEPTH, 0));
			scene.fall();
			helper.assertFalse(player.isAlive(), "an ordinary fall as deep should kill");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void climbsOverWhatIsInItsWay(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(SHORT);
			GauntFlight.Plan plan = gaunt.course();
			// A wall across its way, far higher than it carries.
			Vec3 foot = scene.start.add(plan.dirX() * 20, 0, plan.dirZ() * 20);
			for (double aside = -12; aside <= 12; aside += 0.5) {
				BlockPos column = BlockPos.containing(foot.x - plan.dirZ() * aside, foot.y, foot.z + plan.dirX() * aside);
				for (int y = 0; y < 40; y++) {
					scene.set(column.above(y), Blocks.STONE);
				}
			}
			float health = scene.player.getHealth();
			while (GauntDirector.isCarried(scene.player)) {
				scene.tick();
				helper.assertTrue(scene.level.noBlockCollision(scene.player, scene.player.getBoundingBox())
						&& scene.level.noBlockCollision(gaunt, gaunt.getBoundingBox()), "neither should be in a block");
				helper.assertTrue(gaunt.tickCount < 90 * TICKS_PER_SECOND, "it should let go");
			}
			helper.assertTrue(scene.player.getHealth() >= health, "the flight should do no harm");
			double away = scene.player.position().subtract(scene.start).horizontalDistance();
			helper.assertTrue(away >= 35, "it should have got past; it came " + away);
		});
	}

	/** Out towards land that is not loaded: it waits at the edge, and goes on once there is land. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void waitsForLandToLoad(GameTestHelper helper) {
		HorrorConfig far = configWith("{\"gauntCarryMinDistance\": 150, \"gauntCarryMaxDistance\": 150}");
		ServerLevel level = helper.getLevel();
		GauntScene.run(helper, EDGE_LAND, start -> { }, start -> true, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(far);
			scene.pass(60 * TICKS_PER_SECOND);
			helper.assertTrue(scene.player.getVehicle() == gaunt, "it should still have them");
			Vec3 waiting = scene.player.position();
			scene.pass(20);
			helper.assertTrue(scene.player.position().equals(waiting), "it should wait");
			helper.assertTrue(level.isPositionEntityTicking(scene.player.blockPosition()), "on land that is loaded");
			helper.assertFalse(GauntDropPoint.isSafeBelow(level, waiting.x + gaunt.course().dirX() * 64, waiting.y,
					waiting.z + gaunt.course().dirZ() * 64), "with none ahead");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sneakingDoesNotFreeYou(GameTestHelper helper) {
		ServerboundPlayerInputPacket sneak = new ServerboundPlayerInputPacket(
				new Input(false, false, false, false, false, true, false));
		GauntScene.run(helper, scene -> {
			// To show that this is how the game has a player get off anything else.
			Pig pig = mountPig(scene);
			scene.player.connection.handlePlayerInput(sneak);
			scene.level.tickNonPassenger(pig);
			pig.discard();
			helper.assertFalse(scene.player.isPassenger(), "sneaking should get them off a pig");

			scene.player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(Input.EMPTY));
			TestPlayers.moveTo(scene.player, scene.start);
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			for (int i = 0; i < 40; i++) {
				scene.player.connection.handlePlayerInput(sneak);
				scene.tick();
				helper.assertTrue(scene.player.getVehicle() == gaunt, "sneaking should not free them");
			}
			gaunt.discard();
			helper.assertTrue(scene.player.isShiftKeyDown(), "the key they hold should count again afterwards");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void hittingItFreesYouEarly(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(c);
			helper.assertTrue(scene.passUntil(20, () -> scene.height() > c.gauntDropHeight() + 3), "it should climb");
			// Someone else's blows do not count, and nor does too light a one.
			gaunt.hurtServer(scene.level, scene.level.damageSources().generic(), (float) c.gauntReleaseDamage());
			scene.pass(21);
			helper.assertTrue(GauntDirector.isCarried(scene.player), "only its rider's blows should count");
			gaunt.setHealth(gaunt.getMaxHealth());
			gaunt.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player),
					(float) c.gauntReleaseDamage() - 1);
			scene.pass(21);
			helper.assertTrue(GauntDirector.isCarried(scene.player), "too little should not free them");
			gaunt.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 1);
			scene.pass(1);
			helper.assertFalse(GauntDirector.isCarried(scene.player), "enough in all should free them at once");
			helper.assertTrue(scene.height() > c.gauntDropHeight(), "from higher up than it lets go by itself");
			helper.assertTrue(gaunt.isAlive() && gaunt.isLeaving(), "it should leave");
			helper.assertTrue(gaunt.getHealth() < gaunt.getMaxHealth(), "hurt as anything would be");
		});
	}

	/** The game does not let a player aim at what they ride, so the night-gaunt has to see to it. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void carriedPlayerCanHitIt(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			for (float pitch : new float[] {-90, 0, 60}) {
				scene.player.setXRot(pitch);
				Vec3 eyes = scene.player.getEyePosition();
				Vec3 to = eyes.add(scene.player.getViewVector(1).scale(3));
				EntityHitResult aim = ProjectileUtil.getEntityHitResult(scene.player, eyes, to,
						new AABB(eyes, to).inflate(1), Entity::isPickable, 9);
				helper.assertTrue(aim != null && aim.getEntity() == gaunt, "aiming at " + pitch + " degrees should find it");
			}
			scene.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
			scene.pass(20);
			scene.player.connection.handleAttack(new ServerboundAttackPacket(gaunt.getId()));
			helper.assertTrue(gaunt.getHealth() < gaunt.getMaxHealth(), "the blow should land");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void wallsDoNotHurtACarriedPlayer(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			float health = scene.player.getHealth();
			scene.player.hurtServer(scene.level, scene.level.damageSources().inWall(), 4);
			scene.player.hurtServer(scene.level, scene.level.damageSources().flyIntoWall(), 4);
			helper.assertTrue(scene.player.getHealth() == health, "walls should do them no harm");
			gaunt.discard();
			scene.player.hurtServer(scene.level, scene.level.damageSources().inWall(), 4);
			helper.assertTrue(scene.player.getHealth() < health, "until they are let go");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void beingCarriedWearsOnTheMind(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			scene.summonAndBeCarried(EldritchHorror.config());
			scene.pass(TICKS_PER_SECOND);
			double whileSeeing = sanityLostInASecond(scene.player);
			// Nothing has marked them since, as no time has passed for the night-gaunt.
			double otherwise = sanityLostInASecond(scene.player);
			helper.assertTrue(otherwise > 0 && whileSeeing > otherwise,
					"lost in a second: " + whileSeeing + ", and without the horror " + otherwise);
			scene.pass(TICKS_PER_SECOND);
			helper.assertTrue(sanityLostInASecond(scene.player) > otherwise, "it should go on for as long as the carry does");
		});
	}

	private static double sanityLostInASecond(ServerPlayer player) {
		double before = PlayerHorror.get(player).sanity();
		SanityTicker.tick(player);
		return before - PlayerHorror.get(player).sanity();
	}

	/** Right above the player's head, where they would hear it if it made any sound. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void makesNoSound(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			Pig pig = mountPig(scene);
			TestPlayers.takePacketsSentTo(scene.player, Packet.class);
			pig.hurtServer(scene.level, scene.level.damageSources().generic(), 1);
			helper.assertTrue(soundsSentTo(scene.player) > 0, "the player should hear a pig that is hurt");
			pig.discard();

			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			TestPlayers.takePacketsSentTo(scene.player, Packet.class);
			for (int i = 0; i < 5 * TICKS_PER_SECOND; i++) {
				if (i % 30 == 0) {
					helper.assertTrue(gaunt.hurtServer(scene.level, scene.level.damageSources().generic(), 1), "it should be hurt");
				}
				scene.level.tickNonPassenger(gaunt);
			}
			helper.assertTrue(gaunt.hurtServer(scene.level, scene.level.damageSources().generic(), 1000), "it should be killed");
			helper.assertValueEqual(soundsSentTo(scene.player), 0, "sounds from it");
		});
	}

	private static int soundsSentTo(ServerPlayer player) {
		return (int) TestPlayers.takePacketsSentTo(player, Packet.class).stream()
				.filter(packet -> packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket)
				.count();
	}

	/* Being killed */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void killedByAPlayerDropsHide(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(HIDES);
			gaunt.hurtServer(scene.level, scene.player.damageSources().playerAttack(scene.player), 1000);
			helper.assertTrue(gaunt.isDeadOrDying(), "it should die");
			helper.assertFalse(scene.player.isPassenger(), "and let go");
			int hides = hides(scene);
			helper.assertTrue(hides >= HIDES.gauntHideMin() && hides <= HIDES.gauntHideMax(), "hides dropped: " + hides);
			scene.pass(25);
			helper.assertTrue(gaunt.isRemoved(), "nothing should be left of it");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void killedOtherwiseDropsNothing(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summon(scene.player, HIDES);
			gaunt.hurtServer(scene.level, scene.level.damageSources().generic(), 1000);
			helper.assertTrue(gaunt.isDeadOrDying(), "it should die");
			helper.assertValueEqual(hides(scene), 0, "hides dropped");
		});
	}

	private static int hides(GauntScene scene) {
		return scene.level.getEntitiesOfClass(ItemEntity.class, new AABB(scene.start, scene.start).inflate(100)).stream()
				.filter(item -> item.getItem().is(ModItems.GAUNT_HIDE))
				.mapToInt(item -> item.getItem().getCount()).sum();
	}

	/* Endings other than the drop */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void loggingOutWhileCarried(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			scene.passUntil(10, () -> scene.height() > 15);
			Vec3 left = scene.player.position();
			assertBackOnTheGround(scene, left, gaunt);
			helper.assertValueEqual(scene.gaunts().size(), 0, "night-gaunts about");
		});
	}

	/** What is below where they hung is lava, so they are set down beside it. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void loggingOutOverLava(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			scene.passUntil(10, () -> scene.height() > 15);
			Vec3 left = scene.player.position();
			BlockPos below = BlockPos.containing(left.x, scene.start.y - 1, left.z);
			BlockPos.betweenClosed(below.offset(-3, 0, -3), below.offset(3, 0, 3)).forEach(pos -> scene.set(pos, Blocks.LAVA));
			assertBackOnTheGround(scene, left, gaunt);
		});
	}

	private static void assertBackOnTheGround(GauntScene scene, Vec3 left, NightGauntEntity gaunt) {
		GameTestHelper helper = scene.helper;
		TestPlayers.leave(scene.player);
		helper.assertTrue(gaunt.isRemoved(), "the night-gaunt should go with them");
		ServerPlayer back = TestPlayers.join(helper, scene.player.getGameProfile());
		helper.assertFalse(back.isPassenger(), "nothing should carry them");
		helper.assertTrue(back.getY() == scene.start.y, "they should stand on the ground, not at " + back.getY());
		helper.assertTrue(back.position().subtract(left).horizontalDistance() <= 8, "near where they left");
		helper.assertTrue(scene.level.noBlockCollision(back, back.getBoundingBox()), "not in a block");
		helper.assertTrue(back.fallDistance == 0, "with no fall behind them");
		helper.assertTrue(GauntDropPoint.isSafeBelow(scene.level, back.getX(), back.getY() + 1, back.getZ()), "and safe");

		HorrorConfig c = EldritchHorror.config();
		helper.assertFalse(GauntDirector.mayTake(back, c), "none may take them yet");
		for (int i = 0; i < c.gauntGraceSeconds() * TICKS_PER_SECOND; i++) {
			GauntDirector.tick(back);
		}
		helper.assertTrue(GauntDirector.mayTake(back, c), "but one may after a while");

		// The next time they join, they are where they left.
		TestPlayers.moveTo(back, back.position().add(0, 30, 0));
		TestPlayers.leave(back);
		ServerPlayer again = TestPlayers.join(helper, scene.player.getGameProfile());
		helper.assertTrue(again.getY() == scene.start.y + 30, "only a carry should bring them down");
	}

	/** As when the server stops or saves while they hang there, and the night-gaunt never lets go of them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nothingOfACarriedPlayersNightGauntIsSaved(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			helper.assertFalse(gaunt.saveAsPassenger(output(scene.level)), "with its rider");
			helper.assertFalse(scene.summon().save(output(scene.level)), "or with the land");
		});
	}

	private static TagValueOutput output(ServerLevel level) {
		return TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
	}

	/** Its target is far off and still in the game, so that it has no reason of its own to go. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goesWithTheLandWhenThatUnloads(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer target = TestPlayers.joinFarOff(helper);
		ChunkPos center = GauntScene.center(helper, UNLOADED_LAND);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, center);
		AtomicReference<NightGauntEntity> gaunt = new AtomicReference<>();
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(TestPlayers.step(() -> {
					helper.setTime(15000);
					gaunt.set(ModEntities.NIGHT_GAUNT.create(level, EntitySpawnReason.EVENT));
					gaunt.get().snapTo(GauntScene.start(level, center).add(0, 20, 0));
					gaunt.get().beginHunt(target, EldritchHorror.config());
					helper.assertTrue(level.addFreshEntity(gaunt.get()), "it should be there");
					TestPlayers.unloadLandAround(level, center);
				}, target))
				.thenWaitUntil(() -> helper.assertFalse(level.hasChunk(center.x(), center.z()), "the land should unload"))
				.thenWaitUntil(() -> helper.assertTrue(gaunt.get().getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK,
						"it should go with the land, not by " + gaunt.get().getRemovalReason()))
				.thenExecute(() -> TestPlayers.loadLandAround(level, center))
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load again"))
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(level.getEntities(ModEntities.NIGHT_GAUNT,
							new AABB(center.getMiddleBlockPosition(0)).inflate(80, 400, 80), found -> true).size(), 0,
							"night-gaunts that came back with the land");
					TestPlayers.leave(target);
				}, target))
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void dyingWhileCarried(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			scene.player.hurtServer(scene.level, scene.level.damageSources().generic(), 1000);
			helper.assertTrue(scene.player.isDeadOrDying(), "the player should die");
			scene.pass(1);
			helper.assertTrue(gaunt.isLeaving() && !gaunt.isVehicle(), "it should let go and leave");
			ServerPlayer respawned = scene.level.getServer().getPlayerList()
					.respawn(scene.player, false, Entity.RemovalReason.KILLED);
			helper.assertFalse(GauntDirector.isCarried(respawned), "they should not be carried");
			helper.assertTrue(scene.passUntil(11, gaunt::isRemoved), "and it should be gone");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void teleportedAwayWhileCarried(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			scene.player.teleportTo(scene.level.getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			helper.assertFalse(scene.player.isPassenger(), "it should have let go");
			helper.assertTrue(gaunt.isLeaving() && gaunt.level() == scene.level, "and leave, without following");
			helper.assertTrue(scene.passUntil(11, gaunt::isRemoved), "and be gone");

			// Having been let go, they come back where they left.
			Vec3 left = scene.player.position();
			TestPlayers.leave(scene.player);
			ServerPlayer back = TestPlayers.join(helper, scene.player.getGameProfile());
			helper.assertTrue(back.position().equals(left), "it should not matter when they next join");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void leavesAtDawn(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity hunting = scene.summon();
			scene.pass(5);
			helper.assertFalse(hunting.isLeaving(), "it should hunt by night");
			helper.setTime(GauntScene.DAWN);
			scene.pass(1);
			helper.assertTrue(hunting.isLeaving(), "and leave at dawn");
			helper.assertTrue(GauntDirector.summon(scene.player) == null, "none should come by day");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void finishesACarryAtDawn(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summonAndBeCarried(SHORT);
			helper.setTime(GauntScene.DAWN);
			scene.pass(1);
			helper.assertTrue(GauntDirector.isCarried(scene.player), "it should not let go because of dawn");
			helper.assertTrue(scene.passUntil(90, () -> !GauntDirector.isCarried(scene.player)), "but where it meant to");
			helper.assertTrue(scene.player.position().subtract(scene.start).horizontalDistance() >= 35, "far off");
			helper.assertTrue(gaunt.isLeaving(), "and then leave");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void notInPeaceful(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			Difficulty before = scene.level.getDifficulty();
			NightGauntEntity gaunt = scene.summonAndBeCarried(EldritchHorror.config());
			try {
				scene.level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
				scene.pass(1);
				helper.assertTrue(gaunt.isRemoved(), "it should be gone");
				helper.assertFalse(scene.player.isPassenger(), "and the player free");
				helper.assertTrue(GauntDirector.summon(scene.player) == null, "none should come");
				helper.assertFalse(GauntDirector.mayTake(scene.player, EldritchHorror.config()), "nor take anyone");
			} finally {
				scene.level.getServer().setDifficulty(before, true);
			}
		});
	}

	/* Blocks */

	/** Everything that some creature or other can break, trample, open or set off. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void changesNoBlocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		GauntScene.run(helper, HUT_LAND, start -> {
			BlockPos floor = BlockPos.containing(start);
			for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 3, 2))) {
				boolean wall = Math.abs(pos.getX() - floor.getX()) == 2 || Math.abs(pos.getZ() - floor.getZ()) == 2;
				if (pos.getY() == floor.getY() + 3) {
					// Persistent, as leaves with no tree decay by themselves.
					level.setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
				} else if (wall) {
					level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
				}
			}
			Block[] delicate = {Blocks.FARMLAND, Blocks.TURTLE_EGG, Blocks.COBWEB, Blocks.STONE_PRESSURE_PLATE,
					Blocks.SHORT_GRASS, Blocks.POWDER_SNOW, Blocks.TORCH, Blocks.OAK_SLAB};
			for (int i = 0; i < 24; i++) {
				level.setBlock(floor.offset(i - 12, 0, 5), delicate[i % delicate.length].defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}, start -> !NightTracker.hasOpenSky(level, BlockPos.containing(start).above()), scene -> {
			BlockPos floor = BlockPos.containing(scene.start);
			try {
				Map<BlockPos, BlockState> before = snapshot(level, floor);
				NightGauntEntity gaunt = scene.summon();
				helper.assertTrue(scene.passUntil(EldritchHorror.config().gauntPatienceSeconds() + 11, gaunt::isRemoved),
						"it should circle and go");
				helper.assertTrue(snapshot(level, floor).equals(before), "circling should change nothing");

				TestPlayers.moveTo(scene.player, scene.start.add(0, 0, 4));
				scene.summonAndBeCarried(SHORT);
				helper.assertTrue(scene.passUntil(90, () -> !scene.player.isPassenger()), "it should carry them off");
				helper.assertTrue(snapshot(level, floor).equals(before), "a carry should change nothing");
			} finally {
				for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-12, 0, -12), floor.offset(12, 4, 12))) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		});
	}

	private static Map<BlockPos, BlockState> snapshot(ServerLevel level, BlockPos floor) {
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-12, -1, -12), floor.offset(11, 10, 11))) {
			blocks.put(pos.immutable(), level.getBlockState(pos));
		}
		return blocks;
	}
}
