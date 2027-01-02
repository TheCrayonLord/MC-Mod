package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/** Tests of the screecher itself. They run at night, as it leaves by day. */
public class ScreecherEntityGameTest {
	private static final String NIGHT = "eldritchhorror-gametest:screecher_night";
	/** Apart from the rest, as its trees and its hunt would be in the way of tests on the same land. */
	private static final String GROVE = "eldritchhorror-gametest:grove_night";
	private static final long NIGHT_TIME = 15000;
	private static final long DAWN = 24000;
	private static final int SIZE = 8;
	private static final int FLOOR = 1;
	private static final Vec3 PLAYER_SPOT = new Vec3(4.5, FLOOR + 1, 4.5);
	private static final Vec3 SCREECHER_SPOT = new Vec3(1, FLOOR + 1, 1);

	/** How many times each screecher's visit has ended. Forgets those that are gone. */
	private static final Map<ScreecherEntity, Integer> ENDED = new WeakHashMap<>();

	static {
		ScreecherEntity.VISIT_ENDED.register(screecher -> ENDED.merge(screecher, 1, Integer::sum));
	}

	private static void floor(GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR, 0, SIZE - 1, FLOOR, SIZE - 1)) {
			helper.setBlock(pos, Blocks.STONE);
		}
	}

	/** Joins a player whom the screecher can hurt, on a stone floor. */
	private static ServerPlayer joinPrey(GameTestHelper helper) {
		// The clock has run on since the environment set it, for as long as the tests' chunks took to load.
		helper.setTime(NIGHT_TIME);
		floor(helper);
		ServerPlayer player = TestPlayers.join(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		TestPlayers.moveTo(player, helper.absoluteVec(PLAYER_SPOT));
		return player;
	}

	private static ScreecherEntity hunt(GameTestHelper helper, ServerPlayer prey, Vec3 spot, Adaptations a) {
		ScreecherEntity screecher = helper.spawn(ModEntities.SCREECHER, spot);
		screecher.beginVisit(prey, a);
		return screecher;
	}

	/** One that is on a visit but does not move or strike. */
	private static ScreecherEntity still(GameTestHelper helper, ServerPlayer prey) {
		ScreecherEntity screecher = hunt(helper, prey, SCREECHER_SPOT, Adaptations.none());
		screecher.setNoAi(true);
		return screecher;
	}

	/** Hits it without waiting for the moment after each hit in which the game ignores the next. */
	private static void hit(ScreecherEntity screecher, DamageSource source, float damage) {
		screecher.damageCooldownTime = 0;
		screecher.hurtServer((ServerLevel) screecher.level(), source, damage);
	}

	private static int sinewsNear(GameTestHelper helper, Entity entity) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, entity.getBoundingBox().inflate(3)).stream()
				.peek(item -> helper.assertTrue(item.getItem().is(ModItems.STRANGE_SINEW), "only sinew should drop"))
				.mapToInt(item -> item.getItem().getCount()).sum();
	}

	private static void finish(GameTestHelper helper, ScreecherEntity screecher, ServerPlayer player) {
		screecher.discard();
		TestPlayers.leave(player);
		helper.succeed();
	}

	/** Runs a test that is over within one tick. */
	private static void withScreecher(GameTestHelper helper, Body body) {
		ServerPlayer player = joinPrey(helper);
		TestPlayers.step(() -> {
			ScreecherEntity screecher = still(helper, player);
			body.run(screecher, player);
			finish(helper, screecher, player);
		}, player).run();
	}

	private interface Body {
		void run(ScreecherEntity screecher, ServerPlayer player);
	}

	/** Walls the player in with a stone box, 3 blocks wide, and returns where its blocks are. */
	private static List<BlockPos> box(GameTestHelper helper) {
		List<BlockPos> box = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(3, FLOOR + 1, 3, 5, FLOOR + 3, 5)) {
			boolean inside = pos.getX() == 4 && pos.getZ() == 4 && pos.getY() < FLOOR + 3;
			if (!inside) {
				helper.setBlock(pos, Blocks.STONE);
				box.add(pos.immutable());
			}
		}
		return box;
	}

	@GameTest(environment = NIGHT)
	public void cannotBeKilled(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			float health = screecher.getHealth();
			for (int i = 0; i < 200; i++) {
				hit(screecher, player.damageSources().playerAttack(player), 50);
				helper.assertTrue(screecher.isAlive() && screecher.getHealth() == health, "it should be unharmed");
			}
			helper.assertTrue(screecher.isDrivenOff(), "it should have been driven off");
			int sinews = sinewsNear(helper, screecher);
			helper.assertTrue(sinews >= 1 && sinews <= 2, "it should drop its sinew once: " + sinews);
		});
	}

	@GameTest(environment = NIGHT)
	public void onlyFireHurtsItWithoutAPlayer(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			DamageSources sources = player.damageSources();
			Mob zombie = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.EVENT);
			screecher.kill(helper.getLevel());
			for (DamageSource source : List.of(sources.genericKill(), sources.fellOutOfWorld(), sources.fall(),
					sources.drown(), sources.cactus(), sources.inWall(), sources.generic(), sources.explosion(null, null),
					sources.mobAttack(zombie), sources.mobAttack(screecher))) {
				hit(screecher, source, Float.MAX_VALUE);
				helper.assertTrue(screecher.isAlive(), "it should survive " + source.getMsgId());
			}
			screecher.setHealth(0);
			helper.assertTrue(screecher.isAlive() && screecher.getHealth() == 1, "its health should stop at 1");
			helper.assertFalse(screecher.isLeaving(), "it should not leave");
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(), "damage counted");

			hit(screecher, sources.genericKill(), Float.MAX_VALUE);
			hit(screecher, new DamageSource(sources.genericKill().typeHolder(), player), Float.MAX_VALUE);
			helper.assertTrue(screecher.isAlive() && screecher.isDrivenOff(), "a player can at most drive it off");
		});
	}

	/** Each as the game itself deals it, over 4 seconds. Lava does 4 points and the rest 1, twice a second or once. */
	@GameTest(environment = NIGHT)
	public void fireInTheWorldCountsForAQuarter(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			double factor = EldritchHorror.config().screecher().fireFactor();
			helper.assertValueEqual(factor, 0.25, "what fire counts for");

			for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR, 0, 2, FLOOR, 2)) {
				helper.setBlock(pos, Blocks.MAGMA_BLOCK);
			}
			assertBurnt(helper, player, screecher, 8 * factor, "on magma");
			helper.assertFalse(screecher.isOnFire(), "magma should not set it alight");
			floor(helper);

			ScreecherEntity burning = still(helper, player);
			burning.igniteForSeconds(8);
			assertBurnt(helper, player, burning, 4 * factor, "while alight");

			helper.setBlock(new BlockPos(1, FLOOR + 1, 1), Blocks.FIRE);
			assertBurnt(helper, player, still(helper, player), 8 * factor, "in fire");

			helper.setBlock(new BlockPos(1, FLOOR + 1, 1), Blocks.LAVA);
			assertBurnt(helper, player, still(helper, player), 8 * 4 * factor, "in lava");
			helper.setBlock(new BlockPos(1, FLOOR + 1, 1), Blocks.AIR);
		});
	}

	private static void assertBurnt(GameTestHelper helper, ServerPlayer player, ScreecherEntity screecher,
			double expected, String where) {
		for (int i = 0; i < 80; i++) {
			// Without a will of its own it does not fall, and so does not learn that it stands on anything.
			screecher.setOnGround(true);
			tickOnce(screecher);
		}
		Map<DamageKind, Double> counted = screecher.damageThisVisit();
		screecher.discard();
		helper.assertValueEqual(counted.keySet(), Set.of(DamageKind.FIRE), "kinds of damage " + where);
		// The first burn can come a moment late.
		double burnt = counted.get(DamageKind.FIRE);
		helper.assertTrue(burnt > expected * 0.7 && burnt <= expected + 1e-6,
				"damage " + where + " should be " + expected + ", was " + burnt);
	}

	@GameTest(environment = NIGHT)
	public void fireAloneDrivesItOff(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			hit(screecher, screecher.damageSources().lava(), 300);
			for (int i = 0; i < 20; i++) {
				tickOnce(screecher);
			}
			hit(screecher, screecher.damageSources().onFire(), 296);
			helper.assertFalse(screecher.isDrivenOff(), "596 points of fire should not be enough");
			for (int i = 0; i < 20; i++) {
				tickOnce(screecher);
			}
			hit(screecher, screecher.damageSources().hotFloor(), 4);
			helper.assertTrue(screecher.isDrivenOff() && screecher.isLeaving(), "600 points of fire should be enough");
			int sinews = sinewsNear(helper, screecher);
			helper.assertTrue(sinews >= 1 && sinews <= 2, "wrong number of sinews: " + sinews);
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.FIRE, 150.0), "damage counted");
		});
	}

	/** What it drops falls into the lava that drove it off. */
	@GameTest(environment = NIGHT, maxTicks = 200)
	public void itsSinewOutlastsTheLavaThatDroveItOff(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(6.5, FLOOR + 1, 6.5)));
		for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR + 1, 0, 4, FLOOR + 3, 4)) {
			boolean inside = pos.getX() > 0 && pos.getX() < 4 && pos.getZ() > 0 && pos.getZ() < 4;
			helper.setBlock(pos, inside ? pos.getY() == FLOOR + 1 ? Blocks.LAVA : Blocks.AIR : Blocks.STONE);
		}
		ScreecherEntity screecher = hunt(helper, player, new Vec3(2.5, FLOOR + 1, 2.5), Adaptations.none());
		screecher.setNoAi(true);
		hit(screecher, screecher.damageSources().lava(), 596);
		int[] dropped = new int[1];
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(screecher.isDrivenOff(), "the lava itself should do the rest"))
				.thenExecute(TestPlayers.step(() -> {
					dropped[0] = sinewsNear(helper, screecher);
					helper.assertTrue(dropped[0] > 0, "it should drop its sinew");
				}, player))
				.thenIdle(40)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(sinewsNear(helper, screecher), dropped[0], "sinews left");
					helper.getLevel().getEntitiesOfClass(ItemEntity.class, screecher.getBoundingBox().inflate(3)).forEach(item -> {
						helper.assertTrue(item.isInLava(), "it should have lain in the lava all along");
						item.discard();
					});
					BlockPos.betweenClosed(0, FLOOR + 1, 0, 4, FLOOR + 3, 4).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
					finish(helper, screecher, player);
				}, player));
	}

	/** In the same tick, either one first, and however much stronger the other is. */
	@GameTest(environment = NIGHT)
	public void aBlowWhileItBurnsCountsInFull(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			ServerLevel level = helper.getLevel();
			DamageSource sword = player.damageSources().playerAttack(player);
			DamageSource lava = player.damageSources().lava();
			helper.assertTrue(screecher.hurtServer(level, lava, 4), "the lava should burn it");
			helper.assertTrue(screecher.hurtServer(level, sword, 3), "a weak blow should count while it burns");
			helper.assertFalse(screecher.hurtServer(level, sword, 3), "a second blow should come too soon");
			helper.assertFalse(screecher.hurtServer(level, lava, 4), "a second burn should come too soon");
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.FIRE, 1.0, DamageKind.MELEE, 3.0),
					"damage counted, the lava first");

			ScreecherEntity other = still(helper, player);
			helper.assertTrue(other.hurtServer(level, sword, 8), "the blow should land");
			helper.assertTrue(other.hurtServer(level, lava, 4), "the lava should burn it after a strong blow");
			helper.assertValueEqual(other.damageThisVisit(), Map.of(DamageKind.FIRE, 1.0, DamageKind.MELEE, 8.0),
					"damage counted, the blow first");
			for (int i = 0; i < 10; i++) {
				tickOnce(other);
			}
			helper.assertTrue(other.hurtServer(level, sword, 8), "the next blow should be due");
			helper.assertTrue(other.hurtServer(level, lava, 4), "the next burn should be due");
			helper.assertValueEqual(other.damageThisVisit(), Map.of(DamageKind.FIRE, 2.0, DamageKind.MELEE, 16.0),
					"damage counted half a second later");
			other.discard();
		});
	}

	@GameTest(environment = NIGHT)
	public void theVoidRemovesItWithoutDrops(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			screecher.setPos(screecher.getX(), helper.getLevel().getMinY() - 100, screecher.getZ());
			screecher.tick();
			helper.assertValueEqual(screecher.getRemovalReason(), Entity.RemovalReason.DISCARDED, "removal reason");
			helper.assertValueEqual(sinewsNear(helper, screecher), 0, "sinews dropped");
			helper.assertFalse(screecher.isDrivenOff(), "it was not driven off");
		});
	}

	@GameTest(environment = NIGHT)
	public void driveOffAt150(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			DamageSource melee = player.damageSources().playerAttack(player);
			TestPlayers.takeSoundsSentTo(player);
			hit(screecher, melee, 149);
			helper.assertFalse(screecher.isDrivenOff() || screecher.isLeaving(), "149 damage should not be enough");
			helper.assertValueEqual(sinewsNear(helper, screecher), 0, "sinews dropped so far");

			hit(screecher, melee, 1);
			helper.assertTrue(screecher.isDrivenOff() && screecher.isLeaving(), "150 damage should be enough");
			int sinews = sinewsNear(helper, screecher);
			helper.assertTrue(sinews >= 1 && sinews <= 2, "wrong number of sinews: " + sinews);
			helper.assertTrue(TestPlayers.takeSoundsSentTo(player).stream().anyMatch(packet -> packet.getSound().value()
					.location().equals(EldritchHorror.id("screech_near"))), "it should screech");
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.MELEE, 150.0), "damage counted");
		});
	}

	@GameTest(environment = NIGHT)
	public void adaptationHalvesDamage(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		TestPlayers.step(() -> {
			ScreecherEntity screecher = hunt(helper, player, SCREECHER_SPOT,
					new Adaptations(List.of(DamageKind.MELEE), 2));
			hit(screecher, player.damageSources().playerAttack(player), 100);
			hit(screecher, player.damageSources().thrown(player, player), 10);
			helper.assertValueEqual(screecher.damageThisVisit(),
					Map.of(DamageKind.MELEE, 50.0, DamageKind.PROJECTILE, 10.0), "damage counted");
			double speed = screecher.getAttributeValue(Attributes.MOVEMENT_SPEED);
			helper.assertTrue(Math.abs(speed - 0.36 * 1.1) < 1e-6, "two returns should make it faster: " + speed);
			finish(helper, screecher, player);
		}, player).run();
	}

	@GameTest(environment = NIGHT)
	public void itsColourGoesByTheLand(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		TestPlayers.step(() -> {
			BlockPos spot = BlockPos.containing(helper.absoluteVec(SCREECHER_SPOT));
			try (LandsGameTest.Land land = new LandsGameTest.Land(helper.getLevel(), spot)) {
				land.set(Biomes.PLAINS);
				ScreecherEntity screecher = still(helper, player);
				helper.assertValueEqual(screecher.colour(), ScreecherColour.BONE_GREY, "colour on the plains");
				land.set(Biomes.SNOWY_TAIGA);
				helper.assertValueEqual(screecher.colour(), ScreecherColour.BONE_GREY, "colour of one already here");
				screecher.discard();
				ScreecherEntity pale = still(helper, player);
				helper.assertValueEqual(pale.colour(), ScreecherColour.GRAVE_PALE, "colour in the snow");
				land.set(Biomes.SWAMP);
				helper.assertValueEqual(pale.colour(), ScreecherColour.GRAVE_PALE, "colour once it is elsewhere");
				ScreecherEntity black = still(helper, player);
				helper.assertValueEqual(black.colour(), ScreecherColour.ASH_BLACK, "colour in the swamp");
				helper.assertTrue(black.getEntityData().getNonDefaultValues().stream()
						.anyMatch(value -> value.value().equals(ScreecherColour.ASH_BLACK.ordinal())),
						"clients should be told");
				pale.discard();
				finish(helper, black, player);
			}
		}, player).run();
	}

	@GameTest(environment = NIGHT)
	public void petsCountForTheirOwner(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(6, FLOOR + 1, 6));
			hit(screecher, wolf.damageSources().mobAttack(wolf), 10);
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(), "damage from a wild wolf");
			wolf.tame(player);
			hit(screecher, wolf.damageSources().mobAttack(wolf), 10);
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.MELEE, 10.0), "damage from a pet");
			wolf.discard();
		});
	}

	@GameTest(environment = NIGHT)
	public void sortsDamageByKind(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			DamageSources sources = player.damageSources();
			Map<DamageSource, DamageKind> expected = new HashMap<>();
			expected.put(sources.playerAttack(player), DamageKind.MELEE);
			expected.put(sources.mace(player), DamageKind.MELEE);
			expected.put(sources.mobAttack(player), DamageKind.MELEE);
			expected.put(sources.trident(screecher, player), DamageKind.PROJECTILE);
			expected.put(sources.thrown(screecher, player), DamageKind.PROJECTILE);
			expected.put(sources.windCharge(screecher, player), DamageKind.PROJECTILE);
			expected.put(sources.onFire(), DamageKind.FIRE);
			expected.put(sources.lava(), DamageKind.FIRE);
			expected.put(sources.explosion(screecher, player), DamageKind.EXPLOSION);
			expected.put(sources.indirectMagic(screecher, player), DamageKind.MAGIC);
			expected.put(sources.magic(), DamageKind.MAGIC);
			expected.put(sources.fall(), DamageKind.OTHER);
			expected.put(sources.generic(), DamageKind.OTHER);
			expected.forEach((source, kind) ->
					helper.assertValueEqual(ScreecherEntity.kindOf(source), kind, "kind of " + source.getMsgId()));
			helper.assertValueEqual(ScreecherEntity.kindOf(new DamageSource(helper.getLevel().registryAccess()
					.getOrThrow(DamageTypes.FIREBALL), screecher, player)),
					DamageKind.FIRE, "kind of a fireball");
		});
	}

	@GameTest(environment = NIGHT)
	public void leavesAtDawn(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			screecher.tick();
			helper.assertFalse(screecher.isLeaving(), "it should stay for the night");
			long before = helper.getLevel().getOverworldClockTime();
			helper.setTime(DAWN);
			try {
				screecher.tick();
			} finally {
				helper.setTime(before);
			}
			helper.assertTrue(screecher.isLeaving(), "it should leave at dawn");
			helper.assertFalse(screecher.isDrivenOff(), "it was not driven off");
			helper.assertFalse(screecher.isRemoved(), "it should not vanish in plain sight");
		});
	}

	@GameTest(environment = NIGHT)
	public void leavesWhenTargetDies(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			player.hurtServer(helper.getLevel(), player.damageSources().genericKill(), Float.MAX_VALUE);
			helper.assertTrue(player.isDeadOrDying(), "the player should be dead");
			screecher.tick();
			helper.assertTrue(screecher.isLeaving() && !screecher.isDrivenOff(), "it should leave");
		});
	}

	@GameTest(environment = NIGHT)
	public void leavesWhenTargetLogsOut(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			TestPlayers.leave(player);
			screecher.tick();
			helper.assertTrue(screecher.isLeaving() && !screecher.isDrivenOff(), "it should leave");
		});
	}

	@GameTest(environment = NIGHT)
	public void vanishesOnceUnseenAndReportsItsVisit(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			hit(screecher, player.damageSources().playerAttack(player), 150);
			screecher.tick();
			helper.assertFalse(screecher.isRemoved() || ENDED.containsKey(screecher), "it should still be in sight");

			// Shut it in, out of everyone's sight.
			for (BlockPos pos : BlockPos.betweenClosed(-1, FLOOR, -1, 2, FLOOR + 6, 2)) {
				boolean inside = pos.getX() >= 0 && pos.getX() < 2 && pos.getZ() >= 0 && pos.getZ() < 2
						&& pos.getY() > FLOOR && pos.getY() < FLOOR + 6;
				if (!inside) {
					helper.setBlock(pos, Blocks.STONE);
				}
			}
			screecher.tick();
			helper.assertTrue(screecher.isRemoved(), "it should vanish once out of sight");
			helper.assertValueEqual(ENDED.get(screecher), 1, "visits ended");
			helper.assertValueEqual(screecher.damageThisVisit(), Map.of(DamageKind.MELEE, 150.0), "damage after the end");
		});
	}

	@GameTest(environment = NIGHT)
	public void vanishesAfterTenSecondsInPlainSight(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			screecher.leave(false);
			for (int i = 0; i < 200; i++) {
				screecher.tick();
				helper.assertFalse(screecher.isRemoved(), "it vanished early, after ticks: " + i);
			}
			screecher.tick();
			helper.assertTrue(screecher.isRemoved(), "it should be gone after 10 seconds");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = 100)
	public void fleesFromPlayers(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		// The test is fenced in, so start them both in one corner.
		TestPlayers.moveTo(player, helper.absoluteVec(SCREECHER_SPOT));
		ScreecherEntity screecher = hunt(helper, player, SCREECHER_SPOT.add(2, 0, 2), Adaptations.none());
		double before = screecher.distanceTo(player);
		screecher.leave(true);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(screecher.distanceTo(player) > before + 3, "it should run away"))
				.thenExecute(() -> finish(helper, screecher, player));
	}

	@GameTest(environment = NIGHT)
	public void doesNotStrikeOnceDrivenOff(GameTestHelper helper) {
		whileHunting(helper, (screecher, player) -> {
			// It cannot strike a creative player, so by the end of this its next strike is due.
			player.setGameMode(GameType.CREATIVE);
			for (int i = 0; i < 30; i++) {
				tickOnce(screecher);
			}
			player.setGameMode(GameType.SURVIVAL);
			helper.assertTrue(screecher.canStrike(player), "the player should be in reach");
		});
	}

	@GameTest(environment = NIGHT)
	public void doesNotApproachOnceDrivenOff(GameTestHelper helper) {
		whileHunting(helper, (screecher, player) -> {
			TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(0.5, FLOOR + 1, 0.5)));
			helper.assertFalse(screecher.canStrike(player), "the player should be out of reach");
		});
	}

	/**
	 * Drives it off in the middle of its hunt, just after the given preparation, and checks that
	 * it gives up at once. Its goals are only chosen afresh every second tick, so this is done on
	 * both kinds of tick.
	 */
	private static void whileHunting(GameTestHelper helper, Body prepare) {
		ServerPlayer player = joinPrey(helper);
		TestPlayers.step(() -> {
			for (int parity = 0; parity < 2; parity++) {
				TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(3, FLOOR + 1, 3)));
				player.setHealth(player.getMaxHealth());
				player.damageCooldownTime = 0;
				ScreecherEntity screecher = hunt(helper, player, new Vec3(5, FLOOR + 1, 5), Adaptations.none());
				for (int i = 0; i < 4 || (screecher.tickCount + screecher.getId()) % 2 != parity; i++) {
					tickOnce(screecher);
				}
				helper.assertTrue(player.getHealth() < player.getMaxHealth(), "it should have struck while hunting");

				prepare.run(screecher, player);
				player.setHealth(player.getMaxHealth());
				player.damageCooldownTime = 0;
				// Not by a blow, which would knock it into the air, where it cannot set off anywhere.
				screecher.leave(true);
				double distance = screecher.distanceTo(player);
				for (int i = 0; i < 10; i++) {
					tickOnce(screecher);
					helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after the drive-off");
					helper.assertTrue(screecher.distanceTo(player) > distance - 0.3, "it should not come closer");
				}
				screecher.discard();
			}
			TestPlayers.leave(player);
			helper.succeed();
		}, player).run();
	}

	/** Ticks it as the level does. */
	private static void tickOnce(ScreecherEntity screecher) {
		screecher.tickCount++;
		screecher.tick();
	}

	@GameTest(environment = NIGHT, maxTicks = 700)
	public void neverBreaksBlocks(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		List<BlockPos> box = box(helper);
		ScreecherEntity screecher = hunt(helper, player, SCREECHER_SPOT, Adaptations.none());
		helper.startSequence()
				.thenExecuteFor(600, TestPlayers.step(() -> {
					box.forEach(pos -> helper.assertBlockPresent(Blocks.STONE, pos));
					helper.assertFalse(screecher.isLeaving() || screecher.isRemoved(), "it should wait");
				}, player))
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of the sealed-in player");
					helper.assertTrue(screecher.distanceTo(player) < 6, "it should wait close by");
					finish(helper, screecher, player);
				}, player));
	}

	@GameTest(environment = NIGHT, maxTicks = 100)
	public void sparesBlocksUnderfoot(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		BlockState farmland = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
		for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR, 0, 1, FLOOR, 1)) {
			helper.setBlock(pos, farmland);
		}
		ScreecherEntity screecher = hunt(helper, player, SCREECHER_SPOT.add(0, 4, 0), Adaptations.none());
		screecher.removeFreeWill();

		BlockPos egg = new BlockPos(7, FLOOR + 1, 0);
		BlockPos ice = new BlockPos(7, FLOOR + 1, 2);
		helper.setBlock(egg, Blocks.TURTLE_EGG);
		helper.setBlock(ice, Blocks.BRITTLE_ICE);
		BlockState iceBefore = helper.getBlockState(ice);
		for (int i = 0; i < 2000; i++) {
			stepOn(helper, egg, screecher);
			stepOn(helper, ice, screecher);
		}
		helper.assertBlockPresent(Blocks.TURTLE_EGG, egg);
		helper.assertBlockState(ice, iceBefore);
		helper.assertFalse(helper.getLevel().getBlockTicks().hasScheduledTick(helper.absolutePos(ice), Blocks.BRITTLE_ICE),
				"the ice should not be cracking");

		helper.startSequence()
				.thenIdle(30)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(screecher.onGround(), "it should have landed");
					for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR, 0, 1, FLOOR, 1)) {
						helper.assertBlockPresent(Blocks.FARMLAND, pos);
					}
					finish(helper, screecher, player);
				}, player));
	}

	private static void stepOn(GameTestHelper helper, BlockPos pos, Entity entity) {
		BlockState state = helper.getBlockState(pos);
		state.getBlock().stepOn(helper.getLevel(), helper.absolutePos(pos), state, entity);
	}

	/** The rule behind the next test: it reaches through a gap, but not through a wall or too far. */
	@GameTest(environment = NIGHT)
	public void strikesOnlyThroughOpeningsInReach(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			double reach = EldritchHorror.config().screecher().reach() + player.getBbWidth() / 2;
			TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(4.5, FLOOR + 1, 7)));
			screecher.setPos(player.position().subtract(0, 0, reach - 0.1));
			helper.assertTrue(screecher.canStrike(player), "the player should be just in reach");
			screecher.setPos(player.position().subtract(0, 0, reach + 0.1));
			helper.assertFalse(screecher.canStrike(player), "the player should be just out of reach");

			TestPlayers.moveTo(player, helper.absoluteVec(PLAYER_SPOT));
			screecher.setPos(helper.absoluteVec(new Vec3(4.5, FLOOR + 1, 1)));
			helper.assertTrue(screecher.canStrike(player), "nothing is in the way");
			box(helper);
			helper.assertFalse(screecher.canStrike(player), "the wall should be in the way");
			helper.setBlock(new BlockPos(4, FLOOR + 2, 3), Blocks.STONE_SLAB);
			helper.assertTrue(screecher.canStrike(player), "the gap should let it through");
		});
	}

	/** The gap is half a block high, too low to crawl through. It starts on the far side of the box, so it has to find it. */
	@GameTest(environment = NIGHT, maxTicks = 400)
	public void reachesThroughGap(GameTestHelper helper) {
		ServerPlayer player = joinPrey(helper);
		box(helper);
		helper.setBlock(new BlockPos(5, FLOOR + 2, 4), Blocks.STONE_SLAB);
		ScreecherEntity screecher = hunt(helper, player, SCREECHER_SPOT, Adaptations.none());
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the player should be hurt"))
				.thenExecute(() -> finish(helper, screecher, player));
	}

	/* What gear is worth against it */

	/** Dresses the player in the best armour there is. */
	private static void armour(GameTestHelper helper, ServerPlayer player) {
		var protection = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(Enchantments.PROTECTION);
		Map.of(EquipmentSlot.HEAD, Items.NETHERITE_HELMET, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE,
				EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, EquipmentSlot.FEET, Items.NETHERITE_BOOTS).forEach((slot, item) -> {
			ItemStack piece = new ItemStack(item);
			piece.enchant(protection, 4);
			player.setItemSlot(slot, piece);
		});
		player.doTick();
		helper.assertValueEqual(player.getArmorValue(), 20, "armour worn");
	}

	@GameTest(environment = NIGHT)
	public void armourStopsOnlyPartOfAStrike(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			HorrorConfig c = EldritchHorror.config();
			helper.assertValueEqual(helper.getLevel().getDifficulty(), Difficulty.NORMAL, "difficulty");
			screecher.doHurtTarget(helper.getLevel(), player);
			double bare = player.getMaxHealth() - player.getHealth();
			helper.assertTrue(Math.abs(bare - c.screecher().attackDamage()) < 1e-3, "damage to a bare player: " + bare);

			armour(helper, player);
			player.setHealth(player.getMaxHealth());
			player.damageCooldownTime = 0;
			screecher.doHurtTarget(helper.getLevel(), player);
			double armoured = player.getMaxHealth() - player.getHealth();
			double piercing = c.screecher().attackDamage() * c.screecher().armourPiercingShare();
			helper.assertTrue(armoured >= piercing, "damage through netherite: " + armoured);
			helper.assertTrue(armoured < bare - 1, "armour should still be worth wearing: " + armoured);
		});
	}

	@GameTest(environment = NIGHT)
	public void strikesAShieldAside(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			ItemStack shield = new ItemStack(Items.SHIELD);
			player.setItemInHand(InteractionHand.OFF_HAND, shield);
			player.lookAt(EntityAnchorArgument.Anchor.EYES, screecher.getEyePosition());
			player.startUsingItem(InteractionHand.OFF_HAND);
			for (int i = 0; i < 10; i++) {
				player.doTick();
			}
			helper.assertTrue(player.isBlocking(), "the shield should be up");

			screecher.doHurtTarget(helper.getLevel(), player);
			helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after the strike on the shield");
			helper.assertFalse(player.isBlocking(), "the shield should be down");
			helper.assertTrue(player.getCooldowns().isOnCooldown(shield), "the shield should be out of use");

			player.damageCooldownTime = 0;
			screecher.doHurtTarget(helper.getLevel(), player);
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the next strike should land");
		});
	}

	@GameTest(environment = NIGHT)
	public void huntsBySightAndSound(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			screecher.tick();
			helper.assertTrue(screecher.isAggressive(), "it should see the player");
			box(helper);
			screecher.tick();
			helper.assertFalse(screecher.isAggressive(), "a hidden player who keeps still goes unnoticed");
			TestPlayers.moveTo(player, player.position().add(0.1, 0, 0));
			screecher.tick();
			helper.assertTrue(screecher.isAggressive(), "it should hear the player move");
			player.setShiftKeyDown(true);
			TestPlayers.moveTo(player, player.position().subtract(0.1, 0, 0));
			screecher.tick();
			helper.assertFalse(screecher.isAggressive(), "a hidden player who sneaks goes unnoticed");
		});
	}

	@GameTest(environment = NIGHT)
	public void seeingItDrainsSanity(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			helper.assertTrue(drainOverOneSecond(screecher, player) > 0.05, "seeing it should drain sanity");
			box(helper);
			helper.assertTrue(drainOverOneSecond(screecher, player) < 0.05, "it should not drain sanity unseen");
		});
	}

	private static double drainOverOneSecond(ScreecherEntity screecher, ServerPlayer player) {
		HorrorConfig c = EldritchHorror.config();
		PlayerHorror.set(player, PlayerHorror.get(player).withSanity(c.sanity().sanityMax() / 2));
		SanityTicker.tick(player);
		for (int i = 0; i < 20; i++) {
			screecher.tick();
		}
		double before = PlayerHorror.get(player).sanity();
		SanityTicker.tick(player);
		return before - PlayerHorror.get(player).sanity();
	}

	@GameTest(environment = NIGHT)
	public void leavesHideThePlayerButDoNotProtectThem(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			screecher.setPos(helper.absoluteVec(new Vec3(4.5, FLOOR + 1, 1)));
			box(helper).forEach(pos -> helper.setBlock(pos, Blocks.OAK_LEAVES));
			helper.assertTrue(screecher.canStrike(player), "it should strike through the leaves");
			helper.assertFalse(screecher.isInSightOf(player), "the player should not see it");
			screecher.tick();
			helper.assertFalse(screecher.isAggressive(), "it should not see the player");
		});
	}

	/**
	 * A belt of oaks as the game grows them, close enough together that their leaves meet, stands
	 * between it and the player. It is too wide to go round in the time there is.
	 */
	@GameTest(environment = GROVE, maxTicks = 2000)
	public void huntsThroughWoodland(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.joinFarOff(helper);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, player);
		Map<BlockPos, Block> woodland = new HashMap<>();
		ScreecherEntity[] screecher = new ScreecherEntity[1];
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(TestPlayers.step(() -> {
					helper.setTime(NIGHT_TIME);
					BlockPos column = player.blockPosition();
					BlockPos spot = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()));
					TestPlayers.moveTo(player, Vec3.atBottomCenterOf(spot));
					player.setGameMode(GameType.SURVIVAL);
					player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());

					growGrove(helper, spot, woodland);
					screecher[0] = ModEntities.SCREECHER.create(level, EntitySpawnReason.EVENT);
					screecher[0].snapTo(Vec3.atBottomCenterOf(spot.east(26)));
					screecher[0].beginVisit(player, Adaptations.none());
					level.addFreshEntity(screecher[0]);
				}, player))
				.thenIdle(300)
				.thenExecute(() -> {
					try {
						helper.assertTrue(player.getHealth() < player.getMaxHealth(),
								"it should have struck the player, and is this far away: " + screecher[0].distanceTo(player));
						// Not the whole state, as leaves keep count of how far they are from a log.
						woodland.forEach((pos, block) ->
								helper.assertValueEqual(level.getBlockState(pos).getBlock(), block, "block of the woodland at " + pos));
					} finally {
						screecher[0].discard();
						woodland.keySet().forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(),
								Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
						TestPlayers.leave(player);
					}
				})
				.thenSucceed();
	}

	/** Grows oaks to the east of this spot, and adds what they are made of to the map. */
	private static void growGrove(GameTestHelper helper, BlockPos spot, Map<BlockPos, Block> woodland) {
		ServerLevel level = helper.getLevel();
		Feature oak = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(TreeFeatures.OAK).value();
		RandomSource random = RandomSource.create(1);
		int grown = 0;
		for (int x = 8; x <= 20; x += 4) {
			for (int z = -24; z <= 24; z += 4) {
				BlockPos foot = spot.offset(x, 0, z + x / 4 % 2 * 2);
				level.setBlock(foot.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
				grown += oak.place(level, level.getChunkSource().getGenerator(), random, foot) ? 1 : 0;
			}
		}
		helper.assertValueEqual(grown, 52, "oaks grown");
		for (BlockPos pos : BlockPos.betweenClosed(spot.offset(0, 0, -30), spot.offset(28, 12, 32))) {
			BlockState state = level.getBlockState(pos);
			if (!state.isAir()) {
				woodland.put(pos.immutable(), state.getBlock());
			}
		}
	}

	@GameTest(environment = NIGHT)
	public void waterDoesNotSlowIt(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			double onLand = distanceMoved(screecher, helper.absoluteVec(new Vec3(2, FLOOR + 1, 2)));
			for (BlockPos pos : BlockPos.betweenClosed(0, FLOOR + 1, 0, SIZE - 1, FLOOR + 7, SIZE - 1)) {
				boolean wall = pos.getX() == 0 || pos.getX() == SIZE - 1 || pos.getZ() == 0 || pos.getZ() == SIZE - 1;
				helper.setBlock(pos, wall ? Blocks.STONE : Blocks.WATER);
			}
			double afloat = distanceMoved(screecher, helper.absoluteVec(new Vec3(2, FLOOR + 3, 2)));
			helper.assertTrue(screecher.isInWater(), "it should be in the water");
			helper.assertTrue(onLand > 1 && afloat > 0.95 * onLand, "it moved " + afloat + " in water, " + onLand + " on land");
		});
	}

	private static double distanceMoved(ScreecherEntity screecher, Vec3 from) {
		float speed = (float) screecher.getAttributeValue(Attributes.MOVEMENT_SPEED);
		screecher.setNoAi(false);
		screecher.setPos(from);
		screecher.setDeltaMovement(Vec3.ZERO);
		screecher.setOnGround(true);
		for (int i = 0; i < 8; i++) {
			screecher.baseTick();
			screecher.setSpeed(speed);
			screecher.travel(new Vec3(0, 0, speed));
		}
		return screecher.position().subtract(from).horizontalDistance();
	}

	@GameTest(environment = NIGHT)
	public void hasItsAnimationControllers(GameTestHelper helper) {
		withScreecher(helper, (screecher, player) -> {
			var controllers = screecher.getAnimatableInstanceCache().getManagerForId(screecher.getId())
					.getAnimationControllers();
			helper.assertValueEqual(controllers.keySet().stream().sorted().toList(), List.of("action", "movement"),
					"animation controllers");
		});
	}

	/** Unloads and reloads a distant chunk with a screecher in it, and a cow to show that it was saved. */
	@GameTest(environment = NIGHT, maxTicks = 1200)
	public void notPersisted(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = joinPrey(helper);
		ChunkPos chunk = new ChunkPos(player.chunkPosition().x() + 100, player.chunkPosition().z());
		BlockPos spot = chunk.getMiddleBlockPosition(100);
		level.setChunkForced(chunk.x(), chunk.z(), true);
		Entity[] spawned = new Entity[2];
		UUID[] ids = new UUID[2];
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(spot), "the chunk should load"))
				.thenExecute(TestPlayers.step(() -> {
					level.setBlock(spot.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
					ScreecherEntity screecher = ModEntities.SCREECHER.create(level, EntitySpawnReason.EVENT);
					Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.EVENT);
					int i = 0;
					for (Mob entity : List.of(screecher, cow)) {
						entity.snapTo(Vec3.atBottomCenterOf(spot));
						entity.setNoAi(true);
						helper.assertTrue(level.addFreshEntity(entity), "it should spawn");
						spawned[i] = entity;
						ids[i++] = entity.getUUID();
					}
					screecher.beginVisit(player, Adaptations.none());
				}, player))
				.thenIdle(5)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(level.getEntity(ids[0]) == spawned[0], "it should be there before the chunk unloads");
					level.setChunkForced(chunk.x(), chunk.z(), false);
				}, player))
				.thenWaitUntil(() -> helper.assertTrue(spawned[1].isRemoved(), "the chunk should unload"))
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(spawned[0].isRemoved(), "it should go with its chunk");
					helper.assertTrue(ENDED.containsKey(spawned[0]), "its visit should be over");
					helper.assertFalse(((ScreecherEntity) spawned[0]).isDrivenOff(), "it was not driven off");
					level.setChunkForced(chunk.x(), chunk.z(), true);
				}, player))
				.thenWaitUntil(() -> helper.assertTrue(level.getEntity(ids[1]) != null, "the cow should be back"))
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(level.getEntity(ids[0]) == null && level.getEntities(ModEntities.SCREECHER,
							spawned[0].getBoundingBox().inflate(32), entity -> true).isEmpty(), "it should not be back");
					level.getEntity(ids[1]).discard();
					level.setChunkForced(chunk.x(), chunk.z(), false);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}
}
