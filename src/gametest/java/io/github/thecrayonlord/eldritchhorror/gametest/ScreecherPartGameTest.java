package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FEET;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.SIZE;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.WIDE;

import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The head and claws of the screecher, which are hit beyond the box that it moves with. */
public class ScreecherPartGameTest {
	private static final int MIDDLE = 12;
	private static final Vec3 FAR = new Vec3(20.5, FEET, MIDDLE + 0.5);
	private static final int UNLOADED_LAND = 40;

	/** One that is on a visit but does not move or strike, with its parts in their places. */
	private static GameTestSequence still(GameTestHelper helper, ScreecherScene scene) {
		scene.hunt(MIDDLE + 0.5, MIDDLE + 0.5);
		scene.screecher().setNoAi(true);
		return helper.startSequence().thenWaitUntil(() ->
				helper.assertValueEqual(parts(scene.screecher()).size(), ScreecherBody.PARTS, "parts"))
				// They move with it from its next tick on.
				.thenIdle(1);
	}

	/** Those that the world has of this one. */
	private static List<ScreecherPart> parts(ScreecherEntity screecher) {
		return screecher.level().getEntitiesOfClass(ScreecherPart.class, screecher.getBoundingBox().inflate(8),
				part -> part.owner() == screecher);
	}

	private static ScreecherPart part(ScreecherEntity screecher, int index) {
		return parts(screecher).stream().filter(part -> part.index() == index).findFirst().orElseThrow();
	}

	/** What this does to a screecher that has not been hurt yet on its visit. */
	private static Map<DamageKind, Double> harmOf(ScreecherEntity screecher, Runnable blow) {
		Map<DamageKind, Double> before = screecher.damageThisVisit();
		screecher.damageCooldownTime = 0;
		blow.run();
		Map<DamageKind, Double> harm = new EnumMap<>(DamageKind.class);
		screecher.damageThisVisit().forEach((kind, damage) -> {
			double more = damage - before.getOrDefault(kind, 0.0);
			if (more > 0) {
				harm.put(kind, Math.round(more * 1e4) / 1e4);
			}
		});
		return harm;
	}

	private static void restArm(ServerPlayer player) {
		try {
			Field ticker = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			ticker.setAccessible(true);
			ticker.setInt(player, 100);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** A blow as a client sends it, from right beside what it is aimed at. */
	private static void strike(ServerPlayer player, Entity target) {
		TestPlayers.moveTo(player, target.getBoundingBox().getCenter().add(0, -player.getEyeHeight(), 2));
		restArm(player);
		player.connection.handleAttack(new ServerboundAttackPacket(target.getId()));
	}

	/** An arrow from a little to the side, right at the middle of this, which takes it past the body. */
	private static void shoot(ServerPlayer player, Entity target) {
		shoot(player, target, new Vec3(1, 0, 0), new ItemStack(Items.ARROW), null);
	}

	/** Such an arrow, burning, from two blocks off on this side. It comes back as it is after one tick of flight. */
	private static Arrow shoot(ServerPlayer player, Entity target, Vec3 side, ItemStack ammunition, ItemStack weapon) {
		Vec3 from = target.getBoundingBox().getCenter().add(side.scale(2));
		Arrow arrow = new Arrow(target.level(), from.x, from.y, from.z, ammunition, weapon);
		arrow.setOwner(player);
		arrow.setNoGravity(true);
		arrow.igniteForSeconds(100);
		arrow.setDeltaMovement(side.scale(-3));
		target.level().addFreshEntity(arrow);
		arrow.tick();
		arrow.discard();
		return arrow;
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void aBlowAtTheHeadCountsAsOneAtTheBody(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ServerPlayer player = scene.player();
			ItemStack sword = new ItemStack(Items.IRON_SWORD);
			player.setItemInHand(InteractionHand.MAIN_HAND, sword);
			Map<DamageKind, Double> blow = harmOf(screecher, () -> strike(player, screecher));
			helper.assertTrue(blow.size() == 1 && blow.get(DamageKind.MELEE) > 0, "a blow at the body: " + blow);
			helper.assertValueEqual(sword.getDamageValue(), 1, "wear after one blow");
			Map<DamageKind, Double> shot = harmOf(screecher, () -> shoot(player, screecher));
			helper.assertTrue(shot.size() == 1 && shot.get(DamageKind.PROJECTILE) > 0, "an arrow at the body: " + shot);
			for (int index = 0; index < ScreecherBody.PARTS; index++) {
				ScreecherPart part = part(screecher, index);
				helper.assertValueEqual(harmOf(screecher, () -> strike(player, part)), blow, "a blow at part " + index);
				helper.assertValueEqual(sword.getDamageValue(), index + 2, "wear after a blow at part " + index);
				screecher.clearFire();
				helper.assertValueEqual(harmOf(screecher, () -> shoot(player, part)), shot, "an arrow at part " + index);
				helper.assertTrue(screecher.isOnFire(), "a burning arrow at part " + index + " should set it alight");
			}
			screecher.clearFire();
			scene.finish();
		}).thenSucceed();
	}

	/** From here they look straight through its head into its body, and its claws are out of the way. */
	private static void lineUp(ScreecherScene scene) {
		ServerPlayer player = scene.player();
		TestPlayers.moveTo(player, part(scene.screecher(), ScreecherBody.HEAD).getBoundingBox().getCenter()
				.add(0, -player.getEyeHeight(), 2.8));
		player.setYRot(180);
		player.setYHeadRot(180);
		player.setXRot(0);
	}

	/** Uses a spear on a line through its head and body, and then once more without its parts there. Both must do the same. */
	private static void assertSpearHitsOnce(GameTestHelper helper, Consumer<ServerPlayer> use) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ServerPlayer player = scene.player();
			lineUp(scene);
			List<Map<DamageKind, Double>> harm = new ArrayList<>();
			List<Integer> wear = new ArrayList<>();
			List<Vec3> push = new ArrayList<>();
			List<Vec3> recoil = new ArrayList<>();
			for (int run = 0; run < 2; run++) {
				ItemStack spear = new ItemStack(Items.IRON_SPEAR);
				player.setItemInHand(InteractionHand.MAIN_HAND, spear);
				restArm(player);
				screecher.setDeltaMovement(Vec3.ZERO);
				player.setDeltaMovement(0, 0, -1);
				player.setKnownMovement(new Vec3(0, 0, -1));
				harm.add(harmOf(screecher, () -> use.accept(player)));
				wear.add(spear.getDamageValue());
				push.add(screecher.getDeltaMovement());
				recoil.add(player.getDeltaMovement());
				parts(screecher).forEach(Entity::discard);
			}
			helper.assertTrue(harm.getLast().size() == 1 && harm.getLast().get(DamageKind.MELEE) > 0, "at the body: " + harm);
			helper.assertValueEqual(harm.getFirst(), harm.getLast(), "harm");
			helper.assertValueEqual(wear, List.of(1, 1), "wear through the head and at the body alone");
			helper.assertValueEqual(push.getFirst(), push.getLast(), "how it is pushed");
			helper.assertValueEqual(recoil.getFirst(), recoil.getLast(), "how the player is slowed");
			scene.finish();
		}).thenSucceed();
	}

	private static void thrust(ServerPlayer player) {
		player.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(player, EquipmentSlot.MAINHAND);
	}

	/** A spear goes through whatever is in line with it. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void aThrustThroughHeadAndBodyCountsOnce(GameTestHelper helper) {
		assertSpearHitsOnce(helper, ScreecherPartGameTest::thrust);
	}

	/** It remembers for a moment whom it has hit, and so must not take a part for someone else. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void aChargeThroughHeadAndBodyCountsOnce(GameTestHelper helper) {
		assertSpearHitsOnce(helper, player -> {
			ItemStack spear = player.getMainHandItem();
			player.stopUsingItem();
			player.startUsingItem(InteractionHand.MAIN_HAND);
			for (int ticks = 20; ticks < 23; ticks++) {
				spear.get(DataComponents.KINETIC_WEAPON).damageEntities(spear, spear.getUseDuration(player) - ticks, player,
						EquipmentSlot.MAINHAND);
			}
			player.stopUsingItem();
		});
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void aPiercingArrowThroughHeadAndBodyCountsOnce(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ItemStack crossbow = new ItemStack(Items.CROSSBOW);
			crossbow.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(Enchantments.PIERCING), 3);
			ScreecherPart head = part(screecher, ScreecherBody.HEAD);
			Consumer<Arrow> assertGoesOn = arrow ->
					helper.assertTrue(arrow.getDeltaMovement().z < -2, "it should go on: " + arrow.getDeltaMovement());
			assertPartsAddNothing(helper, scene, DamageKind.PROJECTILE, () -> assertGoesOn.accept(
					shoot(scene.player(), head, new Vec3(0, 0, 1), new ItemStack(Items.ARROW), crossbow)));
			screecher.clearFire();
			scene.finish();
		}).thenSucceed();
	}

	/** What an arrow brings with it works as it does at the body. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void aTippedArrowWorksAtTheHead(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ScreecherPart head = part(screecher, ScreecherBody.HEAD);
			Vec3 side = new Vec3(1, 0, 0);
			ItemStack slowing = PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.SLOWNESS);
			harmOf(screecher, () -> shoot(scene.player(), head, side, slowing, null));
			helper.assertTrue(screecher.hasEffect(MobEffects.SLOWNESS), "it should be slowed");
			ItemStack harming = PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.STRONG_HARMING);
			Map<DamageKind, Double> body = harmOf(screecher, () -> shoot(scene.player(), screecher, side, harming, null));
			helper.assertValueEqual(harmOf(screecher, () -> shoot(scene.player(), head, side, harming, null)), body, "harm");
			screecher.clearFire();
			scene.finish();
		}).thenSucceed();
	}

	/** Right after another hit the game refuses the harm of this one. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void anArrowThatDoesNoHarmDoesNotBurn(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ScreecherPart head = part(screecher, ScreecherBody.HEAD);
			shoot(scene.player(), head);
			helper.assertTrue(screecher.isOnFire(), "the first should set it alight");
			screecher.clearFire();
			Map<DamageKind, Double> before = screecher.damageThisVisit();
			shoot(scene.player(), head);
			helper.assertValueEqual(screecher.damageThisVisit(), before, "harm after the second");
			helper.assertFalse(screecher.isOnFire(), "the second should not set it alight");
			scene.finish();
		}).thenSucceed();
	}

	private static void assertPartsAreHit(GameTestHelper helper, Consumer<ScreecherEntity> hold) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> hold.accept(scene.screecher())).thenIdle(3).thenExecute(() -> {
			ScreecherEntity screecher = scene.screecher();
			ServerPlayer player = scene.player();
			Map<DamageKind, Double> blow = harmOf(screecher, () -> strike(player, screecher));
			Map<DamageKind, Double> shot = harmOf(screecher, () -> shoot(player, screecher));
			helper.assertTrue(blow.size() == 1 && shot.size() == 1, "at the body: " + blow + " and " + shot);
			for (ScreecherPart part : parts(screecher)) {
				helper.assertValueEqual(harmOf(screecher, () -> strike(player, part)), blow, "a blow at part " + part.index());
				helper.assertValueEqual(harmOf(screecher, () -> shoot(player, part)), shot, "an arrow at part " + part.index());
			}
			screecher.clearFire();
			scene.finish();
		}).thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isHitAtItsPartsWhenStooped(GameTestHelper helper) {
		assertPartsAreHit(helper, screecher -> screecher.setPosture(ScreecherPosture.STOOPED));
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isHitAtItsPartsWhenCrawling(GameTestHelper helper) {
		assertPartsAreHit(helper, screecher -> screecher.setPosture(ScreecherPosture.CRAWLING));
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isHitAtItsPartsWhenClimbing(GameTestHelper helper) {
		assertPartsAreHit(helper, screecher -> screecher.setClimbing(true));
	}

	/**
	 * It stands stooped in a passage two blocks high, right before what closes it. Its head is beyond that, where the player
	 * is. They strike at it, thrust a spear and shoot a burning arrow.
	 */
	private static void assertHeadBeyond(GameTestHelper helper, Consumer<ScreecherScene> end, boolean hit) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		scene.fill(0, FEET, 8, SIZE - 1, FEET + 5, MIDDLE + 1, Blocks.STONE);
		scene.fill(MIDDLE, FEET, 8, MIDDLE, FEET + 1, MIDDLE, Blocks.AIR);
		end.accept(scene);
		scene.hunt(MIDDLE + 0.5, MIDDLE + 0.5);
		ScreecherEntity screecher = scene.screecher();
		screecher.setNoAi(true);
		screecher.setPosture(ScreecherPosture.STOOPED);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertValueEqual(parts(screecher).size(), ScreecherBody.PARTS, "parts"))
				.thenIdle(2)
				.thenExecute(() -> {
					ServerPlayer player = scene.player();
					ScreecherPart head = part(screecher, ScreecherBody.HEAD);
					helper.assertTrue(helper.relativeVec(head.getBoundingBox().getMaxPosition()).z > MIDDLE + 2.1,
							"its head should be beyond it");
					ItemStack sword = new ItemStack(Items.IRON_SWORD);
					player.setItemInHand(InteractionHand.MAIN_HAND, sword);
					Map<DamageKind, Double> blow = harmOf(screecher, () -> strike(player, head));
					ItemStack spear = new ItemStack(Items.IRON_SPEAR);
					player.setItemInHand(InteractionHand.MAIN_HAND, spear);
					lineUp(scene);
					restArm(player);
					Map<DamageKind, Double> thrust = harmOf(screecher, () -> thrust(player));
					Map<DamageKind, Double> shot = harmOf(screecher,
							() -> shoot(player, head, new Vec3(0, 0, 1), new ItemStack(Items.ARROW), null));
					helper.assertValueEqual(blow.containsKey(DamageKind.MELEE), hit, "whether a blow counts");
					helper.assertValueEqual(thrust.containsKey(DamageKind.MELEE), hit, "whether a thrust counts");
					helper.assertValueEqual(shot.containsKey(DamageKind.PROJECTILE), hit, "whether an arrow counts");
					helper.assertValueEqual(sword.getDamageValue(), hit ? 1 : 0, "wear of the sword");
					helper.assertValueEqual(spear.getDamageValue(), hit ? 1 : 0, "wear of the spear");
					helper.assertValueEqual(screecher.isOnFire(), hit, "whether it burns");
					screecher.clearFire();
					scene.finish();
				})
				.thenSucceed();
	}

	private static void door(ScreecherScene scene, boolean open) {
		BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
				.setValue(DoorBlock.OPEN, open);
		scene.set(MIDDLE, FEET, MIDDLE + 1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		scene.set(MIDDLE, FEET + 1, MIDDLE + 1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isNotHitThroughAClosedDoor(GameTestHelper helper) {
		assertHeadBeyond(helper, scene -> door(scene, false), false);
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isHitThroughAnOpenDoor(GameTestHelper helper) {
		assertHeadBeyond(helper, scene -> door(scene, true), true);
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isNotHitThroughAWall(GameTestHelper helper) {
		assertHeadBeyond(helper, scene -> { }, false);
	}

	/** Does the same with and without them there, and compares the harm. */
	private static void assertPartsAddNothing(GameTestHelper helper, ScreecherScene scene, DamageKind kind, Runnable blow) {
		ScreecherEntity screecher = scene.screecher();
		Map<DamageKind, Double> with = harmOf(screecher, blow);
		parts(screecher).forEach(Entity::discard);
		Map<DamageKind, Double> without = harmOf(screecher, blow);
		helper.assertTrue(with.size() == 1 && with.get(kind) > 0, "it should be hurt: " + with);
		helper.assertValueEqual(with, without, "harm with its parts there and without them");
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void aBlastCountsOnce(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			Vec3 head = part(scene.screecher(), ScreecherBody.HEAD).getBoundingBox().getCenter();
			assertPartsAddNothing(helper, scene, DamageKind.EXPLOSION, () -> helper.getLevel().explode(scene.player(),
					head.x, head.y, head.z + 1.5, 4, Level.ExplosionInteraction.NONE));
			scene.finish();
		}).thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void aSweepCountsOnce(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ServerPlayer player = scene.player();
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			Pig pig = helper.spawn(EntityTypes.PIG, scene.place().add(0, 0, 1.6));
			pig.setNoAi(true);
			assertPartsAddNothing(helper, scene, DamageKind.MELEE, () -> {
				pig.setHealth(pig.getMaxHealth());
				pig.damageCooldownTime = 0;
				player.setOnGround(true);
				TestPlayers.moveTo(player, pig.position().add(0, 0, 1));
				restArm(player);
				player.attack(pig);
			});
			pig.discard();
			scene.finish();
		}).thenSucceed();
	}

	/** A player goes straight through a claw, and nothing is moved by it. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void partsDoNotBlockOrPush(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		still(helper, scene).thenExecute(() -> {
			ServerPlayer player = scene.player();
			ScreecherPart claw = part(scene.screecher(), ScreecherBody.LEFT_CLAW);
			Vec3 middle = claw.position();
			Vec3 from = new Vec3(middle.x - 2, helper.absoluteVec(new Vec3(0, FEET, 0)).y, middle.z + 0.35);
			TestPlayers.moveTo(player, from);
			player.move(MoverType.SELF, new Vec3(4, 0, 0));
			helper.assertTrue(Math.abs(player.getX() - from.x - 4) < 1e-6, "they should pass: " + player.position().subtract(from));
			TestPlayers.moveTo(player, new Vec3(middle.x, from.y, middle.z));
			for (ScreecherPart part : parts(scene.screecher())) {
				helper.assertFalse(part.isPushable() || part.canBeCollidedWith(player) || part.blocksBuilding, "it should be in no way");
				helper.assertFalse(player.startRiding(part, true, true), "nobody should ride it");
				part.push(player);
				helper.assertValueEqual(part.getDeltaMovement(), Vec3.ZERO, "movement of a part");
			}
			helper.assertValueEqual(player.getDeltaMovement().horizontalDistance(), 0.0, "movement of the player");
			scene.finish();
		}).thenSucceed();
	}

	/** Its claws and head are in the walls of the tunnel now and then, and do not hold it up. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void partsDoNotKeepItFromItsTunnel(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		scene.fill(10, FEET, 0, 14, FEET + 5, SIZE - 1, Blocks.STONE);
		scene.fill(10, FEET, MIDDLE, 14, FEET, MIDDLE, Blocks.AIR);
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> {
					helper.assertTrue(scene.posturesSeen().contains(ScreecherPosture.CRAWLING), "it should have crawled");
					helper.assertValueEqual(parts(scene.screecher()).size(), ScreecherBody.PARTS, "parts");
					scene.finish();
				})
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void partsGoWithIt(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, FAR);
		AtomicReference<List<ScreecherPart>> driven = new AtomicReference<>();
		still(helper, scene)
				.thenExecute(() -> {
					List<ScreecherPart> parts = parts(scene.screecher());
					helper.assertFalse(ModEntities.SCREECHER_PART.canSerialize(), "they should never be saved");
					parts.forEach(part -> part.kill(helper.getLevel()));
					helper.assertValueEqual(parts(scene.screecher()).size(), ScreecherBody.PARTS, "parts after a command to kill them");
					scene.screecher().discard();
					helper.assertTrue(parts.stream().allMatch(Entity::isRemoved), "they should go as it is discarded");
					scene.hunt(MIDDLE + 0.5, MIDDLE + 0.5);
					scene.screecher().setNoAi(true);
				})
				.thenWaitUntil(() -> helper.assertValueEqual(parts(scene.screecher()).size(), ScreecherBody.PARTS, "parts"))
				.thenExecute(() -> {
					driven.set(parts(scene.screecher()));
					scene.screecher().leave(true);
					// Out of anyone's sight it vanishes.
					TestPlayers.leave(scene.player());
				})
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().isRemoved(), "it should vanish"))
				.thenExecute(() -> {
					helper.assertTrue(driven.get().stream().allMatch(Entity::isRemoved), "they should go as it vanishes");
					scene.finish();
				})
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, maxTicks = 4000)
	public void partsGoWhenTheLandUnloads(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos center = GauntScene.center(helper, UNLOADED_LAND);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, center);
		AtomicReference<ScreecherEntity> there = new AtomicReference<>();
		AtomicReference<List<ScreecherPart>> parts = new AtomicReference<>();
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(() -> {
					Vec3 start = GauntScene.start(level, center);
					ScreecherEntity screecher = new ScreecherEntity(ModEntities.SCREECHER, level);
					// On the edge of its chunk, so that some of its parts are in the next one.
					screecher.snapTo(center.getMinBlockX() + 0.1, start.y, center.getMinBlockZ() + 0.1, 0, 0);
					screecher.setNoAi(true);
					level.addFreshEntity(screecher);
					there.set(screecher);
					// Without a quarry it would be gone in its first tick.
					screecher.beginVisit(TestPlayers.join(helper), Adaptations.none());
				})
				.thenWaitUntil(() -> {
					helper.setTime(15000);
					helper.assertValueEqual(parts(there.get()).size(), ScreecherBody.PARTS, "parts");
				})
				.thenExecute(() -> {
					parts.set(parts(there.get()));
					TestPlayers.unloadLandAround(level, center);
				})
				.thenWaitUntil(() -> {
					helper.setTime(15000);
					helper.assertFalse(level.hasChunk(center.x(), center.z()), "the land should unload");
				})
				.thenWaitUntil(() -> helper.assertTrue(there.get().isRemoved() && parts.get().stream().allMatch(Entity::isRemoved),
						"they should be gone with it"))
				.thenExecute(() -> {
					helper.assertValueEqual(there.get().getRemovalReason(), Entity.RemovalReason.UNLOADED_TO_CHUNK, "how it went");
					TestPlayers.loadLandAround(level, center);
				})
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load again"))
				.thenExecute(() -> {
					AABB area = AABB.ofSize(there.get().position(), 40, 40, 40);
					helper.assertValueEqual(level.getEntitiesOfClass(ScreecherPart.class, area).size(), 0, "parts that came back");
					TestPlayers.leave(there.get().quarry());
				})
				.thenSucceed();
	}

	/** It cannot walk, so that only its head can follow. The player is to its left and above it. */
	@GameTest(environment = NIGHT, structure = WIDE)
	public void itTurnsItsHeadToItsQuarry(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(MIDDLE + 5.5, FEET + 9, MIDDLE + 4.5));
		scene.hunt(MIDDLE + 0.5, MIDDLE + 0.5);
		ScreecherEntity screecher = scene.screecher();
		screecher.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		helper.startSequence()
				.thenWaitUntil(() -> {
					Vec3 way = scene.player().getEyePosition().subtract(screecher.getEyePosition());
					double yaw = Math.toDegrees(Math.atan2(-way.x, way.z));
					double pitch = -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
					helper.assertTrue(Math.abs(Mth.wrapDegrees(screecher.getYHeadRot() - yaw)) < 2,
							"its head should turn to the player: " + screecher.getYHeadRot() + " for " + yaw);
					helper.assertTrue(Math.abs(screecher.getXRot() - Math.max(pitch, -45)) < 2,
							"and bend up to them: " + screecher.getXRot() + " for " + pitch);
				})
				.thenIdle(10)
				.thenExecute(() -> {
					ScreecherPart head = part(screecher, ScreecherBody.HEAD);
					Vec3 ahead = Vec3.directionFromRotation(0, screecher.getYHeadRot());
					Vec3 out = head.position().subtract(screecher.position()).multiply(1, 0, 1).normalize();
					helper.assertTrue(out.dot(ahead) > 0.8, "its head should be hit where it now is: " + out + " for " + ahead);
					scene.finish();
				})
				.thenSucceed();
	}
}
