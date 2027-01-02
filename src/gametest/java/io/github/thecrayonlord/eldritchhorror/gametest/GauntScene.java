package io.github.thecrayonlord.eldritchhorror.gametest;

import com.mojang.authlib.GameProfile;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StageRules;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDropPoint;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A night on open land of its own, for tests of the night-gaunts. All that happens in a scene happens
 * within one tick of the server, in which the scene itself lets time pass for the night-gaunts and the
 * players in it. So tests do not see each other's players, and the time of day is put back before
 * anyone else looks at it.
 */
final class GauntScene {
	static final String NIGHT = "eldritchhorror-gametest:gaunt_night";
	static final int TICKS_PER_SECOND = 20;
	static final long DAWN = 24000;
	private static final long NIGHT_TIME = 15000;
	/** The land of the scenes that change nothing in advance. Any other must have its own. */
	static final int OPEN_LAND = 0;
	private static final int FIRST_LAND = 3000;
	private static final int LAND_APART = 400;
	private static final double EVERYWHERE = 200;

	final GameTestHelper helper;
	final ServerLevel level;
	/** On the ground, in the middle of the land. */
	final Vec3 start;
	/** A player in survival at the start, at the stage from which night-gaunts come in pairs. */
	final ServerPlayer player;
	private final List<ServerPlayer> players = new ArrayList<>();
	private final Map<BlockPos, BlockState> changed = new LinkedHashMap<>();

	private GauntScene(GameTestHelper helper, Vec3 start) {
		this.helper = helper;
		this.level = helper.getLevel();
		this.start = start;
		this.player = join(start, EldritchHorror.config().gaunt().pairFromStage());
	}

	/** Runs the body on open land once that has loaded, and leaves no trace. */
	static void run(GameTestHelper helper, Consumer<GauntScene> body) {
		run(helper, OPEN_LAND, start -> { }, start -> true, body);
	}

	interface Ready {
		boolean test(Vec3 start);
	}

	/**
	 * As {@link #run(GameTestHelper, Consumer)}, on land of its own that is changed in advance, as light takes
	 * time to follow, and then waited for.
	 */
	static void run(GameTestHelper helper, int land, Consumer<Vec3> prepare, Ready ready, Consumer<GauntScene> body) {
		ServerLevel level = helper.getLevel();
		ChunkPos center = center(helper, land);
		List<ChunkPos> chunks = TestPlayers.loadLandAround(level, center);
		AtomicReference<Vec3> start = new AtomicReference<>();
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(chunks.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking),
						"the land should load"))
				.thenExecute(() -> {
					// Found before the land is changed, which could raise it.
					start.set(start(level, center));
					prepare.accept(start.get());
				})
				.thenWaitUntil(() -> helper.assertTrue(ready.test(start.get()), "the scene should be ready"))
				.thenExecute(() -> isolated(helper, start.get(), body))
				.thenSucceed();
	}

	static ChunkPos center(GameTestHelper helper, int land) {
		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		// Shared by tests in different places, so it must not depend on where this one is.
		return ChunkPos.containing(new BlockPos(FIRST_LAND, origin.getY(), FIRST_LAND + land * LAND_APART));
	}

	static Vec3 start(ServerLevel level, ChunkPos center) {
		BlockPos column = center.getMiddleBlockPosition(0);
		return Vec3.atBottomCenterOf(column.atY(
				level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ())));
	}

	private static void isolated(GameTestHelper helper, Vec3 start, Consumer<GauntScene> body) {
		ServerLevel level = helper.getLevel();
		WorldHorror world = WorldHorror.get(level.getServer());
		ScreecherDirector.dismiss(level.getServer());
		WorldState before = WorldState.of(world);
		long time = level.getOverworldClockTime();
		helper.setTime(NIGHT_TIME);
		GauntScene scene = new GauntScene(helper, start);
		try {
			body.accept(scene);
		} finally {
			ScreecherDirector.dismiss(level.getServer());
			scene.gaunts().forEach(Entity::discard);
			scene.players.forEach(TestPlayers::leave);
			scene.changed.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			level.getEntitiesOfClass(ItemEntity.class, new AABB(start, start).inflate(EVERYWHERE)).forEach(Entity::discard);
			helper.setTime(time);
			before.restore(world);
		}
	}

	/* Players */

	/** Joins another player in survival, who can be hurt. */
	ServerPlayer join(Vec3 pos, int stage) {
		ServerPlayer joined = joinAnywhere(helper, pos, stage);
		players.add(joined);
		return joined;
	}

	static ServerPlayer joinAnywhere(GameTestHelper helper, Vec3 pos, int stage) {
		ServerPlayer joined = TestPlayers.join(helper,
				new GameProfile(UUID.randomUUID(), "gaunt" + UUID.randomUUID().toString().substring(0, 8)));
		awaken(joined);
		TestPlayers.acceptTeleport(joined);
		TestPlayers.moveTo(joined, pos);
		joined.setYHeadRot(0);
		setStage(joined, stage);
		return joined;
	}

	/** As the client does once it shows the world. Until then nothing can hurt the player. */
	static void awaken(ServerPlayer player) {
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
	}

	static void setStage(ServerPlayer player, int stage) {
		PlayerHorror.set(player, PlayerHorror.get(player).withAdvance(new StageRules.Advance(stage, false)));
	}

	/* Blocks */

	void set(BlockPos pos, Block block) {
		set(pos, block.defaultBlockState());
	}

	/** Changes a block until the scene is over. */
	void set(BlockPos pos, BlockState state) {
		changed.putIfAbsent(pos.immutable(), level.getBlockState(pos));
		level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}

	/* Night-gaunts */

	List<NightGauntEntity> gaunts() {
		return List.copyOf(level.getEntities(ModEntities.NIGHT_GAUNT, new AABB(start, start).inflate(EVERYWHERE),
				gaunt -> !gaunt.isRemoved()));
	}

	NightGauntEntity summon() {
		return summon(player, EldritchHorror.config());
	}

	NightGauntEntity summon(ServerPlayer target, HorrorConfig c) {
		NightGauntEntity gaunt = GauntDirector.summon(target, c);
		helper.assertTrue(gaunt != null, "a night-gaunt should come");
		return gaunt;
	}

	/** Has one come for the player and take them. */
	NightGauntEntity summonAndBeCarried(HorrorConfig c) {
		NightGauntEntity gaunt = summon(player, c);
		helper.assertTrue(passUntil(30, () -> GauntDirector.isCarried(player)), "the player should be taken");
		helper.assertTrue(player.getVehicle() == gaunt, "by the one that came");
		return gaunt;
	}

	/** Lets one tick pass for the night-gaunts and for the players, with a client that says where they look. */
	void tick() {
		for (ServerPlayer present : players) {
			if (!present.isRemoved() && present.isAlive()) {
				present.connection.tick();
				TestPlayers.acceptTeleport(present);
				present.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(present.getYRot(), present.getXRot(),
						false, false));
				GauntDirector.tick(present);
			}
		}
		for (NightGauntEntity gaunt : gaunts()) {
			gaunt.checkDespawn();
			if (!gaunt.isRemoved()) {
				level.tickNonPassenger(gaunt);
			}
		}
	}

	void pass(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tick();
		}
	}

	/** Lets time pass until something is so. False if it is still not after this many seconds. */
	boolean passUntil(int seconds, BooleanSupplier condition) {
		for (int i = 0; i < seconds * TICKS_PER_SECOND; i++) {
			if (condition.getAsBoolean()) {
				return true;
			}
			tick();
		}
		return condition.getAsBoolean();
	}

	/** How high the player's feet are above the ground. */
	double height() {
		return player.getY() - GauntDropPoint.groundHeight(level, player.getX(), player.getY(), player.getZ());
	}

	/** Has the player fall to the ground, as their client would report it. */
	void fall() {
		fall(level, player);
		helper.assertTrue(player.onGround(), "the player should land");
	}

	static void fall(ServerLevel level, ServerPlayer player) {
		double ground = GauntDropPoint.groundHeight(level, player.getX(), player.getY(), player.getZ());
		double speed = 0;
		for (int i = 0; i < 10 * TICKS_PER_SECOND && !player.onGround(); i++) {
			speed = (speed + 0.08) * 0.98;
			player.connection.tick();
			TestPlayers.acceptTeleport(player);
			double y = Math.max(ground, player.getY() - speed);
			player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(), y, player.getZ(),
					y == ground, false));
			// Or the next step would be one too many for a tick.
			player.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE);
			GauntDirector.tick(player);
		}
	}
}
