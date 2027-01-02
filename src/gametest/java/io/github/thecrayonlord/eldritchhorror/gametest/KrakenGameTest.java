package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** Tests of the kraken, on a deep pool in the biome of an ocean. */
public class KrakenGameTest {
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig DEFAULTS = EldritchHorror.config();
	/** Deep enough for the kraken as it is unless told otherwise. */
	private static final int DEEP = 21;
	/** For a shallower pool, which is dug sooner. */
	private static final int POOL = 8;
	static final HorrorConfig C = StrangerScene.configWith("""
			{"krakenMinDepth": 6, "krakenTendonMin": 1, "krakenTendonMax": 2, "krakenGraceSeconds": 60,
			"krakenCrushSeconds": 12}""");
	private static final int GRACE = C.kraken().graceSeconds() * TICKS_PER_SECOND;
	/** Nearly as fast as a boat can be rowed. */
	private static final Vec3 ROWING = new Vec3(0.35, 0, 0);

	/* The course of it */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void crushesTheBoatOfARiderWhoDoesNothing(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			Map<BlockPos, BlockState> before = blocks(sea);
			KrakenAttack attack = sea.rise(DEFAULTS);
			int toTheRise = passUntil(sea, () -> !sea.tentacles().isEmpty());
			helper.assertTrue(Math.abs(toTheRise - DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND) <= 1,
					"they should rise at the end of the stirring, not after " + toTheRise + " ticks");
			helper.assertValueEqual(sea.tentacles().size(), DEFAULTS.kraken().tentacles(), "tentacles");
			for (KrakenTentacleEntity tentacle : sea.tentacles()) {
				double off = tentacle.position().subtract(boat.position()).horizontalDistance();
				helper.assertTrue(Math.abs(off - DEFAULTS.kraken().ringRadius()) < 0.01, "one rose at " + off + " blocks");
			}
			// Each takes hold at the same time, and all of them count towards the crush.
			int grip = (DEFAULTS.kraken().riseSeconds() + DEFAULTS.kraken().gripSeconds()) * TICKS_PER_SECOND;
			int crush = DEFAULTS.kraken().crushSeconds() * TICKS_PER_SECOND / DEFAULTS.kraken().tentacles();
			int toTheEnd = passUntil(sea, boat::isRemoved);
			helper.assertTrue(Math.abs(toTheEnd - grip - crush) <= 2, "the boat broke after " + toTheEnd + " ticks");

			assertAfloat(sea, sea.player);
			helper.assertValueEqual(attack.state().phase(), Phase.ENDED, "phase");
			helper.assertValueEqual(items(sea, Items.OAK_BOAT), 0, "boats dropped");
			helper.assertValueEqual(sea.factorsSentTo(sea.player), List.of((float) DEFAULTS.kraken().slowFactor(), 0F, 1F),
					"what the client was told");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), DEFAULTS.kraken().graceSeconds() * TICKS_PER_SECOND - 1,
					"grace");
			sea.assertNothingLeft("after the crushing");
			helper.assertTrue(blocks(sea).equals(before), "no block should change");
		});
	}

	static int passUntil(KrakenScene sea, BooleanSupplier condition) {
		for (int i = 0; i < 60 * TICKS_PER_SECOND; i++) {
			if (condition.getAsBoolean()) {
				return i;
			}
			sea.tick();
		}
		throw sea.helper.assertionException("it never came to that");
	}

	private static Map<BlockPos, BlockState> blocks(KrakenScene sea) {
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		BlockPos.betweenClosed(sea.at(-10, SURFACE - DEEP, -10), sea.at(10, 6, 10))
				.forEach(pos -> blocks.put(pos.immutable(), sea.level.getBlockState(pos)));
		return blocks;
	}

	private static void assertAfloat(KrakenScene sea, ServerPlayer player) {
		sea.helper.assertFalse(player.isPassenger(), "they should be out of the boat");
		sea.helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health");
		double y = player.getY() - sea.scene.start.y;
		sea.helper.assertTrue(y > SURFACE + 0.85 && y < 1, "they should be at the surface, not at " + y);
	}

	static int items(KrakenScene sea, Item item) {
		return sea.entities(ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item))
				.mapToInt(ItemStack::getCount).sum();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsShadowPassesUnderTheBoat(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(DEFAULTS);
			double nearest = Double.MAX_VALUE;
			double first = 0;
			double farthestBeyond = 0;
			Vec3 way = Vec3.directionFromRotation(0, boat.getYRot());
			for (int i = 0; i < DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND - 1; i++) {
				sea.tick();
				helper.assertValueEqual(sea.shadows().size(), 1, "shadows");
				KrakenShadowEntity shadow = sea.shadows().getFirst();
				Vec3 off = shadow.position().subtract(boat.position());
				if (i < DEFAULTS.kraken().stirSeconds() * TICKS_PER_SECOND / 2) {
					helper.assertTrue(Math.abs(off.y + DEFAULTS.kraken().shadowDepth()) < 0.5, "it was " + -off.y + " below");
				}
				nearest = Math.min(nearest, off.horizontalDistance());
				first = i == 0 ? off.horizontalDistance() : first;
				farthestBeyond = Math.max(farthestBeyond, off.dot(way));
			}
			helper.assertTrue(nearest < 0.5, "it should pass right under, not " + nearest + " off");
			helper.assertTrue(first > 5 && farthestBeyond > 5,
					"from one side to the other, not from " + first + " to " + farthestBeyond);
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles before the time");
			sea.pass(2);
			helper.assertValueEqual(sea.tentacles().size(), DEFAULTS.kraken().tentacles(), "tentacles that rise");
			assertCrownUnder(sea, boat.position());
			double deep = boat.getY() - sea.shadows().getFirst().getY();
			helper.assertTrue(Math.abs(deep - DEFAULTS.kraken().beakDepth()) < 1, "its beak is " + deep + " below the boat");
			sea.tentacles().forEach(tentacle -> helper.assertTrue(
					tentacle.crown(1).equals(sea.shadows().getFirst().position()), "they should grow from its crown"));
		});
	}

	/** That the end of it that its arms grow from is below its prey, or above it, and not the middle of its body. */
	static void assertCrownUnder(KrakenScene sea, Vec3 prey) {
		KrakenShadowEntity body = sea.shadows().getFirst();
		double off = body.position().subtract(prey).horizontalDistance();
		sea.helper.assertTrue(off < 1, "its beak is " + off + " from right below them");
		Vec3 mantle = body.position().add(Vec3.directionFromRotation(0, body.getYRot()).scale(KrakenBody.LENGTH));
		sea.helper.assertTrue(mantle.subtract(prey).horizontalDistance() > KrakenBody.LENGTH - 1, "its mantle should lie away from them");
		sea.helper.assertTrue(body.reaches() != KrakenShadowEntity.Crown.SWIMMING, "its crown should be turned to them");
	}

	/** It shows its front first, and comes about slowly when it goes back to lie under the boat. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsShadowSwimsForwardsAndDoesNotSpin(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			boat.setYRot(90);
			sea.rise(DEFAULTS);
			sea.tick();
			KrakenShadowEntity shadow = sea.shadows().getFirst();
			helper.assertTrue(Math.abs(Mth.wrapDegrees(shadow.getYRot() - 90)) < 5, "it faced " + shadow.getYRot());
			float before = shadow.getYRot();
			while (sea.tentacles().isEmpty() || sea.tentacles().getFirst().state() == KrakenTentacleEntity.State.RISING) {
				sea.tick();
				float turned = Math.abs(Mth.wrapDegrees(shadow.getYRot() - before));
				helper.assertTrue(turned < 5, "it turned " + turned + " degrees in a tick");
				before = shadow.getYRot();
			}
		});
	}

	/** It swims back once it has passed, and comes to rest in line with its way, whichever way the boat points. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsShadowComesToRestInLineWithItsWay(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			boat.setYRot(90);
			sea.rise(DEFAULTS);
			sea.tick();
			KrakenShadowEntity shadow = sea.shadows().getFirst();
			Vec3 before = shadow.position();
			for (int i = 0; i < (DEFAULTS.kraken().stirSeconds() + DEFAULTS.kraken().riseSeconds() + DEFAULTS.kraken().gripSeconds())
					* TICKS_PER_SECOND; i++) {
				sea.tick();
				Vec3 moved = shadow.position().subtract(before).multiply(1, 0, 1);
				double backwards = -moved.dot(Vec3.directionFromRotation(0, shadow.getYRot()));
				helper.assertTrue(backwards < 0.1, "it slid " + backwards + " backwards in a tick");
				before = shadow.position();
			}
			double off = shadow.position().subtract(boat.position()).horizontalDistance();
			helper.assertTrue(off < 0.5, "it should lie under the boat, not " + off + " from there");
			float askew = Math.abs(Mth.wrapDegrees(2 * (shadow.getYRot() - 90))) / 2;
			helper.assertTrue(askew < 2, "it came to rest " + askew + " degrees askew");
		});
	}

	/* What clients see and hear of it */

	/** Nothing of it is there or gone from one moment to the next. This says how clearly each part is drawn. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itsPartsFadeInAndOut(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			sea.rise(C);
			sea.tick();
			KrakenShadowEntity shadow = sea.shadows().getFirst();
			assertFades(sea, shadow, true, () -> shadow.clearness(1));
			sea.passUntil(C.kraken().stirSeconds() + 1, () -> !sea.tentacles().isEmpty());
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			assertFades(sea, tentacle, true, () -> tentacle.clearness(1));
			KrakenTentacleEntity cut = sea.tentacles().getLast();
			cut(sea, cut);
			assertFades(sea, cut, false, () -> cut.clearness(1));
			KrakenShadowEntity last = sea.shadows().getFirst();
			KrakenDirector.end(sea.attack());
			assertFades(sea, last, false, () -> last.clearness(1));
			helper.assertTrue(tentacle.isRemoved() && tentacle.clearness(1) == 0, "the tentacle should fade as well");
		});
	}

	private static void assertFades(KrakenScene sea, Entity part, boolean in, Supplier<Float> clearness) {
		float before = clearness.get();
		sea.helper.assertTrue(in ? before < 0.3 : before == 1, "it began at " + before);
		for (int i = 0; i < 60 && (in ? before < 1 : !part.isRemoved()); i++) {
			sea.tick();
			float now = clearness.get();
			sea.helper.assertTrue(Math.abs(now - before) < 0.3, "it went from " + before + " to " + now + " in a tick");
			before = now;
		}
		sea.helper.assertValueEqual(before, in ? 1F : 0F, "how clearly it is seen at last");
	}

	/** Its riders are in the water where the boat was then, and are not to be taken for swimmers whom it holds. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void tentaclesDoNotTurnToTheRidersOfACrushedBoat(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			List<KrakenTentacleEntity> all = sea.tentacles();
			helper.assertTrue(sea.passUntil(60, () -> all.getFirst().closing(1) == 1), "they should close on the boat");
			List<Vec3> before = all.stream().map(KrakenTentacleEntity::toBoat).toList();
			helper.assertTrue(sea.passUntil(60, boat::isRemoved), "it should be crushed");
			helper.assertFalse(sea.player.isPassenger(), "they should be in the water");
			for (int i = 0; i < 10; i++) {
				for (int at = 0; at < all.size(); at++) {
					KrakenTentacleEntity tentacle = all.get(at);
					helper.assertTrue(tentacle.swimmer(1) == null && tentacle.towardsSwimmer(1) == 0, "it should be for no swimmer");
					helper.assertTrue(tentacle.toBoat().closerThan(before.get(at), 0.1), "it should let go where the boat was");
				}
				sea.tick();
			}
		});
	}

	/** All that a client knows of a tentacle is what is sent of its data. What it is seen to do follows from that. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void clientsSeeWhatATentacleDoes(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			assertSeen(sea, tentacle, boat, KrakenTentacleEntity.State.RISING, "rise");
			sea.pass(C.kraken().riseSeconds() * TICKS_PER_SECOND + 2);
			assertSeen(sea, tentacle, boat, KrakenTentacleEntity.State.SWAYING, "sway");
			sea.pass(C.kraken().gripSeconds() * TICKS_PER_SECOND + 2);
			assertSeen(sea, tentacle, boat, KrakenTentacleEntity.State.GRIPPING, "grip");
			KrakenDirector.end(sea.attack());
			sea.tick();
			assertSeen(sea, tentacle, boat, KrakenTentacleEntity.State.SINKING, "sink");
		});
	}

	/** One that is cut thrashes before it is gone, and does not go as one that lets go by itself does. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aCutTentacleIsSeenToThrash(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass((C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND + 20);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			helper.assertValueEqual(tentacle.closing(1), 1F, "how far it has closed on the boat");
			cut(sea, tentacle);
			assertSeen(sea, tentacle, boat, tentacle.state(), "cut");
			sea.pass(3);
			helper.assertValueEqual(tentacle.closing(1), 0F, "how far it still holds the boat");
			sea.pass(KrakenTentacleEntity.CUT_TICKS - 4);
			helper.assertFalse(tentacle.isRemoved(), "it should still be there to be seen");
			sea.pass(1);
			helper.assertTrue(tentacle.isRemoved(), "it should be gone");
		});
	}

	private static void assertSeen(KrakenScene sea, KrakenTentacleEntity tentacle, AbstractBoat boat,
			KrakenTentacleEntity.State state, String animation) {
		KrakenTentacleEntity seen = ModEntities.KRAKEN_TENTACLE.create(sea.level, EntitySpawnReason.EVENT);
		seen.setPos(tentacle.position());
		seen.getEntityData().assignValues(tentacle.getEntityData().getNonDefaultValues());
		sea.helper.assertValueEqual(seen.state(), state, "state");
		sea.helper.assertValueEqual(seen.animation().getAnimationStages().getFirst().animationName(), animation, "animation");
		sea.helper.assertTrue(seen.boatPosition().closerThan(boat.position(), 0.1), "it should know where the boat is");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itIsHeard(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.tick();
			cut(sea, sea.tentacles().getFirst());
			helper.assertTrue(sea.passUntil(60, boat::isRemoved), "the boat should be crushed");
			sea.tick();
			List<SoundEvent> heard = sea.soundsSentTo(sea.player);
			for (Holder<SoundEvent> sound : List.of(ModSounds.KRAKEN_RUMBLE, ModSounds.KRAKEN_RISE, ModSounds.KRAKEN_HURT,
					ModSounds.KRAKEN_CRUSH)) {
				helper.assertTrue(heard.contains(sound.value()), sound.getRegisteredName() + " should be heard");
			}
		});
	}

	/* Holding the boat */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void stirringSlowsABoatWhateverItsClientSays(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			Vec3 start = boat.position();
			sea.row(sea.player, ROWING, false, 0);
			int ticks = 3 * TICKS_PER_SECOND;
			sea.pass(ticks);
			double free = boat.position().subtract(start).horizontalDistance();
			helper.assertTrue(free > ROWING.x * ticks - 1, "nothing should hinder it yet, and it came " + free);

			boat.setPos(start);
			sea.rise(C);
			sea.pass(ticks);
			double slowed = boat.position().subtract(start).horizontalDistance();
			helper.assertValueEqual(sea.attack().state().phase(), Phase.STIRRING, "phase");
			helper.assertTrue(slowed > 1 && slowed < 0.85 * free, "it came " + slowed + " blocks, and before " + free);
		});
	}

	/** Neither while it is slowed nor when the tentacles take hold is it ever put back, even on a slow connection. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBoatThatSlowsAsToldIsNeverPutBack(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			double start = boat.getX();
			KrakenScene.Rower rower = sea.row(sea.player, ROWING, true, 5);
			sea.pass(10);
			sea.riseToTheSurface(C);
			double slowed = boat.getX() - start;
			helper.assertTrue(slowed > 15, "it should be rowed on, not stay at " + slowed);
			Vec3 centre = boat.position();
			helper.assertTrue(sea.passUntil(10, boat::isRemoved), "it should be crushed");
			helper.assertValueEqual(rower.corrections, 0, "times it was put back");
			helper.assertTrue(boat.position().subtract(centre).horizontalDistance() < 2, "it should be held");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void rowingOnFromTheRiseDoesNotHelp(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			Vec3 centre = boat.position();
			sea.row(sea.player, ROWING, false, 0);
			double farthest = 0;
			for (int i = 0; i < 20 * TICKS_PER_SECOND && !boat.isRemoved(); i++) {
				sea.tick();
				farthest = Math.max(farthest, boat.position().subtract(centre).horizontalDistance());
			}
			helper.assertTrue(boat.isRemoved(), "it should be crushed");
			helper.assertTrue(farthest < 3, "it should be held, but came " + farthest + " blocks");
			assertAfloat(sea, sea.player);
		});
	}

	/** The game lets a client move its boat by up to 10 blocks a tick, which is out of reach of every tentacle. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void jumpingToAndFroDoesNotHelp(GameTestHelper helper) {
		KrakenScene.run(helper, 12, 12, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			Vec3 centre = boat.position();
			// Between two of the tentacles, which takes the boat farthest from them all.
			Vec3 between = sea.tentacles().getFirst().position().subtract(centre).multiply(1, 0, 1).normalize()
					.yRot((float) Math.PI / C.kraken().tentacles());
			sea.jumpToAndFro(sea.player, between.scale(9.9));
			int ticks = passUntil(sea, sea::isOver);
			helper.assertTrue(boat.isRemoved(), "it should be crushed, and not get away after " + ticks + " ticks");
			assertCrushedInTime(sea, ticks);
		});
	}

	/** That it took no longer than with a rider who does nothing. */
	private static void assertCrushedInTime(KrakenScene sea, int ticks) {
		int passive = (C.kraken().riseSeconds() + C.kraken().gripSeconds()) * TICKS_PER_SECOND
				+ C.kraken().crushSeconds() * TICKS_PER_SECOND / C.kraken().tentacles();
		sea.helper.assertTrue(Math.abs(ticks - passive) <= 2, "the boat broke after " + ticks + " ticks");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void jumpingToTheShallowsDoesNotHelp(GameTestHelper helper) {
		jumpWhileItStirs(helper, new Vec3(9.9, 0, 0));
	}

	/** Above the water there is none below the boat, as in the shallows. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void jumpingUpDoesNotHelp(GameTestHelper helper) {
		jumpWhileItStirs(helper, new Vec3(0, 5, 0));
	}

	private static void jumpWhileItStirs(GameTestHelper helper, Vec3 jump) {
		KrakenScene.run(helper, 20, POOL, sea -> {
			sea.fill(7, SURFACE - POOL + 1, -8, 20, SURFACE - 3, 8, Blocks.STONE);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			sea.jumpToAndFro(sea.player, jump);
			sea.pass(C.kraken().stirSeconds() * TICKS_PER_SECOND - 1);
			helper.assertFalse(sea.isOver(), "it should not take the boat to be in the shallows");
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "and the boat should be crushed");
		});
	}

	/** The game does not look at how far the client of a world's own host moves a boat. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noJumpIsTooLongToBeUndone(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			for (int i = 0; i < C.kraken().stirSeconds() * TICKS_PER_SECOND - 1; i++) {
				boat.setPos(boat.position().add(40, 0, 0));
				sea.tick();
			}
			helper.assertFalse(sea.isOver(), "it should not get away while it stirs");
			sea.tick();
			for (int i = 0; i < 20 * TICKS_PER_SECOND && !sea.isOver(); i++) {
				boat.setPos(boat.position().add(40, 0, 0));
				sea.tick();
			}
			helper.assertTrue(boat.isRemoved(), "it should be crushed");
			assertAfloat(sea, sea.player);
		});
	}

	/** One who jumps ahead with the boat and gets out of it within the same tick leaves it to the server to move. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void jumpingAheadAndOutDoesNotHelp(GameTestHelper helper) {
		KrakenScene.run(helper, 20, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			sea.pass(20);
			Vec3 before = boat.position();
			boat.setPos(before.add(15, 0, 0));
			sea.player.stopRiding();
			KrakenDirector.tickAttacks(sea.level);
			double moved = boat.position().subtract(before).horizontalDistance();
			helper.assertTrue(moved < 0.55 * C.kraken().slowFactor() + 0.01, "the boat should not get far, and it came " + moved);
		});
	}

	/* Teleports by an operator, which are not undone */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenItsRiderIsTeleported(GameTestHelper helper) {
		lostRider(helper, (sea, boat) -> {
			Vec3 to = sea.scene.start.add(0, 0, 40);
			sea.command("tp %s %s %s %s".formatted(sea.player.getGameProfile().name(), to.x, to.y, to.z));
			helper.assertTrue(sea.player.position().closerThan(to, 0.1), "they should be there");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenItsBoatIsTeleported(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			for (int distance : new int[] {5, 40}) {
				AbstractBoat boat = sea.boatWithPlayer();
				sea.riseToTheSurface(C);
				sea.pass(10);
				Vec3 to = sea.scene.start.add(0, 0, distance);
				sea.command("tp %s %s %s %s".formatted(boat.getUUID(), to.x, to.y, to.z));
				sea.tick();
				helper.assertTrue(sea.isOver(), "it should be over");
				helper.assertTrue(boat.position().subtract(to).horizontalDistance() < 0.1, "the boat should stay there");
				helper.assertTrue(sea.player.getVehicle() == boat, "with the player in it");
				helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what the client was told last");
				assertGraceBegan(sea, sea.player);
				sea.assertNothingLeft("with the boat elsewhere");
				boat.discard();
			}
		});
	}

	/** As settings may have it that the boat is not slowed at all. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void saysNothingToTheClientOfABoatThatIsNotHindered(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.rise(StrangerScene.configWith("""
					{"krakenMinDepth": 6, "krakenSlowFactor": 1.0}"""));
			sea.pass(10);
			helper.assertValueEqual(sea.factorsSentTo(sea.player), List.of(), "what the client was told");
		});
	}

	/** With nobody in it, the boat is moved by the server. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void crushesABoatThatItsRiderStepsOutOf(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass(10);
			sea.player.stopRiding();
			sea.tick();
			helper.assertFalse(sea.isOver(), "it goes for the boat");
			Vec3 before = boat.position();
			boat.setDeltaMovement(0.5, 0, 0);
			sea.pass(10);
			helper.assertTrue(boat.position().subtract(before).horizontalDistance() < 0.2, "the boat should still be held");
			helper.assertTrue(sea.passUntil(10, boat::isRemoved), "it should be crushed");
			helper.assertValueEqual(sea.player.getHealth(), sea.player.getMaxHealth(), "health");
			helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what the client was told last");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("after the crushing");
		});
	}

	/* Getting free */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void shallowWaterEndsItWhileItStirs(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			sea.fill(9, SURFACE - POOL + 1, -8, 30, SURFACE - 3, 8, Blocks.STONE);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			KrakenScene.Rower rower = sea.row(sea.player, ROWING, true, 2);
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds(), sea::isOver), "it should be over once in the shallows");
			sea.stop(rower);
			assertGraceBegan(sea, sea.player);
			for (int i = 0; i < 10 * TICKS_PER_SECOND; i++) {
				sea.tick();
				helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles");
			}
			assertFree(sea, boat);
			sea.assertNothingLeft("in the shallows");
		});
	}

	static void assertGraceBegan(KrakenScene sea, ServerPlayer player) {
		int grace = KrakenDirector.graceLeft(player);
		sea.helper.assertTrue(grace > GRACE - 10 && grace <= GRACE, "grace should have begun, and is " + grace);
	}

	/** That the boat is whole, its rider was told so, and it goes as fast as it is rowed. */
	private static void assertFree(KrakenScene sea, AbstractBoat boat) {
		sea.helper.assertFalse(boat.isRemoved(), "the boat should be whole");
		sea.helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what the client was told last");
		Vec3 before = boat.position();
		sea.row(sea.player, ROWING.scale(-1), false, 0);
		sea.pass(20);
		double moved = boat.position().subtract(before).horizontalDistance();
		sea.helper.assertTrue(moved > ROWING.x * 20 - 1, "the boat should be free, but moved " + moved);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void cuttingEveryTentacleFreesTheBoat(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass(3 * TICKS_PER_SECOND);
			List<KrakenTentacleEntity> all = sea.tentacles();
			cut(sea, all.getFirst());
			// Long enough for it to come back if it would.
			sea.pass(2 * TICKS_PER_SECOND);
			helper.assertValueEqual(sea.tentacles().size(), all.size() - 1, "tentacles with one cut");
			helper.assertFalse(sea.isOver(), "the others should hold on");
			all.stream().skip(1).forEach(tentacle -> cut(sea, tentacle));
			sea.tick();
			helper.assertTrue(sea.isOver(), "it should be over");
			int tendons = items(sea, ModItems.KRAKEN_TENDON);
			helper.assertTrue(tendons >= all.size() * C.kraken().tendonMin() && tendons <= all.size() * C.kraken().tendonMax(),
					tendons + " tendons were dropped");
			assertGraceBegan(sea, sea.player);
			assertFree(sea, boat);
			sea.assertNothingLeft("with all cut");
		});
	}

	static void cut(KrakenScene sea, KrakenTentacleEntity tentacle) {
		tentacle.hurtServer(sea.level, sea.player.damageSources().playerAttack(sea.player), 100);
		sea.helper.assertFalse(tentacle.isAlive(), "it should be cut");
	}

	/** No tentacle can rise near the boat, and it stays nearer than the distance at which it is away at once. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void losesABoatThatItCannotReachForLongEnough(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			leaveNoWater(sea, boat);
			sea.pass(C.kraken().loseSeconds() * TICKS_PER_SECOND - 5);
			helper.assertFalse(sea.isOver(), "it should not give up sooner");
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles with no water to rise in");
			sea.pass(10);
			helper.assertTrue(sea.isOver(), "it should give up");
			helper.assertFalse(boat.isRemoved(), "the boat should be whole");
			assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("once it lost the boat");
		});
	}

	/** Takes away the tentacles and all the water, so that none can rise again. The boat is left on dry land. */
	private static void leaveNoWater(KrakenScene sea, AbstractBoat boat) {
		sea.tentacles().forEach(Entity::discard);
		sea.fill(-8, SURFACE, -8, 8, SURFACE, 8, Blocks.STONE);
		boat.setPos(boat.getX(), sea.scene.start.y, boat.getZ());
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBoatFarEnoughOffIsAwayAtOnce(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			leaveNoWater(sea, boat);
			Vec3 centre = boat.position();
			sea.row(sea.player, ROWING, true, 0);
			int ticks = passUntil(sea, sea::isOver);
			double off = boat.position().subtract(centre).horizontalDistance();
			helper.assertTrue(Math.abs(off - C.kraken().escapeDistance()) < 1, "it was away after " + off + " blocks");
			helper.assertTrue(ticks < C.kraken().loseSeconds() * TICKS_PER_SECOND - 5, "not only when given up");
			sea.assertNothingLeft("far off");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void tentaclesRiseAgainRoundABoatThatTheyCannotReach(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.tentacles().forEach(tentacle -> tentacle.setPos(tentacle.position().add(20, 0, 0)));
			sea.tick();
			helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), (float) C.kraken().slowFactor(),
					"what the client was told with none in reach");
			helper.assertTrue(sea.passUntil(5, () -> sea.tentacles().size() == C.kraken().tentacles()
					&& sea.tentacles().stream().allMatch(tentacle -> tentacle.distanceTo(boat) < C.kraken().reach())),
					"they should come after it");
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "and crush it there");
		});
	}

	/** How long it takes one that lost the boat to come up again nearer is a rule, and not for its fading to change. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneOutOfReachRisesAgainAfterASecond(GameTestHelper helper) {
		KrakenScene.run(helper, 30, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass(5);
			KrakenTentacleEntity lost = sea.tentacles().getFirst();
			lost.setPos(lost.position().add(20, 0, 0));
			sea.tick();
			helper.assertValueEqual(lost.state(), KrakenTentacleEntity.State.SINKING, "what it does out of reach");
			int ticks = passUntil(sea, () -> sea.tentacles().size() == C.kraken().tentacles()
					&& sea.tentacles().stream().allMatch(tentacle -> tentacle.distanceTo(boat) < C.kraken().reach()));
			helper.assertValueEqual(ticks, TICKS_PER_SECOND, "ticks until it rose again");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void withNowhereToRiseItGivesUpAndMayComeAgain(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.fill(-8, SURFACE, -8, 8, SURFACE, 8, Blocks.STONE);
			sea.fill(-2, SURFACE, -2, 2, SURFACE, 2, Blocks.WATER);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			sea.pass(C.kraken().stirSeconds() * TICKS_PER_SECOND + 1);
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace");
			helper.assertFalse(boat.isRemoved(), "the boat should be whole");
			sea.assertNothingLeft("with nowhere to rise");
		});
	}

	/* Leaving it the unplanned way */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenItsRiderLogsOut(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			TestPlayers.leave(sea.player);
			sea.tick();
			sea.assertNothingLeft("with the rider gone");
			helper.assertValueEqual(sea.entities(AbstractBoat.class).size(), 0, "boats, as the game keeps it with the rider");
			ServerPlayer back = TestPlayers.join(helper, sea.player.getGameProfile());
			try {
				assertGraceBegan(sea, back);
			} finally {
				TestPlayers.leave(back);
			}
		});
	}

	/** Each is one way in which the last rider is lost to the boat, with the boat left behind. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenItsRiderDies(GameTestHelper helper) {
		lostRider(helper, (sea, boat) -> {
			sea.player.hurtServer(sea.level, sea.player.damageSources().genericKill(), Float.MAX_VALUE);
			helper.assertFalse(sea.player.isAlive(), "they should be dead");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenItsRiderGoesToAnotherDimension(GameTestHelper helper) {
		lostRider(helper, (sea, boat) -> {
			ServerLevel nether = sea.level.getServer().getLevel(Level.NETHER);
			sea.player.teleportTo(nether, 0.5, 100, 0.5, Set.of(), 0, 0, true);
			helper.assertTrue(sea.player.level() == nether, "they should be elsewhere");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenANightGauntCarriesItsRiderOff(GameTestHelper helper) {
		lostRider(helper, (sea, boat) -> {
			NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(sea.level, EntitySpawnReason.EVENT);
			gaunt.snapTo(sea.player.position().add(0, 3, 0));
			sea.level.addFreshEntity(gaunt);
			sea.player.startRiding(gaunt, true, true);
			helper.assertTrue(GauntDirector.isCarried(sea.player), "they should be carried");
		}, false);
	}

	private static void lostRider(GameTestHelper helper, BiConsumer<KrakenScene, AbstractBoat> lose) {
		lostRider(helper, lose, true);
	}

	/** @param grace whether they are then left alone for a while */
	private static void lostRider(GameTestHelper helper, BiConsumer<KrakenScene, AbstractBoat> lose, boolean grace) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass(10);
			lose.accept(sea, boat);
			sea.tick();
			helper.assertTrue(sea.isOver(), "it should be over");
			if (grace) {
				assertGraceBegan(sea, sea.player);
			} else {
				helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace");
			}
			helper.assertFalse(boat.isRemoved(), "the boat should be left");
			// By the end of this the dead are gone from it too.
			sea.assertNothingLeft("with the rider gone");
			Vec3 before = boat.position();
			boat.setDeltaMovement(0.3, 0, 0);
			for (int i = 0; i < 10; i++) {
				sea.level.tickNonPassenger(boat);
			}
			helper.assertTrue(boat.position().subtract(before).horizontalDistance() > 1, "and not be held");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheBoatIsBrokenByAnotherHand(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			boat.hurtServer(sea.level, sea.player.damageSources().playerAttack(sea.player), 100);
			helper.assertTrue(boat.isRemoved(), "the boat should break");
			sea.tick();
			assertGraceBegan(sea, sea.player);
			helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what the client was told last");
			sea.assertNothingLeft("with the boat broken");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void goesOnWhileOneRiderIsLeft(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			sea.board(other, boat);
			sea.riseToTheSurface(C);
			TestPlayers.leave(other);
			sea.pass(5);
			helper.assertFalse(sea.isOver(), "one rider is left");
			TestPlayers.leave(sea.player);
			sea.tick();
			sea.assertNothingLeft("with both gone");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void endsWhenTheGameTurnsPeaceful(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			inPeaceful(sea, () -> {
				sea.tick();
				helper.assertTrue(sea.isOver(), "it should be over");
				helper.assertFalse(KrakenDirector.rise(sea.player, C), "none should come");
			});
			assertFree(sea, boat);
			sea.assertNothingLeft("on Peaceful");
		});
	}

	static void inPeaceful(KrakenScene sea, Runnable body) {
		Difficulty before = sea.level.getDifficulty();
		try {
			sea.level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
			body.run();
		} finally {
			sea.level.getServer().setDifficulty(before, true);
		}
	}

	/** As if whatever ran the encounter were lost. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nothingOfItOutlivesItsEncounter(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.krakenTicks = false;
			sea.pass(3 * TICKS_PER_SECOND);
			helper.assertValueEqual(sea.tentacles().size(), 0, "tentacles");
			helper.assertValueEqual(sea.shadows().size(), 0, "shadows");
		});
	}

	/* Company and cargo */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sparesTheCargo(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			ChestBoat boat = sea.boat(EntityTypes.OAK_CHEST_BOAT, 0, 0);
			sea.board(sea.player, boat);
			boat.setItem(0, new ItemStack(Items.DIAMOND, 64));
			boat.setItem(26, new ItemStack(Items.BREAD, 3));
			Pig leashed = pig(sea, 2);
			leashed.setLeashedTo(boat, true);
			sea.riseToTheSurface(C);
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			// The player floats among it, and may have some of it already.
			helper.assertValueEqual(items(sea, Items.DIAMOND) + sea.player.getInventory().countItem(Items.DIAMOND), 64,
					"diamonds");
			helper.assertValueEqual(items(sea, Items.BREAD) + sea.player.getInventory().countItem(Items.BREAD), 3, "bread");
			helper.assertValueEqual(items(sea, Items.OAK_CHEST_BOAT), 0, "boats dropped");
			sea.entities(ItemEntity.class).forEach(item -> helper.assertTrue(
					item.getY() > sea.scene.start.y + SURFACE, "what it carried should be at the surface"));
			sea.pass(5);
			helper.assertFalse(leashed.isLeashed(), "the lead should be let go");
			helper.assertValueEqual(items(sea, Items.LEAD), 1, "leads dropped");
			assertWell(helper, leashed);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sparesAnAnimalInTheSecondSeat(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			Pig pig = pig(sea, 0);
			sea.board(pig, boat);
			sea.riseToTheSurface(C);
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			assertAfloat(sea, sea.player);
			helper.assertFalse(pig.isPassenger(), "it should be out of the boat");
			assertWell(helper, pig);
		});
	}

	private static Pig pig(KrakenScene sea, int z) {
		Pig pig = EntityTypes.PIG.create(sea.level, EntitySpawnReason.EVENT);
		pig.snapTo(sea.scene.start.add(0, SURFACE + 0.5, z));
		pig.setNoAi(true);
		sea.level.addFreshEntity(pig);
		return pig;
	}

	private static void assertWell(GameTestHelper helper, LivingEntity animal) {
		helper.assertTrue(animal.isAlive() && !animal.isRemoved(), "the animal should live");
		helper.assertValueEqual(animal.getHealth(), animal.getMaxHealth(), "its health");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneEncounterForTwoBoatsNearEachOther(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 5), 1);
			sea.board(sea.player, sea.boat(EntityTypes.OAK_BOAT, 0, -5));
			AbstractBoat second = sea.boat(EntityTypes.OAK_BOAT, 0, 5);
			sea.board(other, second);
			KrakenDirector.setTicksUntilNext(sea.player, 1);
			KrakenDirector.setTicksUntilNext(other, 1);
			sea.pass(3);
			helper.assertTrue(sea.attack().boat() != second, "the first to be due should have it");
			helper.assertValueEqual(sea.factorsSentTo(other), List.of(), "what the other was told");
			helper.assertFalse(KrakenDirector.rise(other, DEFAULTS), "another should not come so near");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(other), 1, "the time of the other should stand still");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void treatsAPassengerAsTheRider(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer passenger = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			sea.board(passenger, boat);
			ServerPlayer onLand = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			ServerPlayer farOff = sea.scene.join(sea.scene.start.add(0, 0, C.kraken().horrorDistance() + 12), 1);
			List<ServerPlayer> all = List.of(sea.player, passenger, onLand, farOff);
			all.forEach(player -> sanityLostInASecond(player));
			List<Double> before = all.stream().map(KrakenGameTest::sanityLostInASecond).toList();
			sea.riseToTheSurface(C);
			sea.pass((C.kraken().riseSeconds() + 1) * TICKS_PER_SECOND);
			List<Double> after = all.stream().map(KrakenGameTest::sanityLostInASecond).toList();
			for (int i = 0; i < 3; i++) {
				helper.assertTrue(after.get(i) > before.get(i), "the sight should wear on player " + i);
			}
			helper.assertTrue(after.get(3).equals(before.get(3)), "but not on the one too far off");
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			for (ServerPlayer player : List.of(sea.player, passenger)) {
				assertAfloat(sea, player);
				assertGraceBegan(sea, player);
				helper.assertValueEqual(sea.factorsSentTo(player), List.of(0.4F, 0F, 1F), "what their client was told");
			}
			helper.assertValueEqual(KrakenDirector.graceLeft(onLand), 0, "grace of one who was not aboard");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sparesOnlyThoseWhoWereThereWhenItRoseOrEnded(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer briefly = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			ServerPlayer late = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			sea.board(briefly, boat);
			sea.rise(C);
			sea.pass(20);
			briefly.stopRiding();
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds(), () -> !sea.tentacles().isEmpty()), "tentacles should rise");
			sea.player.stopRiding();
			sea.tick();
			sea.board(late, boat);
			helper.assertTrue(sea.passUntil(20, boat::isRemoved), "the boat should be crushed");
			helper.assertValueEqual(KrakenDirector.graceLeft(briefly), 0, "grace of one who left before the rise");
			assertGraceBegan(sea, sea.player);
			assertGraceBegan(sea, late);
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void sparesThoseWhoseBoatBreaksWhileItStirs(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.rise(C);
			sea.pass(20);
			boat.kill(sea.level);
			sea.tick();
			helper.assertTrue(sea.isOver(), "it should be over");
			assertGraceBegan(sea, sea.player);
		});
	}

	static double sanityLostInASecond(ServerPlayer player) {
		PlayerHorror.set(player, PlayerHorror.get(player).withSanity(DEFAULTS.sanity().sanityMax()));
		SanityTicker.tick(player);
		return DEFAULTS.sanity().sanityMax() - PlayerHorror.get(player).sanity();
	}

	/* What they are */

	/** The settings with the widest ring that they allow. */
	private static final HorrorConfig WIDEST = StrangerScene.configWith("{\"krakenRingRadius\": 4.25}");

	/**
	 * From every seat of everything of the kind, whichever way it points and wherever in the ring the tentacle is.
	 * The farthest is the one behind the back seat when that lies along an axis, as boxes do not turn.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void everyTentacleIsWithinReachOfEverySeat(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			ServerPlayer second = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			KrakenTentacleEntity tentacle = ModEntities.KRAKEN_TENTACLE.create(sea.level, EntitySpawnReason.EVENT);
			double surface = sea.scene.start.y + SURFACE + 8.0 / 9;
			int kinds = 0;
			double farthest = 0;
			for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
				if (!(type.create(sea.level, EntitySpawnReason.EVENT) instanceof AbstractBoat)) {
					continue;
				}
				kinds++;
				@SuppressWarnings("unchecked")
				AbstractBoat boat = sea.boat((EntityType<? extends AbstractBoat>) type, 0, 0);
				for (List<ServerPlayer> crew : List.of(List.of(sea.player), List.of(sea.player, second))) {
					crew.forEach(player -> player.startRiding(boat, true, true));
					for (int heading = 0; heading < 360; heading += 15) {
						boat.setYRot(heading);
						for (ServerPlayer striker : crew) {
							if (striker.getVehicle() == boat) {
								boat.positionRider(striker);
								farthest = Math.max(farthest, farthestInTheRing(boat, tentacle, surface, striker));
							}
						}
					}
				}
				boat.ejectPassengers();
				boat.discard();
			}
			helper.assertTrue(kinds >= 20, "there should be more than " + kinds + " kinds of boat and raft");
			helper.assertValueEqual(WIDEST.kraken().ringRadius(), 4.25, "how wide the ring is");
			helper.assertTrue(farthest < sea.player.entityInteractionRange(), "one is " + farthest + " off");
		});
	}

	/**
	 * A boat runs on a little until its client hears that it is held. Here it does so straight away from a tentacle, by
	 * as much as it may with a slow connection.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theRingStandsWhereTheBoatIsHeld(GameTestHelper helper) {
		theRingStandsWhereTheBoatIsHeld(helper, 0.7);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theRingStandsWhereTheBoatIsHeldOnASlowConnection(GameTestHelper helper) {
		theRingStandsWhereTheBoatIsHeld(helper, 1.9);
	}

	private static void theRingStandsWhereTheBoatIsHeld(GameTestHelper helper, double drift) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer second = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			sea.board(second, boat);
			sea.riseToTheSurface(C);
			Vec3 away = boat.position().subtract(sea.tentacles().getFirst().position()).multiply(1, 0, 1).normalize();
			for (int i = 0; i < 5; i++) {
				boat.setPos(boat.position().add(away.scale(drift / 5)));
				sea.tick();
			}
			sea.pass(20);
			helper.assertValueEqual(sea.tentacles().size(), C.kraken().tentacles(), "tentacles");
			for (KrakenTentacleEntity tentacle : sea.tentacles()) {
				double off = tentacle.position().subtract(boat.position()).horizontalDistance();
				helper.assertTrue(Math.abs(off - C.kraken().ringRadius()) < 0.01, "one is " + off + " from the boat");
				for (ServerPlayer striker : List.of(sea.player, second)) {
					double reach = Math.sqrt(tentacle.getBoundingBox().inflate(tentacle.getPickRadius())
							.distanceToSqr(striker.getEyePosition()));
					helper.assertTrue(reach > 0 && reach < striker.entityInteractionRange(), "one is " + reach + " off");
				}
			}
		});
	}

	/** One that the drift of the boat would carry into the shore stays in the water. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noTentacleDriftsIntoTheShore(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			Vec3 way = tentacle.position().subtract(boat.position()).multiply(1, 0, 1).normalize();
			BlockPos shore = BlockPos.containing(tentacle.position().add(way.scale(1.5))
					.subtract(sea.scene.start).add(0.5, 0, 0.5));
			sea.fill(shore.getX(), SURFACE - 2, shore.getZ(), shore.getX(), SURFACE + 1, shore.getZ(), Blocks.STONE);
			for (int i = 0; i < 5; i++) {
				boat.setPos(boat.position().add(way.scale(0.35)));
				sea.tick();
				Vec3 at = tentacle.position();
				helper.assertTrue(sea.level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z)).is(Blocks.WATER),
						"it should stay in the water");
			}
		});
	}

	/** How far off the tentacle is, at the worst place in the ring, for a client that points at it. */
	private static double farthestInTheRing(AbstractBoat boat, KrakenTentacleEntity tentacle, double surface,
			ServerPlayer striker) {
		double farthest = 0;
		for (int angle = 0; angle < 360; angle += 5) {
			double turn = Math.toRadians(angle);
			tentacle.setPos(boat.getX() + Math.cos(turn) * WIDEST.kraken().ringRadius(), surface,
					boat.getZ() + Math.sin(turn) * WIDEST.kraken().ringRadius());
			farthest = Math.max(farthest, Math.sqrt(tentacle.getBoundingBox().inflate(tentacle.getPickRadius())
					.distanceToSqr(striker.getEyePosition())));
		}
		return farthest;
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aBlowTellsButDoesNotMoveATentacle(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			sea.pass(20);
			sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
			helper.assertValueEqual(sea.tentacles().size(), C.kraken().tentacles(), "tentacles");
			for (KrakenTentacleEntity tentacle : sea.tentacles()) {
				float health = tentacle.getHealth();
				Vec3 place = tentacle.position();
				sea.player.attack(tentacle);
				helper.assertTrue(tentacle.getHealth() < health, "a blow should tell");
				sea.pass(1);
				helper.assertTrue(tentacle.position().equals(place), "but not move it");
			}
		});
	}

	/**
	 * With the settings as they are, and blows as fast as they come at full strength. It should be close for one who
	 * is four seconds late, and too late after five.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anIronSwordJustFreesTheBoat(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (int late = 1; late <= 4; late++) {
				KrakenAttack attack = fight(sea, Items.IRON_SWORD, late);
				helper.assertTrue(attack.state().end() == End.ALL_CUT, late + " seconds late should do");
				// By the end there is only the last to grip the boat.
				double left = DEFAULTS.kraken().crushSeconds() - attack.state().crush();
				helper.assertTrue(late < 4 ? left > 3 : left > 0.5 && left < 2,
						left + " seconds were left when " + late + " late");
			}
			helper.assertTrue(fight(sea, Items.IRON_SWORD, 5).state().end() == End.CRUSHED, "five seconds is too late");
			helper.assertTrue(fight(sea, Items.DIAMOND_SWORD, 4).state().end() == End.ALL_CUT, "a diamond one does too");
			helper.assertTrue(fight(sea, Items.AIR, 0).state().end() == End.CRUSHED, "bare hands never do");
		});
	}

	/** Has the player strike one tentacle after the other, from so many seconds after the rise until it is over. */
	private static KrakenAttack fight(KrakenScene sea, Item weapon, int secondsLate) {
		AbstractBoat boat = sea.boatWithPlayer();
		sea.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
		KrakenAttack attack = sea.riseToTheSurface(DEFAULTS);
		sea.pass(secondsLate * TICKS_PER_SECOND);
		passUntil(sea, () -> {
			sea.tentacles().stream().filter(KrakenTentacleEntity::isPickable).findFirst()
					.filter(tentacle -> sea.player.getAttackStrengthScale(0) >= 1)
					.ifPresent(tentacle -> sea.player.attack(tentacle));
			return sea.isOver();
		});
		sea.assertNothingLeft("after the fight");
		boat.discard();
		return attack;
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void onlyPlayersHurtATentacle(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.riseToTheSurface(C);
			KrakenTentacleEntity tentacle = sea.tentacles().getFirst();
			helper.assertValueEqual((double) tentacle.getHealth(), C.kraken().tentacleHealth(), "health");
			var sources = sea.level.damageSources();
			for (var source : List.of(sources.fall(), sources.drown(), sources.inWall(), sources.lightningBolt(),
					sources.explosion(null, null), sources.mobAttack(pig(sea, 3)))) {
				helper.assertFalse(tentacle.hurtServer(sea.level, source, 5), "it should not be hurt by " + source);
			}
			Arrow arrow = new Arrow(sea.level, sea.player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
			helper.assertTrue(tentacle.canBeHitByProjectile(), "arrows should hit it");
			helper.assertTrue(tentacle.hurtServer(sea.level, sources.arrow(arrow, sea.player), 5),
					"a player's arrow should tell");
			helper.assertValueEqual((double) tentacle.getHealth(), C.kraken().tentacleHealth() - 5, "health after the arrow");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nothingCanBeDoneWithItsPartsButCutting(GameTestHelper helper) {
		KrakenScene.run(helper, POOL, sea -> {
			sea.boatWithPlayer();
			sea.rise(C);
			sea.pass(20);
			KrakenShadowEntity shadow = sea.shadows().getFirst();
			assertOutOfReach(sea, shadow);
			helper.assertFalse(shadow.isPickable() || shadow.isAttackable() || shadow.canBeHitByProjectile(),
					"nothing should aim at the shadow");
			sea.player.attack(shadow);
			helper.assertFalse(shadow.hurtServer(sea.level, sea.player.damageSources().playerAttack(sea.player), 100),
					"a hit on the shadow should do nothing");
			sea.tick();
			helper.assertFalse(shadow.isRemoved(), "the shadow should still be there");

			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds(), () -> !sea.tentacles().isEmpty()), "tentacles should rise");
			assertOutOfReach(sea, sea.tentacles().getFirst());
		});
	}

	private static void assertOutOfReach(KrakenScene sea, Entity part) {
		GameTestHelper helper = sea.helper;
		helper.assertFalse(part.save(TagValueOutput.createWithContext(ProblemReporter.DISCARDING, sea.level.registryAccess())),
				"it should not be saved");
		Pig pig = pig(sea, 3);
		helper.assertFalse(pig.startRiding(part) || pig.startRiding(part, true, true), "it should not be ridden");
		pig.setLeashedTo(sea.player, true);
		ServerPlayer player = sea.player;
		ItemStack named = new ItemStack(Items.NAME_TAG);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Inky"));
		for (ItemStack held : List.of(ItemStack.EMPTY, new ItemStack(Items.LEAD), named)) {
			player.setItemInHand(InteractionHand.MAIN_HAND, held.copy());
			player.setShiftKeyDown(true);
			player.interactOn(part, InteractionHand.MAIN_HAND, part.position());
			player.setShiftKeyDown(false);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.assertTrue(pig.getLeashHolder() == player, "no lead should be tied to it");
		helper.assertFalse(part.hasCustomName(), "it should not be named");
		helper.assertFalse(part.isPushable(), "it should not be pushed");
		Vec3 before = part.position();
		part.push(1, 1, 1);
		part.push(pig);
		sea.tick();
		helper.assertTrue(part.position().subtract(before).horizontalDistance() < 1 && Math.abs(part.getY() - before.y) < 0.2,
				"it should not be pushed");
		pig.discard();
	}

	/* When it comes */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesOnlyToABoatOnDeepOcean(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer player = sea.player;
			TestPlayers.moveTo(player, sea.scene.start.add(0, SURFACE, 0));
			assertRuns(sea, false, "for a swimmer");
			AbstractBoat boat = sea.boatWithPlayer();
			assertRuns(sea, true, "in a boat");

			sea.setBiome(Biomes.RIVER);
			assertRuns(sea, false, "on a river");
			helper.assertFalse(KrakenDirector.rise(player), "nor should it be called up in one");
			sea.setBiome(Biomes.DEEP_OCEAN);
			sea.fill(-1, SURFACE - DEFAULTS.kraken().minDepth(), -1, 1, SURFACE - DEFAULTS.kraken().minDepth(), 1, Blocks.STONE);
			assertRuns(sea, false, "over a shallow");
			sea.fill(-1, SURFACE - DEFAULTS.kraken().minDepth(), -1, 1, SURFACE - DEFAULTS.kraken().minDepth(), 1, Blocks.WATER);
			player.setGameMode(GameType.CREATIVE);
			assertRuns(sea, false, "in creative");
			player.setGameMode(GameType.SURVIVAL);
			inPeaceful(sea, () -> assertRuns(sea, false, "on Peaceful"));
			assertRuns(sea, true, "with all in order again");

			KrakenDirector.setTicksUntilNext(player, 1);
			sea.tick();
			helper.assertTrue(sea.attack().boat() == boat, "one should come for the boat");
			int next = KrakenDirector.ticksUntilNext(player);
			helper.assertTrue(next >= DEFAULTS.kraken().minSeconds() * TICKS_PER_SECOND
					&& next <= DEFAULTS.kraken().maxSeconds() * TICKS_PER_SECOND, "and the next be drawn, not " + next);
			assertStands(sea, "during it");
			helper.assertTrue(KrakenDirector.end(player), "it should be ended");
			assertStands(sea, "in the grace after it");
		});
	}

	private static void assertRuns(KrakenScene sea, boolean runs, String when) {
		KrakenDirector.setTicksUntilNext(sea.player, 1000);
		KrakenDirector.tick(sea.player);
		sea.helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), runs ? 999 : 1000, "ticks left " + when);
		if (!runs) {
			KrakenDirector.setTicksUntilNext(sea.player, 1);
			KrakenDirector.tick(sea.player);
			sea.helper.assertTrue(sea.isOver(), "none should come " + when);
		}
	}

	private static void assertStands(KrakenScene sea, String when) {
		KrakenDirector.setTicksUntilNext(sea.player, 1000);
		KrakenDirector.tick(sea.player);
		sea.helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 1000, "ticks left " + when);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theTimeRunsOnAfterTheGrace(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			sea.rise(C);
			helper.assertTrue(KrakenDirector.end(sea.player), "it should be ended");
			KrakenDirector.setTicksUntilNext(sea.player, 1000);
			for (int i = 0; i < GRACE - 1; i++) {
				KrakenDirector.tick(sea.player);
			}
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 1, "grace at the last");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 1000, "ticks left in the grace");
			KrakenDirector.tick(sea.player);
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 999, "ticks left after it");
		});
	}

	/* Commands */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void commands(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			String name = sea.player.getGameProfile().name();
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					name + " is not on deep water", "reply on land");
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken end " + name),
					"There is no kraken near " + name, "reply with none");
			sea.boatWithPlayer();
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					"The kraken rises under " + name, "reply in a boat");
			sea.pass(5);
			helper.assertValueEqual(sea.shadows().size(), 1, "shadows");
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					"The kraken cannot rise for " + name + " now", "reply with one there already");
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken end " + name),
					"The kraken sinks away", "reply to ending it");
			sea.assertNothingLeft("when told to end");
			helper.assertValueEqual(sea.factorsSentTo(sea.player).getLast(), 1F, "what the client was told last");
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					"The kraken rises under " + name, "reply in the grace");
			KrakenDirector.end(sea.player);
			inPeaceful(sea, () -> helper.assertValueEqual(
					CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					"The kraken cannot rise for " + name + " now", "reply on Peaceful"));
			sea.player.stopRiding();
			sea.swim(sea.player, 3, 3);
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken rise " + name),
					"The kraken rises under " + name, "reply for a swimmer");
			helper.assertTrue(sea.grab().swimmer() == sea.player, "it should be for the swimmer");
			helper.assertValueEqual(CommandGameTest.runForText(helper, "eldritch kraken end " + name),
					"The kraken sinks away", "reply to ending that");
		});
	}
}
