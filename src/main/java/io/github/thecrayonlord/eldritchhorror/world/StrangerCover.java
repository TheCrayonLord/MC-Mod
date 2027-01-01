package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.CoverGeometry;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Finds places in the world for the stranger to watch from, and tells what a player can see of them. */
public final class StrangerCover {
	/** The heights above its feet, in blocks, that stand for the whole of it. */
	private static final double FEET = 0.1;
	private static final double WAIST = 0.9;
	private static final double HEAD = 1.7;

	/**
	 * A place behind cover.
	 *
	 * @param cover the lower of the two blocks that hide it
	 * @param y the height of its feet, in both spots
	 */
	public record Place(BlockPos cover, CoverGeometry.Spots spots, int y) {
		public Vec3 peek() {
			return new Vec3(spots.peekX(), y, spots.peekZ());
		}

		public Vec3 hide() {
			return new Vec3(spots.hideX(), y, spots.hideZ());
		}
	}

	private StrangerCover() {
	}

	/** A random place, ahead of the player and at the right distance, where it is half hidden from them. */
	public static Optional<Place> findCover(ServerPlayer player, HorrorConfig c) {
		RandomSource random = player.getRandom();
		BlockPos center = player.blockPosition();
		int reach = c.strangerMaxDistance();
		// Columns that can be cover are few, so they are found first and the tries are spent on them alone.
		List<Place> candidates = Util.toShuffledList(
				BlockPos.betweenClosedStream(center.offset(-reach, 0, -reach), center.offset(reach, 0, reach))
						.filter(column -> isAhead(player, column, c))
						.flatMap(column -> behind(player, column, random.nextBoolean()).stream()), random);
		return candidates.stream()
				.limit(c.strangerSearchTries())
				.flatMap(place -> List.of(place, otherSide(player, place)).stream())
				.filter(place -> isHalfHidden(player, place, c))
				.findFirst();
	}

	/** Whether the column is far enough from the player, and near enough to where they look. */
	private static boolean isAhead(ServerPlayer player, BlockPos column, HorrorConfig c) {
		Vec3 toColumn = Vec3.atBottomCenterOf(column).subtract(player.position()).horizontal();
		double distance = toColumn.length();
		if (distance < c.strangerMinDistance() || distance > c.strangerMaxDistance()) {
			return false;
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-toColumn.x, toColumn.z));
		return Mth.degreesDifferenceAbs(player.getYRot(), yaw) <= c.strangerViewAngle();
	}

	/** The place behind this column, if the column stands as cover on the land there. */
	private static Optional<Place> behind(ServerPlayer player, BlockPos column, boolean leftSide) {
		ServerLevel level = player.level();
		CoverGeometry.Spots spots = spotsBehind(player, column, leftSide);
		BlockPos hide = BlockPos.containing(spots.hideX(), column.getY(), spots.hideZ());
		if (!level.isLoaded(hide)) {
			return Optional.empty();
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hide.getX(), hide.getZ());
		Place place = new Place(column.atY(y), spots, y);
		return coverStands(level, place) ? Optional.of(place) : Optional.empty();
	}

	private static Place otherSide(ServerPlayer player, Place place) {
		Place left = new Place(place.cover, spotsBehind(player, place.cover, true), place.y);
		return left.equals(place) ? new Place(place.cover, spotsBehind(player, place.cover, false), place.y) : left;
	}

	private static CoverGeometry.Spots spotsBehind(ServerPlayer player, BlockPos column, boolean leftSide) {
		return CoverGeometry.behind(player.getX(), player.getZ(), column.getX(), column.getZ(), leftSide);
	}

	private static boolean isHalfHidden(ServerPlayer player, Place place, HorrorConfig c) {
		ServerLevel level = player.level();
		return place.peek().closerThan(player.position(), c.strangerMaxDistance())
				&& canStand(level, place.hide())
				&& canStand(level, place.peek())
				&& canSee(player, place.peek(), HEAD)
				&& !canSeeHidingSpot(player, place);
	}

	private static boolean canStand(ServerLevel level, Vec3 feet) {
		BlockPos spot = BlockPos.containing(feet);
		BlockPos floor = spot.below();
		return level.isLoaded(spot)
				&& level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
				&& level.getBlockState(spot).isAir()
				&& level.getBlockState(spot.above()).isAir();
	}

	/** Whether both blocks of the cover are there, whole and not to be seen through. */
	static boolean coverStands(ServerLevel level, Place place) {
		return blocksSight(level, place.cover) && blocksSight(level, place.cover.above());
	}

	private static boolean blocksSight(ServerLevel level, BlockPos pos) {
		return level.isLoaded(pos) && level.getBlockState(pos).isSolidRender();
	}

	/** Whether the player could see any of it in its hiding spot. */
	static boolean canSeeHidingSpot(ServerPlayer player, Place place) {
		Vec3 hide = place.hide();
		return canSee(player, hide, HEAD) || canSee(player, hide, WAIST) || canSee(player, hide, FEET);
	}

	/**
	 * Whether nothing stands between the player's eyes and the point at this height above these feet,
	 * whichever way they look. Glass and the like do not count. False if the land between is not loaded.
	 */
	public static boolean canSee(ServerPlayer player, Vec3 feet, double height) {
		ServerLevel level = player.level();
		Vec3 eyes = player.getEyePosition();
		Vec3 point = feet.add(0, height, 0);
		return isLandLoaded(level, eyes, point)
				&& level.clip(new ClipContext(eyes, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
						CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	/** Following a line of sight through land that is not loaded would load it, and hold up the server. */
	@SuppressWarnings("deprecation")
	private static boolean isLandLoaded(ServerLevel level, Vec3 from, Vec3 to) {
		return level.hasChunksAt(Mth.floor(Math.min(from.x, to.x)), Mth.floor(Math.min(from.z, to.z)),
				Mth.floor(Math.max(from.x, to.x)), Mth.floor(Math.max(from.z, to.z)));
	}

	/** Whether there is a bed, a bell or a place of work that a villager has claimed within this many blocks. */
	public static boolean nearVillage(ServerLevel level, BlockPos pos, int distance) {
		return level.getPoiManager()
				.getInRange(type -> type.is(PoiTypeTags.VILLAGE), pos, distance, PoiManager.Occupancy.IS_OCCUPIED)
				.findAny().isPresent();
	}
}
