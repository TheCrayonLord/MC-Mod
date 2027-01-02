package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** Finds places for a screecher to appear: solid ground with room for it. */
public final class ScreecherSpawnPoint {
	private ScreecherSpawnPoint() {
	}

	/**
	 * Moves the screecher to solid ground with room for it, as near as there is to the spawn distance
	 * from its target in this level direction. A place that the target cannot see comes before
	 * any that they can. False, with the screecher left anywhere, if there is no place at all.
	 */
	public static boolean moveTo(ScreecherEntity screecher, ServerPlayer target, Vec3 direction) {
		HorrorConfig c = EldritchHorror.config();
		int distance = c.screecher().spawnDistance();
		int radius = c.screecher().spawnSearchRadius();
		Optional<Vec3> feet = places(screecher, target, direction, distance, radius)
				.filter(place -> !isInView(screecher, place, target))
				.findFirst()
				.or(() -> places(screecher, target, direction, distance, radius).findFirst());
		feet.ifPresent(place -> {
			screecher.snapTo(place);
			screecher.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
		});
		return feet.isPresent();
	}

	/**
	 * A place in a random direction and at a random distance within these limits, to the side of the
	 * player or behind them, whether or not they look up or down. Empty if the search finds none.
	 */
	public static Optional<Vec3> besideOrBehind(ServerPlayer player, int minDistance, int maxDistance) {
		RandomSource random = player.getRandom();
		Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
		Vec3 direction = Vec3.directionFromRotation(0, player.getYRot() + 90 + 180 * random.nextFloat());
		int distance = random.nextIntBetweenInclusive(minDistance, maxDistance);
		return places(null, player, direction, distance, maxDistance - minDistance)
				.filter(feet -> {
					Vec3 toPlace = feet.subtract(player.position());
					double away = toPlace.length();
					return away >= minDistance && away <= maxDistance && ahead.dot(toPlace) <= 0;
				})
				.findFirst();
	}

	/**
	 * Every place for its feet within the search radius of the one at this distance and in this level
	 * direction from the player, the nearest to that one first. Found one at a time, as needed. There
	 * can be leaves in the way of a real screecher, which passes through them, but not if it is null.
	 */
	private static Stream<Vec3> places(@Nullable ScreecherEntity screecher, ServerPlayer player, Vec3 direction,
			int distance, int searchRadius) {
		ServerLevel level = player.level();
		BlockPos ideal = BlockPos.containing(player.position().add(direction.scale(distance)));
		double farthest = distance + searchRadius;
		return columnsAround(ideal, searchRadius).stream()
				.filter(column -> level.isPositionEntityTicking(column))
				.flatMap(column -> IntStream.of(floorsToTry(player, column, farthest))
						.mapToObj(y -> Vec3.atBottomCenterOf(column.atY(y))))
				.filter(feet -> feet.distanceTo(player.position()) <= farthest && fits(screecher, level, feet));
	}

	/** One position for each column of blocks this near, the nearest first. */
	private static List<BlockPos> columnsAround(BlockPos center, int radius) {
		return BlockPos.betweenClosedStream(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))
				.map(BlockPos::immutable)
				.filter(pos -> pos.distSqr(center) <= (double) radius * radius)
				.sorted(Comparator.comparingDouble(pos -> pos.distSqr(center)))
				.toList();
	}

	/**
	 * The heights in this column at which there may be a floor. For a target underground, or in a dimension
	 * with a roof, that is any in reach, from their own height outwards; for any other, only the top of the land.
	 */
	private static int[] floorsToTry(ServerPlayer target, BlockPos column, double farthest) {
		ServerLevel level = target.level();
		if (!NightTracker.isUnderground(target) && !level.dimensionType().hasCeiling()) {
			return new int[] {level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ())};
		}
		int ownHeight = target.getBlockY();
		return IntStream.rangeClosed(0, (int) farthest)
				.flatMap(off -> off == 0 ? IntStream.of(ownHeight) : IntStream.of(ownHeight + off, ownHeight - off))
				.filter(y -> !level.isOutsideBuildHeight(y))
				.toArray();
	}

	/** Whether this screecher, or any if it is null, can stand in that place. */
	private static boolean fits(@Nullable ScreecherEntity screecher, ServerLevel level, Vec3 feet) {
		BlockPos spot = BlockPos.containing(feet);
		BlockPos floor = spot.below();
		CollisionContext own = screecher == null ? CollisionContext.empty() : CollisionContext.of(screecher);
		// The quick checks first, as in solid rock there are a great many places to rule out.
		if (!level.getBlockState(spot).getCollisionShape(level, spot, own).isEmpty()
				|| !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
			return false;
		}
		AABB body = ModEntities.SCREECHER.getDimensions().makeBoundingBox(feet);
		return level.noBlockCollision(screecher, body) && level.noEntityCollision(screecher, body)
				&& level.noBorderCollision(feet.x, feet.z, body) && !level.containsAnyLiquid(body);
	}

	/**
	 * Moves the screecher to this place, and says whether the target is turned towards it, by however
	 * little, with nothing in between.
	 */
	private static boolean isInView(ScreecherEntity screecher, Vec3 feet, ServerPlayer target) {
		screecher.snapTo(feet);
		Vec3 toScreecher = screecher.getEyePosition().subtract(target.getEyePosition());
		return target.getViewVector(1).dot(toScreecher) > 0 && screecher.isInSightOf(target);
	}
}
