package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import java.lang.reflect.Field;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A hunt on a stone floor of 24 by 24 blocks, in a test with {@link #WIDE} as its structure. It sees to it all the while that
 * the screecher is never inside a block, and at the end that every block is still as the test had set it.
 */
final class ScreecherScene {
	static final String NIGHT = "eldritchhorror-gametest:screecher_night";
	static final String WIDE = "eldritchhorror-gametest:wide";
	static final String FIELD = "eldritchhorror-gametest:field";
	static final int SIZE = 24;
	static final int FIELD_SIZE = 48;
	/** The height at which everybody stands. The floor is two blocks thick, so that it has room for a moat. */
	static final int FEET = 2;
	private static final long NIGHT_TIME = 15000;
	/** So little that only rounding is this near. */
	private static final double TOUCHING = 1e-4;

	private final GameTestHelper helper;
	private final int size;
	private final ServerLevel level;
	private final Map<BlockPos, BlockState> before = new LinkedHashMap<>();
	private final Map<BlockPos, BlockState> built = new LinkedHashMap<>();
	private final Set<ScreecherPosture> seen = EnumSet.noneOf(ScreecherPosture.class);
	private final ServerPlayer player;
	private ScreecherEntity screecher;
	private int climbs;
	private boolean wasClimbing;
	private boolean hasStruck;

	ScreecherScene(GameTestHelper helper, Vec3 playerSpot) {
		this(helper, playerSpot, SIZE);
	}

	/** In a test that is so many blocks wide both ways. */
	ScreecherScene(GameTestHelper helper, Vec3 playerSpot, int size) {
		this.helper = helper;
		this.size = size;
		this.level = helper.getLevel();
		helper.setTime(NIGHT_TIME);
		fill(0, 0, 0, size - 1, FEET - 1, size - 1, Blocks.STONE);
		player = TestPlayers.join(helper);
		clearOnFailure();
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		TestPlayers.moveTo(player, helper.absoluteVec(playerSpot));
		helper.onEachTick(this::watch);
	}

	/** Otherwise one test that fails would leave its walls and its player to the next run, as the world is kept. */
	private void clearOnFailure() {
		try {
			Field info = GameTestHelper.class.getDeclaredField("testInfo");
			info.setAccessible(true);
			((GameTestInfo) info.get(helper)).addListener(new GameTestListener() {
				@Override
				public void testStructureLoaded(GameTestInfo test) {
				}

				@Override
				public void testPassed(GameTestInfo test, GameTestRunner runner) {
				}

				@Override
				public void testFailed(GameTestInfo test, GameTestRunner runner) {
					clear();
				}

				@Override
				public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {
				}
			});
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	ServerPlayer player() {
		return player;
	}

	ScreecherEntity screecher() {
		return screecher;
	}

	/** The place of its feet within the test. */
	Vec3 place() {
		return helper.relativeVec(screecher.position());
	}

	void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	void set(int x, int y, int z, BlockState state) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		before.putIfAbsent(pos, level.getBlockState(pos));
		level.setBlock(pos, state, Block.UPDATE_ALL);
		built.put(pos, state);
	}

	/** A fence or the like, joined to those of its kind that are there already. */
	void connected(int x, int y, int z, Block block) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		set(x, y, z, Block.updateFromNeighbourShapes(block.defaultBlockState(), level, pos));
		// Those beside it join up with it too, which is no doing of the screecher.
		built.replaceAll((other, state) -> other.distManhattan(pos) <= 1 ? level.getBlockState(other) : state);
	}

	/** Puts this where it could not stay, and where nothing that happens beside it may tell it so. */
	void balance(int x, int y, int z, BlockState state) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		before.putIfAbsent(pos, level.getBlockState(pos));
		level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		built.put(pos, state);
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
			set(pos.getX(), pos.getY(), pos.getZ(), block);
		}
	}

	/** Walls round this area, and nothing within them. */
	void walls(int x0, int z0, int x1, int z1, int height, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(x0, FEET, z0, x1, FEET + height - 1, z1)) {
			if (pos.getX() == x0 || pos.getX() == x1 || pos.getZ() == z0 || pos.getZ() == z1) {
				set(pos.getX(), pos.getY(), pos.getZ(), block);
			}
		}
	}

	void hunt(double x, double z) {
		hunt(x, z, "{}");
	}

	/** Sets it on the player, with these settings changed. */
	void hunt(double x, double z, String settings) {
		HorrorConfig config = StrangerScene.configWith(settings);
		screecher = helper.spawn(ModEntities.SCREECHER, new Vec3(x, FEET, z));
		screecher.setMovementSettings(config.screecher());
		screecher.beginVisit(player, Adaptations.none());
	}

	private void watch() {
		if (screecher == null || screecher.isRemoved()) {
			return;
		}
		// Time runs on while the land of other tests loads.
		helper.setTime(NIGHT_TIME);
		seen.add(screecher.posture());
		if (screecher.isClimbing() && !wasClimbing) {
			climbs++;
		}
		wasClimbing = screecher.isClimbing();
		if (player.getHealth() < player.getMaxHealth()) {
			hasStruck = true;
			// It would leave if they died.
			player.setHealth(player.getMaxHealth());
		}
		// Farther out the land need not be loaded, and it would stand still.
		Vec3 place = place();
		helper.assertTrue(Math.min(place.x, place.z) > -1 && Math.max(place.x, place.z) < size + 1,
				"it should stay within the test: " + place);
		helper.assertTrue(level.noBlockCollision(screecher, screecher.getBoundingBox().deflate(TOUCHING)),
				"it should not be inside a block: " + screecher.posture() + " at " + place());
		helper.assertFalse(screecher.isInWall(), "it should not suffocate");
	}

	Set<ScreecherPosture> posturesSeen() {
		return seen;
	}

	boolean hasClimbed() {
		return climbs > 0;
	}

	/** How often it has begun to climb. */
	int climbs() {
		return climbs;
	}

	boolean hasStruck() {
		return hasStruck || player.getHealth() < player.getMaxHealth();
	}

	boolean isPlayerUnderOpenSky() {
		return NightTracker.hasOpenSky(level, BlockPos.containing(player.getEyePosition()));
	}

	/** Waits until it has struck. */
	GameTestSequence untilItStrikes() {
		return helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(hasStruck(), "it should strike the player; it is " + screecher.posture()
						+ (screecher.isClimbing() ? ", climbing," : "") + " at " + place()));
	}

	/** Passes if this holds on every one of so many ticks and it never strikes, and then ends the test. */
	void itNeverStrikesIn(int ticks, Runnable alsoHolds) {
		helper.startSequence()
				.thenExecuteFor(ticks, () -> {
					helper.assertFalse(hasStruck(), "it should not strike the player; it is at " + place());
					alsoHolds.run();
				})
				.thenExecute(this::finish)
				.thenSucceed();
	}

	/** As above, and it stays on the near side of a wall at this x. */
	void itNeverComesInFor(int ticks, int wall) {
		itNeverStrikesIn(ticks, () -> helper.assertTrue(place().x < wall, "it should stay outside: " + place()));
	}

	/** Checks that it changed no block. Flames may burn higher or lower by themselves. */
	void finish() {
		built.forEach((pos, state) -> {
			BlockState now = level.getBlockState(pos);
			boolean same = state.is(Blocks.FIRE) || state.getBlock() instanceof LiquidBlock
					? now.is(state.getBlock()) : now.equals(state);
			helper.assertTrue(same, "the block at " + pos.subtract(helper.absolutePos(BlockPos.ZERO)) + " should be " + state + ": was " + now);
		});
		clear();
	}

	private void clear() {
		if (screecher != null) {
			screecher.discard();
		}
		TestPlayers.leave(player);
		before.forEach((pos, state) ->
				level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		before.clear();
		built.clear();
	}
}
