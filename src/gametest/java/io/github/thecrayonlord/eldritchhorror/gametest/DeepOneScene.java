package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A night by the water, for tests of the shore and the Deep Ones: a {@link GauntScene} on land that no other
 * test uses, in which water can be dug and time passes for the Deep Ones too. Places are given in blocks from
 * the one that the player stands in, so the ground is at -1.
 */
final class DeepOneScene {
	private static final int LAND = 20;
	private static final double EVERYWHERE = 200;
	static final int GROUND = -1;

	final GauntScene scene;
	final GameTestHelper helper;
	final ServerLevel level;
	final ServerPlayer player;

	private DeepOneScene(GauntScene scene) {
		this.scene = scene;
		this.helper = scene.helper;
		this.level = scene.level;
		this.player = scene.player;
	}

	static void run(GameTestHelper helper, Consumer<DeepOneScene> body) {
		GauntScene.run(helper, LAND, start -> { }, start -> true, scene -> {
			DeepOneScene shore = new DeepOneScene(scene);
			try {
				body.accept(shore);
			} finally {
				shore.deepOnes().forEach(Entity::discard);
				shore.level.getEntitiesOfClass(ExperienceOrb.class, new AABB(scene.start, scene.start).inflate(EVERYWHERE))
						.forEach(Entity::discard);
			}
		});
	}

	/* The land */

	BlockPos at(int x, int y, int z) {
		return BlockPos.containing(scene.start).offset(x, y, z);
	}

	Vec3 spot(int x, int y, int z) {
		return Vec3.atBottomCenterOf(at(x, y, z));
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		BlockPos.betweenClosed(at(x0, y0, z0), at(x1, y1, z1)).forEach(pos -> scene.set(pos, block));
	}

	/** Digs a pool with its surface level with the ground, in a basin of stone. */
	void pool(int x0, int z0, int x1, int z1, int depth) {
		fill(x0 - 1, GROUND - depth, z0 - 1, x1 + 1, GROUND, z1 + 1, Blocks.STONE);
		fill(x0, GROUND - depth + 1, z0, x1, GROUND, z1, Blocks.WATER);
	}

	/** The water of most tests: 21 by 14 blocks and 3 deep, from 8 blocks south of the player. */
	void lake() {
		pool(-10, 8, 10, 21, 3);
	}

	BlockPos lakeWater() {
		return at(0, GROUND, 11);
	}

	/* The Deep Ones */

	/** One in the lake, which is its water. */
	DeepOneEntity inLake() {
		DeepOneEntity deepOne = spawn(Vec3.atBottomCenterOf(lakeWater().below()));
		deepOne.setHomeWater(lakeWater());
		return deepOne;
	}

	/** One that has been told of no water. */
	DeepOneEntity spawn(Vec3 pos) {
		DeepOneEntity deepOne = ModEntities.DEEP_ONE.create(level, EntitySpawnReason.EVENT);
		deepOne.snapTo(pos);
		level.addFreshEntity(deepOne);
		return deepOne;
	}

	List<DeepOneEntity> deepOnes() {
		return List.copyOf(level.getEntities(ModEntities.DEEP_ONE, new AABB(scene.start, scene.start).inflate(EVERYWHERE),
				deepOne -> !deepOne.isRemoved()));
	}

	/* Time */

	void tick() {
		scene.tick();
		for (ServerPlayer present : level.getPlayers(present -> present.position().closerThan(scene.start, EVERYWHERE))) {
			// Counted down where the level ticks its players, which a scene does not. Until then no blow after the first lands.
			present.damageCooldownTime = Math.max(0, present.damageCooldownTime - 1);
		}
		for (DeepOneEntity deepOne : deepOnes()) {
			deepOne.checkDespawn();
			if (!deepOne.isRemoved()) {
				level.tickNonPassenger(deepOne);
			}
		}
	}

	void pass(int seconds) {
		passUntil(seconds, () -> false);
	}

	/** Lets time pass until something is so. False if it is still not after this many seconds. */
	boolean passUntil(int seconds, BooleanSupplier condition) {
		for (int i = 0; i < seconds * GauntScene.TICKS_PER_SECOND; i++) {
			if (condition.getAsBoolean()) {
				return true;
			}
			tick();
		}
		return condition.getAsBoolean();
	}
}
