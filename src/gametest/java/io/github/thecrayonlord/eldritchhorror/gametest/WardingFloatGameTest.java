package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Tests of the warding float, on the same pools as those of the kraken. */
public class WardingFloatGameTest {
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig C = EldritchHorror.config();
	private static final int DEEP = 21;
	private static final int LASTS = C.wardingFloat().minutes() * 60 * TICKS_PER_SECOND;

	/* As an item */

	@GameTest
	public void theRecipeMakesOne(GameTestHelper helper) {
		ItemStack none = ItemStack.EMPTY;
		ItemStack tendon = new ItemStack(ModItems.KRAKEN_TENDON);
		ItemStack scale = new ItemStack(ModItems.DEEP_SCALE);
		CraftingInput input = CraftingInput.of(3, 3,
				List.of(none, tendon, none, scale, new ItemStack(Items.LANTERN), scale, none, tendon, none));
		ItemStack made = helper.getLevel().getServer().getRecipeManager()
				.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
				.map(recipe -> recipe.value().assemble(input)).orElse(none);
		helper.assertTrue(made.is(ModItems.WARDING_FLOAT), "made: " + made);
		helper.assertValueEqual(made.getCount(), 1, "how many");
		helper.succeed();
	}

	@GameTest
	public void aTendonUnlocksTheRecipe(GameTestHelper helper) {
		ResourceKey<Recipe<?>> recipe = ResourceKey.create(Registries.RECIPE, EldritchHorror.id("warding_float"));
		ServerPlayer player = TestPlayers.join(helper);
		try {
			player.getInventory().add(new ItemStack(ModItems.DEEP_SCALE));
			player.inventoryMenu.broadcastChanges();
			helper.assertFalse(player.getRecipeBook().contains(recipe), "scales alone should not unlock it");
			player.getInventory().add(new ItemStack(ModItems.KRAKEN_TENDON));
			player.inventoryMenu.broadcastChanges();
			helper.assertTrue(player.getRecipeBook().contains(recipe), "a tendon should unlock the recipe");
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void itsTooltipSaysWhatItDoes(GameTestHelper helper) {
		for (Item item : List.of(ModItems.WARDING_FLOAT, ModItems.KRAKEN_BEAK, ModItems.KRAKEN_INK)) {
			List<String> lines = new ItemStack(item).getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null,
					TooltipFlag.NORMAL).stream().map(line -> line.getString()).toList();
			helper.assertValueEqual(lines.size(), item == ModItems.WARDING_FLOAT ? 5 : 2, "lines");
			helper.assertTrue(lines.stream().noneMatch(line -> line.contains("eldritchhorror")), "words missing: " + lines);
		}
		helper.succeed();
	}

	/* On a boat */

	/** Uses what the player holds on the boat, as the server does once their client says so. */
	private static InteractionResult use(ServerPlayer player, AbstractBoat boat) {
		Vec3 at = boat.position();
		InteractionResult first = UseEntityCallback.EVENT.invoker().interact(player, player.level(),
				InteractionHand.MAIN_HAND, boat, new EntityHitResult(boat, at));
		return first == InteractionResult.PASS ? player.interactOn(boat, InteractionHand.MAIN_HAND, at) : first;
	}

	private static void hold(ServerPlayer player, int count) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WARDING_FLOAT, count));
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void isHungOnAnyBoatAndRenewed(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (EntityType<? extends AbstractBoat> type : List.<EntityType<? extends AbstractBoat>>of(EntityTypes.OAK_BOAT,
					EntityTypes.OAK_CHEST_BOAT, EntityTypes.BAMBOO_RAFT, EntityTypes.BAMBOO_CHEST_RAFT)) {
				AbstractBoat boat = sea.boat(type, 0, 0);
				helper.assertFalse(WardingFloats.hasOne(boat), "it should have none at first");
				hold(sea.player, 3);
				use(sea.player, boat);
				helper.assertFalse(sea.player.isPassenger(), "they should not board " + type);
				helper.assertTrue(WardingFloats.hasOne(boat), "it should hang on " + type);
				helper.assertValueEqual(WardingFloats.shine(boat), 3, "its light");
				helper.assertValueEqual(sea.player.getMainHandItem().getCount(), 2, "floats left");

				use(sea.player, boat);
				helper.assertValueEqual(sea.player.getMainHandItem().getCount(), 2, "left as it was as good as new");
				WardingFloats.setUsed(boat, LASTS - 1, C);
				helper.assertValueEqual(WardingFloats.shine(boat), 1, "its light at the end");
				use(sea.player, boat);
				helper.assertValueEqual(sea.player.getMainHandItem().getCount(), 1, "floats left once it is renewed");
				helper.assertValueEqual(WardingFloats.used(boat), 0, "how much of it is used");
				helper.assertValueEqual(WardingFloats.shine(boat), 3, "its light once renewed");
				boat.discard();
			}
			AbstractBoat boat = sea.boatWithPlayer();
			hold(sea.player, 1);
			sea.player.getMainHandItem().use(sea.level, sea.player, InteractionHand.MAIN_HAND);
			helper.assertTrue(WardingFloats.hasOne(boat) && sea.player.getMainHandItem().isEmpty(), "a rider should hang it too");
			sea.player.stopRiding();
			use(sea.player, boat);
			helper.assertTrue(sea.player.getVehicle() == boat, "with an empty hand they board it");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesBackOnlyIfItWasNeverOfUse(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (EntityType<? extends AbstractBoat> type : List.<EntityType<? extends AbstractBoat>>of(EntityTypes.OAK_BOAT,
					EntityTypes.OAK_CHEST_BOAT)) {
				for (int used : new int[] {-1, 0, 1}) {
					AbstractBoat boat = sea.boat(type, 0, 0);
					if (used >= 0) {
						WardingFloats.hang(boat);
						WardingFloats.setUsed(boat, used, C);
					}
					boat.hurtServer(sea.level, sea.player.damageSources().playerAttack(sea.player), 100);
					helper.assertTrue(boat.isRemoved(), "it should break");
					helper.assertValueEqual(KrakenGameTest.items(sea, ModItems.WARDING_FLOAT), used == 0 ? 1 : 0,
							"floats dropped with " + used + " used");
					sea.entities(ItemEntity.class).forEach(Entity::discard);
				}
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void isSavedWithItsBoat(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boat(EntityTypes.OAK_BOAT, 0, 0);
			CompoundTag without = saved(sea, boat);
			helper.assertFalse(WardingFloats.hasOne(load(sea, without)), "one from an old save should have none");
			WardingFloats.hang(boat);
			WardingFloats.setUsed(boat, LASTS / 2, C);
			AbstractBoat loaded = load(sea, saved(sea, boat));
			helper.assertValueEqual(WardingFloats.used(loaded), LASTS / 2, "how much of it is used");
			helper.assertValueEqual(WardingFloats.shine(loaded), 2, "its light");
		});
	}

	private static CompoundTag saved(KrakenScene sea, AbstractBoat boat) {
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, sea.level.registryAccess());
		boat.saveWithoutId(output);
		return output.buildResult();
	}

	private static AbstractBoat load(KrakenScene sea, CompoundTag saved) {
		AbstractBoat boat = EntityTypes.OAK_BOAT.create(sea.level, EntitySpawnReason.LOAD);
		boat.load(TagValueInput.create(ProblemReporter.DISCARDING, sea.level.registryAccess(), saved));
		return boat;
	}

	/* What it does */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theTimeStandsStillForItsRidersAndForSwimmersNearIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer second = sea.scene.join(sea.scene.start, 1);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.board(second, boat);
			assertRuns(sea, sea.player, true, "without a float");
			WardingFloats.hang(boat);
			assertRuns(sea, sea.player, false, "for the one at the oars");
			assertRuns(sea, second, false, "for the one behind them");

			second.stopRiding();
			sea.swim(second, 5.5, 0);
			assertRuns(sea, second, false, "for a swimmer within its reach");
			sea.swim(second, 6.5, 0);
			assertRuns(sea, second, true, "for a swimmer outside it");
			sea.dive(second, 0, SURFACE - 8, 0);
			assertRuns(sea, second, true, "for a diver far below it");

			WardingFloats.setUsed(boat, LASTS, C);
			assertRuns(sea, sea.player, true, "once it is spent");
			sea.swim(second, 4, 0);
			assertRuns(sea, second, true, "once it is spent, for the swimmer");

			WardingFloats.hang(boat);
			AbstractBoat beside = sea.boat(EntityTypes.OAK_BOAT, 0, 4);
			sea.board(second, beside);
			assertRuns(sea, second, false, "in another boat beside it");
		});
	}

	/** Whether the time until the kraken comes runs for this player, and if not, that none comes at the end of it either. */
	private static void assertRuns(KrakenScene sea, ServerPlayer p, boolean runs, String when) {
		KrakenDirector.setTicksUntilNext(p, 1000);
		KrakenDirector.setTicksUntilTaken(p, 1000);
		for (int i = 0; i < 20; i++) {
			KrakenDirector.tick(p);
		}
		boolean ran = KrakenDirector.ticksUntilNext(p) < 1000 || KrakenDirector.ticksUntilTaken(p) < 1000;
		sea.helper.assertValueEqual(ran, runs, "whether the time runs " + when);
		if (!runs) {
			KrakenDirector.setTicksUntilNext(p, 1);
			KrakenDirector.setTicksUntilTaken(p, 1);
			KrakenDirector.tick(p);
			sea.helper.assertTrue(KrakenDirector.visits(sea.level).isEmpty(), "none should come " + when);
			sea.helper.assertFalse(KrakenDirector.rise(p), "nor should it be called up " + when);
			String name = p.getPlainTextName();
			sea.helper.assertValueEqual(CommandGameTest.runForText(sea.helper, "eldritch kraken rise " + name),
					"A warding float keeps the kraken from " + name, "reply " + when);
		}
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void isOnlyUsedUpWhileItIsOfUse(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ServerPlayer second = sea.scene.join(sea.scene.start, 1);
			AbstractBoat boat = sea.boatWithPlayer();
			WardingFloats.hang(boat);
			assertUses(sea, boat, 1, "with a rider");
			sea.board(second, boat);
			assertUses(sea, boat, 1, "with two");
			second.stopRiding();
			TestPlayers.moveTo(second, sea.scene.start.add(0, 0, 12));
			second.connection.tick();
			sea.player.setGameMode(GameType.CREATIVE);
			assertUses(sea, boat, 0, "with only a rider in creative mode, for whom it does not come");
			sea.player.setGameMode(GameType.SURVIVAL);
			KrakenDirector.startGrace(sea.player, C);
			assertUses(sea, boat, 0, "with a rider whom it leaves alone for a while");
			while (KrakenDirector.graceLeft(sea.player) > 0) {
				KrakenDirector.tick(sea.player);
			}
			KrakenDirector.setQuiet(sea.player, 1000);
			assertUses(sea, boat, 0, "with one whom it leaves alone as one was killed");
			sea.board(second, boat);
			assertUses(sea, boat, 1, "with another whom it does not");
			KrakenDirector.setQuiet(sea.player, 0);
			sea.setBiome(Biomes.RIVER);
			assertUses(sea, boat, 0, "off the ocean");
			sea.setBiome(Biomes.DEEP_OCEAN);
			sea.player.stopRiding();
			second.stopRiding();
			TestPlayers.moveTo(sea.player, sea.scene.start.add(0, 2, 0));
			sea.player.connection.tick();
			sea.swim(second, 7, 0);
			assertUses(sea, boat, 0, "with nobody near");
			sea.swim(second, 3, 0);
			assertUses(sea, boat, 1, "with a swimmer near");
			AbstractBoat other = sea.boat(EntityTypes.OAK_BOAT, 0, 4);
			WardingFloats.hang(other);
			assertUses(sea, boat, 1, "with another beside it");
			helper.assertValueEqual(WardingFloats.used(other), 10, "how much of the other is used by then");
		});
	}

	private static void assertUses(KrakenScene sea, AbstractBoat boat, int each, String when) {
		int before = WardingFloats.used(boat);
		for (int i = 0; i < 10; i++) {
			WardingFloats.tick(sea.level);
		}
		sea.helper.assertValueEqual(WardingFloats.used(boat) - before, 10 * each, "what ten ticks use of it " + when);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void onceSpentItIsGoneAndTheKrakenComes(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			WardingFloats.hang(boat);
			WardingFloats.setUsed(boat, LASTS - 20, C);
			KrakenDirector.setTicksUntilNext(sea.player, 10);
			sea.pass(19);
			helper.assertTrue(WardingFloats.hasOne(boat) && KrakenDirector.visits(sea.level).isEmpty(), "until then it should do");
			sea.pass(1);
			helper.assertFalse(WardingFloats.hasOne(boat), "it should be gone");
			helper.assertValueEqual(WardingFloats.shine(boat), 0, "its light");
			sea.pass(11);
			helper.assertTrue(sea.attack().boat() == boat, "then the kraken should come");
			helper.assertTrue(sea.soundsSentTo(sea.player).contains(SoundEvents.CANDLE_EXTINGUISH),
					"it should be heard to go out");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void doesNotEndWhatHasBegun(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.rise(C);
			sea.pass(20);
			WardingFloats.hang(boat);
			helper.assertTrue(sea.passUntil(C.kraken().stirSeconds() + C.kraken().riseSeconds(),
					() -> attack.state().phase() == Phase.GRIPPING), "the boat should be gripped all the same");
			KrakenDirector.end(sea.player);
			sea.pass(3 * TICKS_PER_SECOND);
			sea.player.stopRiding();
			WardingFloats.setUsed(boat, LASTS, C);

			SwimmerAttack grab = sea.pull(C);
			WardingFloats.hang(boat);
			sea.pass(20);
			helper.assertFalse(grab.isOver(), "one whom it holds should not be let go");
		});
	}
}
