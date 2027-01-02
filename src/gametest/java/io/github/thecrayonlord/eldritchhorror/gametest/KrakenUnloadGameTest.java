package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of the kraken where the land goes from under it. That takes time, so they run as the game does, tick by tick,
 * and not in the batch of the {@link KrakenScene}s, which let time pass for every encounter there is.
 */
public class KrakenUnloadGameTest {
	private static final int TIMEOUT = 4000;
	private static final int BOAT_LAND = 24;
	private static final int EDGE_LAND = 25;
	private static final int DEPTH = 8;
	private static final int HALF = 7;
	/** So slow that the land is gone long before the boat would be crushed. */
	private static final HorrorConfig C = StrangerScene.configWith("""
			{"krakenMinDepth": 6, "krakenStirSeconds": 1, "krakenRiseSeconds": 20, "krakenGripSeconds": 30,
			"krakenCrushSeconds": 120, "krakenGraceSeconds": 60}""");

	/** A pool of ocean across the eastern edge of a chunk, with a boat just to the west of that edge. */
	private static final class Sea {
		final GameTestHelper helper;
		final ServerLevel level;
		final ChunkPos center;
		final List<ChunkPos> land;
		final Map<BlockPos, BlockState> changed = new HashMap<>();
		final ServerPlayer player;
		BlockPos middle;
		Holder<Biome> biome;
		AbstractBoat boat;
		KrakenAttack attack;

		Sea(GameTestHelper helper, int number) {
			this.helper = helper;
			level = helper.getLevel();
			center = GauntScene.center(helper, number);
			player = TestPlayers.joinFarOff(helper);
			land = TestPlayers.loadLandAround(level, center);
		}

		void assertLoaded() {
			helper.assertTrue(land.stream().allMatch(level::areEntitiesActuallyLoadedAndTicking), "the land should load");
		}

		/** Has the kraken rise round the boat, and the player gone from it to far off, so that the land can unload. */
		void rise() {
			BlockPos ground = BlockPos.containing(GauntScene.start(level, center)).below();
			middle = new BlockPos(center.getMaxBlockX(), ground.getY(), ground.getZ());
			// What a run that failed left here, as the world is kept from one run to the next.
			entities(Entity.class).forEach(Entity::discard);
			BlockPos.betweenClosed(middle.offset(-HALF - 1, -DEPTH, -HALF - 1), middle.offset(HALF + 1, 0, HALF + 1))
					.forEach(pos -> {
						boolean rim = pos.getY() == middle.getY() - DEPTH || Math.abs(pos.getX() - middle.getX()) > HALF
								|| Math.abs(pos.getZ() - middle.getZ()) > HALF;
						changed.put(pos.immutable(), level.getBlockState(pos));
						level.setBlock(pos, (rim ? Blocks.STONE : Blocks.WATER).defaultBlockState(), Block.UPDATE_CLIENTS);
					});
			biome = level.getBiome(middle);
			setBiome(level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_OCEAN));
			boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.EVENT);
			boat.snapTo(Vec3.atBottomCenterOf(middle).add(0, 0.55, 0));
			level.addFreshEntity(boat);
			helper.assertTrue(player.startRiding(boat, true, true), "they should board the boat");
			helper.assertTrue(KrakenDirector.rise(player, C), "the kraken should come");
			attack = KrakenDirector.attacks(level).stream().filter(going -> going.boat() == boat).findFirst().orElseThrow();
			player.stopRiding();
			TestPlayers.moveTo(player, Vec3.atBottomCenterOf(middle).add(-500, 20, 0));
			// Or the land would stay loaded for them.
			level.getChunkSource().move(player);
		}

		void setBiome(Holder<Biome> to) {
			FillBiomeCommand.fill(level, middle.offset(-8, -4, -8), middle.offset(8, 4, 8), to);
		}

		boolean goesOn() {
			return KrakenDirector.attacks(level).contains(attack);
		}

		<T extends Entity> List<T> entities(Class<T> type) {
			return level.getEntitiesOfClass(type, new AABB(middle).inflate(60), entity -> !entity.isRemoved());
		}

		/** Once the land is back. */
		void assertNothingLeft() {
			helper.assertFalse(goesOn(), "it should be over");
			helper.assertValueEqual(entities(KrakenTentacleEntity.class).size(), 0, "tentacles");
			helper.assertValueEqual(entities(KrakenShadowEntity.class).size(), 0, "shadows");
		}

		void cleanUp() {
			if (goesOn()) {
				KrakenDirector.end(attack);
			}
			entities(Entity.class).forEach(Entity::discard);
			changed.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
			setBiome(biome);
			TestPlayers.leave(player);
		}
	}

	@GameTest(maxTicks = TIMEOUT)
	public void endsWhenTheLandUnloadsUnderTheBoat(GameTestHelper helper) {
		Sea sea = new Sea(helper, BOAT_LAND);
		helper.startSequence()
				.thenWaitUntil(sea::assertLoaded)
				.thenExecute(TestPlayers.step(sea::rise, sea.player))
				.thenWaitUntil(() -> helper.assertValueEqual(sea.entities(KrakenTentacleEntity.class).size(),
						C.kraken().tentacles(), "tentacles"))
				.thenExecute(() -> TestPlayers.unloadLandAround(sea.level, sea.center))
				.thenWaitUntil(() -> helper.assertFalse(sea.level.hasChunk(sea.center.x(), sea.center.z()),
						"the land should unload"))
				.thenWaitUntil(() -> helper.assertFalse(sea.goesOn(), "it should be over"))
				.thenExecute(() -> TestPlayers.loadLandAround(sea.level, sea.center))
				.thenWaitUntil(sea::assertLoaded)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertValueEqual(sea.boat.getRemovalReason(), Entity.RemovalReason.UNLOADED_TO_CHUNK,
							"how the boat went");
					sea.assertNothingLeft();
					List<AbstractBoat> boats = sea.entities(AbstractBoat.class);
					helper.assertValueEqual(boats.size(), 1, "boats that came back with the land");
					boats.getFirst().setDeltaMovement(0.3, 0, 0);
				}, sea.player))
				.thenIdle(10)
				.thenExecute(TestPlayers.step(() -> {
					double moved = sea.entities(AbstractBoat.class).getFirst().position()
							.subtract(sea.boat.position()).horizontalDistance();
					helper.assertTrue(moved > 1, "it should be free, but moved " + moved);
					sea.cleanUp();
				}, sea.player))
				.thenSucceed();
	}

	/**
	 * Only the chunks to the east of the boat's unload, with at least one of the tentacles in them. The boat's own
	 * stays, and so does the rest.
	 */
	@GameTest(maxTicks = TIMEOUT)
	public void goesOnWhenTheLandUnloadsUnderATentacle(GameTestHelper helper) {
		Sea sea = new Sea(helper, EDGE_LAND);
		AtomicReference<List<KrakenTentacleEntity>> east = new AtomicReference<>();
		helper.startSequence()
				.thenWaitUntil(sea::assertLoaded)
				.thenExecute(TestPlayers.step(sea::rise, sea.player))
				.thenWaitUntil(() -> helper.assertValueEqual(sea.entities(KrakenTentacleEntity.class).size(),
						C.kraken().tentacles(), "tentacles"))
				.thenExecute(TestPlayers.step(() -> {
					east.set(sea.entities(KrakenTentacleEntity.class).stream()
							.filter(tentacle -> tentacle.chunkPosition().x() > sea.center.x()).toList());
					helper.assertTrue(!east.get().isEmpty() && east.get().size() < C.kraken().tentacles(),
							east.get().size() + " tentacles to the east");
					TestPlayers.holdOnly(sea.level, sea.center);
				}, sea.player))
				.thenWaitUntil(() -> helper.assertFalse(sea.level.hasChunk(sea.center.x() + 1, sea.center.z()),
						"the land to the east should unload"))
				.thenWaitUntil(() -> helper.assertTrue(east.get().stream().allMatch(Entity::isRemoved),
						"the tentacles there should go with it"))
				.thenIdle(60)
				.thenExecute(TestPlayers.step(() -> {
					helper.assertTrue(sea.goesOn(), "the others should hold on");
					helper.assertFalse(sea.boat.isRemoved(), "the boat should be there");
					helper.assertValueEqual(east.get().stream().map(Entity::getRemovalReason).distinct().toList(),
							List.of(Entity.RemovalReason.UNLOADED_TO_CHUNK), "how they went");
					KrakenDirector.end(sea.attack);
					TestPlayers.letGoOfOnly(sea.level, sea.center);
					TestPlayers.loadLandAround(sea.level, sea.center);
				}, sea.player))
				.thenWaitUntil(sea::assertLoaded)
				// For what was left to go down.
				.thenIdle(60)
				.thenExecute(TestPlayers.step(() -> {
					sea.assertNothingLeft();
					sea.cleanUp();
				}, sea.player))
				.thenSucceed();
	}
}
