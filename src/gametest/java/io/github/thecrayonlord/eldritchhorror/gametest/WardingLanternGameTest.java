package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.block.ModBlocks;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.WardingLanterns;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tests of the warding lantern: what it holds back, how it is made, and how it comes and goes as a block. */
public class WardingLanternGameTest {
	private static final int TIMEOUT = 2000;

	/* Against night-gaunts */

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void holdsNightGauntsBack(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			placeEastOf(scene, 5);
			NightGauntEntity gaunt = scene.summon();
			double angle = 0;
			for (int i = 0; i < 40 * TICKS_PER_SECOND; i++) {
				Vec3 before = gaunt.position().subtract(scene.start);
				scene.tick();
				helper.assertFalse(GauntDirector.isCarried(scene.player), "the lantern should keep it off");
				if (!gaunt.isLeaving() && before.horizontalDistance() < EldritchHorror.config().gaunt().circleRadius() + 4) {
					Vec3 after = gaunt.position().subtract(scene.start);
					angle += Math.abs(Math.atan2(before.x * after.z - before.z * after.x, before.x * after.x + before.z * after.z));
				}
			}
			helper.assertTrue(angle > 2 * Math.PI, "it should circle; it went round by " + angle);
			helper.assertTrue(gaunt.isLeaving(), "it should give up");
			helper.assertTrue(scene.passUntil(11, gaunt::isRemoved), "then it should be gone");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void onlyWithinItsRadius(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			placeEastOf(scene, EldritchHorror.config().gaunt().lanternRadius() + 4);
			scene.summonAndBeCarried(EldritchHorror.config());
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void carryingOneDoesNothing(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			scene.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.WARDING_LANTERN));
			scene.summonAndBeCarried(EldritchHorror.config());
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void breakingItEndsTheProtection(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			BlockPos lantern = placeEastOf(scene, 3);
			scene.summon();
			scene.pass(15 * TICKS_PER_SECOND);
			helper.assertFalse(GauntDirector.isCarried(scene.player), "the lantern should keep it off");
			helper.assertTrue(scene.player.gameMode.destroyBlock(lantern), "the player should break it");
			helper.assertTrue(scene.passUntil(15, () -> GauntDirector.isCarried(scene.player)), "then they should be taken");
		});
	}

	private static BlockPos placeEastOf(GauntScene scene, int blocks) {
		BlockPos pos = BlockPos.containing(scene.start).east(blocks);
		scene.set(pos, ModBlocks.WARDING_LANTERN);
		return pos;
	}

	/* How far it reaches */

	@GameTest
	public void reachesAsFarInEveryDirection(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos lantern = helper.absolutePos(new BlockPos(4, 2, 4));
		level.setBlockAndUpdate(lantern.below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(lantern, ModBlocks.WARDING_LANTERN.defaultBlockState());
		for (Direction direction : Direction.values()) {
			assertNear(helper, lantern.relative(direction, 5), true, "5 blocks " + direction);
			assertNear(helper, lantern.relative(direction, 6), false, "6 blocks " + direction);
		}
		assertNear(helper, lantern.offset(0, 3, 4), true, "5 blocks aslant");
		assertNear(helper, lantern.offset(3, 3, 3), false, "more than 5 blocks aslant");
		level.setBlockAndUpdate(lantern, Blocks.AIR.defaultBlockState());
		assertNear(helper, lantern, false, "where it was");
		helper.succeed();
	}

	private static void assertNear(GameTestHelper helper, BlockPos pos, boolean near, String where) {
		helper.assertValueEqual(WardingLanterns.isNear(helper.getLevel(), pos, 5), near, "whether one is near, " + where);
	}

	/** Standing or hanging, dry or under water. */
	@GameTest
	public void wardsHoweverItIsPlaced(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
		List<BlockState> states = ModBlocks.WARDING_LANTERN.getStateDefinition().getPossibleStates();
		helper.assertValueEqual(states.size(), 4, "states");
		level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
		for (BlockState state : states) {
			level.setBlockAndUpdate(pos, state);
			assertNear(helper, pos, true, "as " + state);
			level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			assertNear(helper, pos, false, "once gone");
		}
		helper.succeed();
	}

	@GameTest
	public void lookingForOneLoadsNoLand(GameTestHelper helper) {
		BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(20000, 0, 20000);
		ChunkPos chunk = ChunkPos.containing(far);
		helper.assertFalse(WardingLanterns.isNear(helper.getLevel(), far, 48), "there should be none");
		helper.assertTrue(helper.getLevel().getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null,
				"the land should not load");
		helper.succeed();
	}

	/* As a block and an item */

	@GameTest
	public void isPlacedOnAFloorOrHanging(GameTestHelper helper) {
		BlockPos floor = new BlockPos(2, 1, 2);
		BlockPos ceiling = new BlockPos(5, 4, 5);
		helper.setBlock(floor, Blocks.STONE);
		helper.setBlock(ceiling, Blocks.STONE);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		player.setXRot(90);
		assertPlaced(helper, player, floor, Direction.UP, false);
		player.setXRot(-90);
		assertPlaced(helper, player, ceiling, Direction.DOWN, true);
		helper.setBlock(floor.above(), Blocks.AIR);
		helper.setBlock(ceiling.below(), Blocks.AIR);
		helper.succeed();
	}

	private static void assertPlaced(GameTestHelper helper, Player player, BlockPos against, Direction side, boolean hanging) {
		helper.placeAt(player, new ItemStack(ModItems.WARDING_LANTERN), against, side);
		BlockState placed = helper.getBlockState(against.relative(side));
		helper.assertTrue(placed.is(ModBlocks.WARDING_LANTERN), "placed: " + placed);
		helper.assertValueEqual(placed.getValue(LanternBlock.HANGING), hanging, "whether it hangs");
		helper.assertValueEqual(placed.getLightEmission(), 10, "its light");
	}

	@GameTest
	public void theRecipeMakesOne(GameTestHelper helper) {
		ItemStack none = ItemStack.EMPTY;
		ItemStack hide = new ItemStack(ModItems.GAUNT_HIDE);
		ItemStack made = craft(helper, none, hide, none, hide, new ItemStack(Items.LANTERN), hide, none, hide, none);
		helper.assertTrue(made.is(ModItems.WARDING_LANTERN), "made: " + made);
		helper.assertValueEqual(made.getCount(), 1, "how many");
		helper.assertTrue(craft(helper, none, hide, none, hide, new ItemStack(Items.SOUL_LANTERN), hide, none, hide, none)
				.isEmpty(), "no other lantern will do");
		helper.succeed();
	}

	/** As for the game's own recipes: having what it is made of is enough to be shown it. */
	@GameTest
	public void gauntHideUnlocksTheRecipe(GameTestHelper helper) {
		ResourceKey<Recipe<?>> recipe = ResourceKey.create(Registries.RECIPE, EldritchHorror.id("warding_lantern"));
		ServerPlayer player = TestPlayers.join(helper);
		try {
			player.getInventory().add(new ItemStack(Items.LANTERN));
			player.inventoryMenu.broadcastChanges();
			helper.assertFalse(player.getRecipeBook().contains(recipe), "a lantern alone should not unlock it");
			player.getInventory().add(new ItemStack(ModItems.GAUNT_HIDE));
			player.inventoryMenu.broadcastChanges();
			helper.assertTrue(player.getRecipeBook().contains(recipe), "gaunt hide should unlock the recipe");
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	/** What a crafting table gives for these nine stacks, row by row. */
	private static ItemStack craft(GameTestHelper helper, ItemStack... grid) {
		ServerLevel level = helper.getLevel();
		CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
		return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
				.map(recipe -> recipe.value().assemble(input))
				.orElse(ItemStack.EMPTY);
	}

	/** An explosion finds it as hard to break as an ordinary lantern, and a hand does not. */
	@GameTest
	public void breaksAtOnceButResistsExplosions(GameTestHelper helper) {
		helper.assertValueEqual(ModBlocks.WARDING_LANTERN.getExplosionResistance(), Blocks.LANTERN.getExplosionResistance(),
				"resistance to explosions");
		helper.assertValueEqual(ModBlocks.WARDING_LANTERN.getExplosionResistance(), 3.5F, "resistance to explosions");
		helper.assertValueEqual(ModBlocks.WARDING_LANTERN.defaultDestroyTime(), 0F, "time to break it");
		helper.succeed();
	}

	@GameTest
	public void dropsItselfWhenBroken(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos lantern = helper.absolutePos(new BlockPos(4, 2, 4));
		ServerPlayer player = TestPlayers.join(helper);
		try {
			player.setGameMode(GameType.SURVIVAL);
			TestPlayers.moveTo(player, Vec3.atBottomCenterOf(lantern.west(2)));
			level.setBlockAndUpdate(lantern.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(lantern, ModBlocks.WARDING_LANTERN.defaultBlockState());
			helper.assertTrue(level.getBlockState(lantern).getDestroyProgress(player, level, lantern) >= 1,
					"it should break at once by hand");
			helper.assertTrue(player.gameMode.destroyBlock(lantern), "the player should break it");
			assertDroppedOne(helper, lantern);

			level.setBlockAndUpdate(lantern, ModBlocks.WARDING_LANTERN.defaultBlockState());
			level.setBlockAndUpdate(lantern.below(), Blocks.AIR.defaultBlockState());
			helper.assertTrue(level.getBlockState(lantern).isAir(), "it should not stay up with nothing beneath it");
			assertDroppedOne(helper, lantern);
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	/** Takes up what lies about, which should be one lantern and nothing else. */
	private static void assertDroppedOne(GameTestHelper helper, BlockPos pos) {
		List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
		List<Item> items = drops.stream().map(drop -> drop.getItem().getItem()).toList();
		helper.assertValueEqual(items, List.of(ModItems.WARDING_LANTERN), "what dropped");
		helper.assertValueEqual(drops.getFirst().getItem().getCount(), 1, "how many");
		drops.forEach(ItemEntity::discard);
	}
}
