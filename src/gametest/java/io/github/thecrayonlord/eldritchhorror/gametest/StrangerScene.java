package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ConfigIO;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector.Start;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A player who looks along +Z, where the wall is if there is one. A test runs the player's sightings itself, all
 * within one tick.
 */
record StrangerScene(GameTestHelper helper, ServerLevel level, ServerPlayer player, Vec3 start) {
	static final String ENVIRONMENT = "eldritchhorror-gametest:director_night";
	static final long NOON = 6000;
	static final long MIDNIGHT = 18000;
	static final int TICKS_PER_SECOND = 20;
	static final int WALL_DISTANCE = 30;
	static final double HEAD = 1.7;
	private static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;
	private static final int WALL_HEIGHT = 3;

	List<BlockPos> wall() {
		BlockPos base = BlockPos.containing(start).offset(0, 0, WALL_DISTANCE);
		return BlockPos.betweenClosedStream(base, base.offset(1, WALL_HEIGHT - 1, 0)).map(BlockPos::immutable).toList();
	}

	void build(Block block) {
		wall().forEach(pos -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
	}

	/** Changes the highest layer of the wall, and leaves the two below it. */
	void topOfWall(Block block) {
		wall().stream().filter(pos -> pos.getY() == BlockPos.containing(start).getY() + WALL_HEIGHT - 1)
				.forEach(pos -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
	}

	/** Has the stranger appear, and returns what was sent. */
	StrangerPayload appear() {
		TestPlayers.takeStrangersSentTo(player);
		helper.assertTrue(StrangerDirector.appear(player), "the stranger should appear");
		helper.assertTrue(StrangerDirector.hasSighting(player), "the sighting should be on");
		List<StrangerPayload> sent = TestPlayers.takeStrangersSentTo(player);
		helper.assertValueEqual(actions(sent), List.of(StrangerPayload.APPEAR), "what is sent as it appears");
		return sent.getFirst();
	}

	/** Lets this many ticks pass for the player's sightings alone, and returns the actions sent. */
	List<Integer> pass(int ticks, HorrorConfig config) {
		TestPlayers.takeStrangersSentTo(player);
		for (int i = 0; i < ticks; i++) {
			StrangerDirector.tick(player, config);
		}
		return actions(TestPlayers.takeStrangersSentTo(player));
	}

	List<Integer> pass(int ticks) {
		return pass(ticks, EldritchHorror.config());
	}

	/** Walks the player straight towards the wall, to just within the distance at which it slips away. */
	void approach() {
		moveTo(start.add(0, 0, WALL_DISTANCE - 15));
	}

	/** Takes the player to the far side of the wall, with its back in view. */
	void circle() {
		moveTo(start.add(-10, 0, WALL_DISTANCE + 5));
	}

	void moveTo(Vec3 pos) {
		player.snapTo(pos.x, pos.y, pos.z, 0, 0);
	}

	List<ItemEntity> pages() {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(start)).inflate(80),
				item -> item.getItem().is(ModItems.TORN_PAGE));
	}

	static List<Integer> actions(List<StrangerPayload> sent) {
		return sent.stream().map(StrangerPayload::action).toList();
	}

	/** Runs the body by day for a player in open land, with no visit on, and leaves no trace. */
	static void withPlayer(GameTestHelper helper, Consumer<StrangerScene> body) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = TestPlayers.joinFarOff(helper);
		List<ChunkPos> land = TestPlayers.loadLandAround(level, player);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(TestPlayers.step(() -> {
					BlockPos pos = player.blockPosition();
					int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
					StrangerScene scene = new StrangerScene(helper, level, player, Vec3.atBottomCenterOf(pos.atY(ground)));
					scene.moveTo(scene.start);
					isolated(scene, body);
					TestPlayers.leave(player);
				}, player))
				.thenSucceed();
	}

	private static void isolated(StrangerScene scene, Consumer<StrangerScene> body) {
		ScreecherDirector.dismiss(scene.level.getServer());
		WorldHorror world = WorldHorror.get(scene.level.getServer());
		WorldState before = WorldState.of(world);
		long time = scene.level.getOverworldClockTime();
		try {
			scene.helper.setTime(NOON);
			body.accept(scene);
		} finally {
			ScreecherDirector.dismiss(scene.level.getServer());
			scene.build(Blocks.AIR);
			scene.pages().forEach(Entity::discard);
			scene.helper.setTime(time);
			before.restore(world);
		}
	}

	/** The settings with one of them changed. */
	static HorrorConfig configWith(String json) {
		try {
			Path file = Files.createTempFile("eldritchhorror", ".json");
			try {
				Files.writeString(file, json);
				return ConfigIO.load(file);
			} finally {
				Files.delete(file);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static void setSanity(StrangerScene scene, double sanity) {
		PlayerHorror.set(scene.player, PlayerHorror.get(scene.player).withSanity(sanity));
	}

	static void startVisit(StrangerScene scene) {
		scene.helper.assertValueEqual(ScreecherDirector.startVisit(scene.level.getServer(), scene.player), Start.STARTED,
				"the visit");
	}

	static void assertFreshCountdown(GameTestHelper helper, ServerPlayer player) {
		HorrorConfig c = EldritchHorror.config();
		int ticks = StrangerDirector.ticksUntilNext(player);
		helper.assertTrue(ticks >= c.stranger().minMinutes() * TICKS_PER_MINUTE
				&& ticks <= c.stranger().maxMinutes() * TICKS_PER_MINUTE, "ticks until the next: " + ticks);
	}
}
