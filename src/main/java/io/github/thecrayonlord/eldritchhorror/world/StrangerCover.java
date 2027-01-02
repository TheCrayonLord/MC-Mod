package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.CoverGeometry;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import java.util.List;
import java.util.Optional;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Finds places in the world for the stranger to watch from, and tells what a player can see of them. */
public final class StrangerCover {
	/** How far above the ground its feet are looked for, and how far below its full height its head is, in blocks. */
	private static final double FEET = 0.1;
	private static final double HEAD_BELOW_TOP = 0.2;
	/** How far above its feet its chest is, which a window frames when its head is above it. */
	private static final double CHEST = 1.5;
	/** Half of the width that cover is judged by, in blocks: its body, without a hat brim or arms. */
	private static final double HALF_WIDTH = 0.3;

	/**
	 * A place behind cover.
	 *
	 * @param form the form that it is a place for
	 * @param cover the lowest of the blocks that hide it
	 * @param y the height of its feet, in both spots
	 */
	public record Place(StrangerForm form, BlockPos cover, CoverGeometry.Spots spots, int y) {
		public Vec3 peek() {
			return new Vec3(spots.peekX(), y, spots.peekZ());
		}

		public Vec3 hide() {
			return new Vec3(spots.hideX(), y, spots.hideZ());
		}

		/** Its side nearest the cover as it peeks out, which the cover should hide. */
		private Vec3 coveredSide() {
			return peek().add(hide().subtract(peek()).normalize().scale(HALF_WIDTH));
		}

		private double headHeight() {
			return StrangerCover.headHeight(form);
		}
	}

	/**
	 * A place outside a window.
	 *
	 * @param form the form that it is a place for
	 * @param glass the block that it looks in through
	 * @param spot the block that its feet are in
	 * @param yawToPlayer which way it faces to look at the player, in degrees
	 * @param framedHeight how far above its feet the part of it is that the window frames
	 */
	public record Window(StrangerForm form, BlockPos glass, BlockPos spot, float yawToPlayer, double framedHeight) {
		public Vec3 feet() {
			return Vec3.atBottomCenterOf(spot);
		}

		/** The part of it that the player sees through the window. */
		Vec3 framedPart() {
			return feet().add(0, framedHeight, 0);
		}
	}

	private StrangerCover() {
	}

	/** A random place, ahead of the player and at the right distance, where this form is half hidden from them. */
	public static Optional<Place> findCover(ServerPlayer player, StrangerForm form, HorrorConfig c) {
		RandomSource random = player.getRandom();
		BlockPos center = player.blockPosition();
		int reach = c.stranger().maxDistance();
		// Columns that can be cover are few, so they are found first and the tries are spent on them alone.
		List<Place> candidates = Util.toShuffledList(
				BlockPos.betweenClosedStream(center.offset(-reach, 0, -reach), center.offset(reach, 0, reach))
						.filter(column -> isAhead(player, column, c))
						.flatMap(column -> behind(player, form, column, random.nextBoolean()).stream()), random);
		return candidates.stream()
				.limit(c.stranger().searchTries())
				.flatMap(place -> List.of(place, otherSide(player, place)).stream())
				.filter(place -> isHalfHidden(player, place, c))
				.findFirst();
	}

	/** Whether the column is far enough from the player, and near enough to where they look. */
	private static boolean isAhead(ServerPlayer player, BlockPos column, HorrorConfig c) {
		Vec3 toColumn = Vec3.atBottomCenterOf(column).subtract(player.position()).horizontal();
		double distance = toColumn.length();
		if (distance < c.stranger().minDistance() || distance > c.stranger().maxDistance()) {
			return false;
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-toColumn.x, toColumn.z));
		return Mth.degreesDifferenceAbs(player.getYRot(), yaw) <= c.stranger().viewAngle();
	}

	/** The place behind this column, if the column stands as cover for this form on the land there. */
	private static Optional<Place> behind(ServerPlayer player, StrangerForm form, BlockPos column, boolean leftSide) {
		ServerLevel level = player.level();
		CoverGeometry.Spots spots = spotsBehind(player, column, leftSide);
		BlockPos hide = BlockPos.containing(spots.hideX(), column.getY(), spots.hideZ());
		if (!level.isLoaded(hide)) {
			return Optional.empty();
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hide.getX(), hide.getZ());
		Place place = new Place(form, column.atY(y), spots, y);
		return coverStands(level, place) ? Optional.of(place) : Optional.empty();
	}

	private static Place otherSide(ServerPlayer player, Place place) {
		Place left = new Place(place.form, place.cover, spotsBehind(player, place.cover, true), place.y);
		return left.equals(place)
				? new Place(place.form, place.cover, spotsBehind(player, place.cover, false), place.y) : left;
	}

	private static CoverGeometry.Spots spotsBehind(ServerPlayer player, BlockPos column, boolean leftSide) {
		return CoverGeometry.behind(player.getX(), player.getZ(), column.getX(), column.getZ(), leftSide);
	}

	private static boolean isHalfHidden(ServerPlayer player, Place place, HorrorConfig c) {
		ServerLevel level = player.level();
		return place.peek().closerThan(player.position(), c.stranger().maxDistance())
				&& canStand(level, place.form, place.hide())
				&& canStand(level, place.form, place.peek())
				&& canSee(player, place.peek(), place.headHeight())
				&& !isBodyExposed(player, place)
				&& !canSeeHidingSpot(player, place);
	}

	/** How many whole blocks this form is tall: the cover and the air that it needs. */
	private static int blocksTall(StrangerForm form) {
		return (int) Math.ceil(form.height());
	}

	private static double headHeight(StrangerForm form) {
		return form.height() - HEAD_BELOW_TOP;
	}

	private static boolean canStand(ServerLevel level, StrangerForm form, Vec3 feet) {
		BlockPos spot = BlockPos.containing(feet);
		BlockPos floor = spot.below();
		return level.isLoaded(spot)
				&& level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
				&& IntStream.range(0, blocksTall(form)).allMatch(up -> level.getBlockState(spot.above(up)).isAir());
	}

	/** Whether cover as tall as the stranger is there, each block whole and not to be seen through. */
	static boolean coverStands(ServerLevel level, Place place) {
		return IntStream.range(0, blocksTall(place.form)).allMatch(up -> blocksSight(level, place.cover.above(up)));
	}

	private static boolean blocksSight(ServerLevel level, BlockPos pos) {
		return level.isLoaded(pos) && level.getBlockState(pos).isSolidRender();
	}

	/** Whether the player could see, as it peeks out, the side of it that the cover should hide. */
	static boolean isBodyExposed(ServerPlayer player, Place place) {
		Vec3 side = place.coveredSide();
		return canSee(player, side, place.headHeight()) || canSee(player, side, place.form.height() / 2);
	}

	/** Whether the player could see any of it in its hiding spot. */
	static boolean canSeeHidingSpot(ServerPlayer player, Place place) {
		Vec3 hide = place.hide();
		return canSee(player, hide, place.headHeight())
				|| canSee(player, hide, place.form.height() / 2)
				|| canSee(player, hide, FEET);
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

	/* Windows */

	/** A random window near the player, who is indoors, with room for this form to stand outside and look in at them. */
	public static Optional<Window> findWindow(ServerPlayer player, StrangerForm form, HorrorConfig c) {
		ServerLevel level = player.level();
		if (!isIndoors(player)) {
			return Optional.empty();
		}
		BlockPos eyes = BlockPos.containing(player.getEyePosition());
		int reach = c.stranger().windowReach();
		List<BlockPos> panes = Util.toShuffledList(
				BlockPos.betweenClosedStream(eyes.offset(-reach, -1, -reach), eyes.offset(reach, 1, reach))
						.filter(pos -> Vec3.atCenterOf(pos).closerThan(player.getEyePosition(), reach))
						.filter(pos -> isGlass(level, pos))
						.map(BlockPos::immutable), player.getRandom());
		return panes.stream()
				.filter(glass -> canSee(player, Vec3.atCenterOf(glass), 0))
				.flatMap(glass -> outside(player, form, glass, c))
				.findFirst();
	}

	/** Whether there is a roof of any kind over the player. */
	static boolean isIndoors(ServerPlayer player) {
		return !NightTracker.hasOpenSky(player.level(), BlockPos.containing(player.getEyePosition()));
	}

	/** The places just beyond this glass, away from the player, where this form can stand and be seen. */
	private static Stream<Window> outside(ServerPlayer player, StrangerForm form, BlockPos glass, HorrorConfig c) {
		ServerLevel level = player.level();
		Vec3 toGlass = Vec3.atCenterOf(glass).subtract(player.position());
		return Direction.Plane.HORIZONTAL.stream()
				.filter(away -> away.getStepX() * toGlass.x + away.getStepZ() * toGlass.z > 0)
				.map(away -> glass.relative(away).below())
				.filter(spot -> canStand(level, form, Vec3.atBottomCenterOf(spot)) && NightTracker.hasOpenSky(level, spot))
				// Any nearer and it would be gone as soon as it came.
				.filter(spot -> Vec3.atBottomCenterOf(spot).distanceTo(player.position()) > c.stranger().windowVanishDistance())
				.flatMap(spot -> framed(player, form, glass, spot).stream())
				.filter(window -> !isInTheOpen(player, window));
	}

	/** The window with whichever of its head and its chest the player can see there, if either. */
	private static Optional<Window> framed(ServerPlayer player, StrangerForm form, BlockPos glass, BlockPos spot) {
		Vec3 feet = Vec3.atBottomCenterOf(spot);
		// A yaw of 0 faces +Z, and of 90 faces -X.
		float yaw = (float) Math.toDegrees(Math.atan2(feet.x - player.getX(), player.getZ() - feet.z));
		return DoubleStream.of(headHeight(form), CHEST)
				.filter(height -> canSee(player, feet, height))
				.mapToObj(height -> new Window(form, glass, spot, yaw, height))
				.findFirst();
	}

	private static boolean isGlass(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		return state.is(ConventionalBlockTags.GLASS_BLOCKS) || state.is(ConventionalBlockTags.GLASS_PANES);
	}

	/** Whether the glass is there, and the place outside it where the stranger stands. */
	static boolean windowStands(ServerLevel level, Window window) {
		return isGlass(level, window.glass) && canStand(level, window.form, window.feet());
	}

	/** Whether the player could see the part of it that the window framed as it came. */
	static boolean isInView(ServerPlayer player, Window window) {
		return canSee(player, window.feet(), window.framedHeight);
	}

	/** Whether the player could see any of it with no glass between, as from a doorway or from outside. */
	static boolean isInTheOpen(ServerPlayer player, Window window) {
		Vec3 feet = window.feet();
		Vec3 toPlayer = player.position().subtract(feet).horizontal().normalize();
		Vec3 toSide = new Vec3(-toPlayer.z, 0, toPlayer.x).scale(window.form.halfWidth());
		return Stream.of(feet, feet.add(toSide), feet.subtract(toSide))
				.anyMatch(line -> heightsUpTo(window.form.height())
						.anyMatch(height -> canSee(player, line, height)
								&& !isGlassBetween(player, line.add(0, height, 0))));
	}

	/** Heights from its feet to this one, evenly spread and no more than half a block apart. */
	private static DoubleStream heightsUpTo(double top) {
		int steps = (int) Math.ceil((top - FEET) * 2);
		return IntStream.rangeClosed(0, steps).mapToDouble(step -> Mth.lerp((double) step / steps, FEET, top));
	}

	/** Only for a point that {@link #canSee} has found in sight, as the land between is then loaded. */
	private static boolean isGlassBetween(ServerPlayer player, Vec3 point) {
		ServerLevel level = player.level();
		return BlockGetter.<Boolean, ServerLevel>traverseBlocks(player.getEyePosition(), point, level,
				(land, pos) -> isGlass(land, pos) ? true : null, land -> false);
	}

	/** Whether there is a bed, a bell or a place of work that a villager has claimed within this many blocks. */
	public static boolean nearVillage(ServerLevel level, BlockPos pos, int distance) {
		return level.getPoiManager()
				.getInRange(type -> type.is(PoiTypeTags.VILLAGE), pos, distance, PoiManager.Occupancy.IS_OCCUPIED)
				.findAny().isPresent();
	}
}
