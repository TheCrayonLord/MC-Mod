package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.GauntRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Decides when night-gaunts come for each player and whom they may take, and sees to it that a player
 * who leaves the game in the grip of one comes back standing on the ground.
 *
 * <p>The time until a player's next night-gaunts is saved with them. It stands still while none could take them.
 */
public final class GauntDirector {
	private static final int TICKS_PER_SECOND = 20;
	/** How many directions are tried for one to come from. */
	private static final int DIRECTIONS = 8;

	/** Ticks until the player's next night-gaunts. Absent until it is first needed. */
	private static final AttachmentType<Integer> COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("gaunt_countdown"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** Present while a night-gaunt carries the player. So what is saved of a player says if they left in its grip. */
	private static final AttachmentType<Boolean> CARRIED = AttachmentRegistry.create(
			EldritchHorror.id("carried_by_gaunt"), builder -> builder.persistent(Codec.BOOL));

	/** Ticks until night-gaunts may take the player again. Absent if they may now. */
	private static final AttachmentType<Integer> GRACE = AttachmentRegistry.create(
			EldritchHorror.id("gaunt_grace"), builder -> builder.copyOnDeath());

	/**
	 * Present while the player falls from the grip of a night-gaunt: the most blocks that the fall counts as,
	 * however far down the ground is. Saved, as the fall is if they leave the game during it.
	 */
	private static final AttachmentType<Integer> FALL_LIMIT = AttachmentRegistry.create(
			EldritchHorror.id("gaunt_fall_limit"), builder -> builder.persistent(Codec.INT));

	private GauntDirector() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GauntDirector::tickAll);
		ServerPlayerEvents.JOIN.register(GauntDirector::setDownIfCarried);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isCarried(player)
						&& (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FLY_INTO_WALL))));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player
						&& (source.is(DamageTypes.FALL) || source.is(DamageTypes.STALAGMITE))
						&& easeLanding(player, source, amount)));
	}

	private static void tickAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/* The countdown */

	/** Brings the player's next night-gaunts one tick nearer, if one could take them now. */
	public static void tick(ServerPlayer p) {
		tick(p, EldritchHorror.config());
	}

	/** As {@link #tick(ServerPlayer)}, under other settings than those read at startup. */
	public static void tick(ServerPlayer p, HorrorConfig c) {
		tickGrace(p);
		tickFall(p);
		if (!mayTake(p, c)) {
			return;
		}
		int left = ticksUntilNext(p) - 1;
		if (left <= 0) {
			int coming = Math.min(GauntRules.howMany(GroupStage.effectiveStage(p.level(), p.position(), c), c),
					c.gauntMaxNearPlayer() - countNear(p, c));
			for (int i = 0; i < coming; i++) {
				summon(p, c);
			}
			left = untilNext(p.getRandom(), c);
		}
		setTicksUntilNext(p, left);
	}

	/** The ticks until the player's next night-gaunts. Draws them if nothing is saved for this player. */
	public static int ticksUntilNext(ServerPlayer p) {
		return p.getAttachedOrCreate(COUNTDOWN, () -> untilNext(p.getRandom(), EldritchHorror.config()));
	}

	public static void setTicksUntilNext(ServerPlayer p, int ticks) {
		p.setAttached(COUNTDOWN, ticks);
	}

	private static int untilNext(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.gauntMinSeconds() * TICKS_PER_SECOND,
				c.gauntMaxSeconds() * TICKS_PER_SECOND);
	}

	/** Those near the player over the land, however high up. */
	private static int countNear(ServerPlayer p, HorrorConfig c) {
		return p.level().getEntities(ModEntities.NIGHT_GAUNT, gaunt -> gaunt.isAlive()
				&& gaunt.position().subtract(p.position()).horizontalDistance() < c.gauntCapRadius()).size();
	}

	/* Whom they take */

	/** Whether a night-gaunt may take this player where they are now. */
	public static boolean mayTake(ServerPlayer p, HorrorConfig c) {
		ServerLevel level = p.level();
		// Asked every tick for everyone, so what is around them is looked at only if all else allows it, and the
		// lanterns last.
		return p.isAlive() && !p.isRemoved() && mayTake(p, true, false, false, c)
				&& NightTracker.hasOpenSky(level, BlockPos.containing(p.getEyePosition()))
				&& mayTake(p, true, WardingLanterns.isNear(level, p.blockPosition(), c.gauntLanternRadius()),
						ScreecherDirector.isVisitNear(p), c);
	}

	private static boolean mayTake(ServerPlayer p, boolean openSky, boolean nearLantern, boolean visitNear,
			HorrorConfig c) {
		ServerLevel level = p.level();
		return GauntRules.mayTake(
				GroupStage.effectiveStage(level, p.position(), c),
				NightTracker.isNight(level),
				level.dimension() == Level.OVERWORLD,
				openSky,
				p.isEyeInFluid(FluidTags.WATER),
				p.isSleeping(),
				p.isFallFlying(),
				p.isCreative() || p.isSpectator(),
				isCarried(p),
				p.hasAttached(GRACE),
				nearLantern,
				visitNear,
				level.getDifficulty() == Difficulty.PEACEFUL, c);
	}

	public static boolean isCarried(ServerPlayer p) {
		return p.getVehicle() instanceof NightGauntEntity;
	}

	/* Coming */

	/**
	 * Has one night-gaunt come for this player, whatever their stage and wherever they shelter; whether it
	 * can take them is another matter. Null if it is day or Peaceful, if the player is dead, a spectator or
	 * outside the Overworld, or if there is no room for it in the sky.
	 */
	public static @Nullable NightGauntEntity summon(ServerPlayer target) {
		return summon(target, EldritchHorror.config());
	}

	/** As {@link #summon(ServerPlayer)}, under other settings than those read at startup. */
	public static @Nullable NightGauntEntity summon(ServerPlayer target, HorrorConfig c) {
		ServerLevel level = target.level();
		if (!ScreecherDirector.isGoodTarget(target) || !NightTracker.isNight(level)) {
			return null;
		}
		// Null in Peaceful.
		NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(level, EntitySpawnReason.EVENT);
		if (gaunt == null || !moveToSky(gaunt, target, c)) {
			return null;
		}
		gaunt.beginHunt(target, c);
		return level.addFreshEntity(gaunt) ? gaunt : null;
	}

	/** Moves it to where it will appear, out of the target's view if it can be. False if there is no place. */
	private static boolean moveToSky(NightGauntEntity gaunt, ServerPlayer target, HorrorConfig c) {
		double turn = target.getRandom().nextDouble() * 2 * Math.PI;
		// Nearer only if no land farther off is loaded.
		List<Vec3> places = Stream.of(c.gauntSpawnDistance(), c.gauntSpawnDistance() / 2)
				.map(distance -> IntStream.range(0, DIRECTIONS)
						.mapToObj(i -> inTheSky(target, turn + i * 2 * Math.PI / DIRECTIONS, distance, c))
						.filter(place -> fits(gaunt, place))
						.toList())
				.filter(found -> !found.isEmpty())
				.findFirst().orElse(List.of());
		Optional<Vec3> place = places.stream().filter(spot -> !isInView(gaunt, spot, target)).findFirst()
				.or(() -> places.stream().findFirst());
		place.ifPresent(spot -> {
			gaunt.snapTo(spot);
			gaunt.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
		});
		return place.isPresent();
	}

	private static Vec3 inTheSky(ServerPlayer target, double angle, int distance, HorrorConfig c) {
		double x = target.getX() + Math.cos(angle) * distance;
		double z = target.getZ() + Math.sin(angle) * distance;
		BlockPos column = BlockPos.containing(x, target.getY(), z);
		int ground = target.level().isLoaded(column)
				? target.level().getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ())
				: target.level().getMinY();
		return new Vec3(x, Math.max(target.getY() + c.gauntSpawnHeight(), ground + c.gauntApproachHeight()), z);
	}

	private static boolean fits(NightGauntEntity gaunt, Vec3 place) {
		ServerLevel level = (ServerLevel) gaunt.level();
		return level.isPositionEntityTicking(BlockPos.containing(place))
				&& level.getWorldBorder().isWithinBounds(place)
				&& level.noBlockCollision(gaunt, gaunt.getDimensions(Pose.STANDING).makeBoundingBox(place));
	}

	/** Whether the target is turned towards this place, by however little, with nothing in between. */
	private static boolean isInView(NightGauntEntity gaunt, Vec3 place, ServerPlayer target) {
		Vec3 eyes = target.getEyePosition();
		Vec3 middle = place.add(0, gaunt.getBbHeight() / 2, 0);
		return target.getViewVector(1).dot(middle.subtract(eyes)) > 0
				&& target.level().clip(new ClipContext(eyes, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
						target)).getType() == HitResult.Type.MISS;
	}

	/* Being taken and let go */

	/** To be called by a night-gaunt as it takes hold of a player. */
	public static void onTaken(ServerPlayer p) {
		p.setAttached(CARRIED, true);
	}

	/** To be called by a night-gaunt whenever it no longer has hold of a player, whatever the cause. */
	public static void onReleased(ServerPlayer p, HorrorConfig c) {
		p.removeAttached(CARRIED);
		p.setAttached(FALL_LIMIT, c.gauntCarryHeight());
		startGrace(p, c);
	}

	private static void startGrace(ServerPlayer p, HorrorConfig c) {
		if (c.gauntGraceSeconds() > 0) {
			p.setAttached(GRACE, c.gauntGraceSeconds() * TICKS_PER_SECOND);
		}
	}

	private static void tickGrace(ServerPlayer p) {
		Integer left = p.getAttached(GRACE);
		if (left != null) {
			p.setAttached(GRACE, left > 1 ? left - 1 : null);
		}
	}

	/** Keeps the fall of a player who was let go from counting as more than its limit, until it is over. */
	private static void tickFall(ServerPlayer p) {
		Integer limit = p.getAttached(FALL_LIMIT);
		if (limit == null) {
			return;
		}
		if (p.onGround() || p.isInWater() || p.isPassenger() || p.isFallFlying() || !p.isAlive()) {
			p.removeAttached(FALL_LIMIT);
		} else {
			p.fallDistance = Math.min(p.fallDistance, limit);
		}
	}

	/**
	 * The last stretch of a fall is counted only as it ends, and can be several blocks, and the tip of a pointed
	 * dripstone makes any fall worse. If the landing is worse than its limit allows, deals what the limit allows in place of it
	 * and returns true.
	 */
	private static boolean easeLanding(ServerPlayer p, DamageSource source, float damage) {
		Integer limit = p.getAttached(FALL_LIMIT);
		if (limit == null) {
			return false;
		}
		float most = Mth.floor((limit - p.getAttributeValue(Attributes.SAFE_FALL_DISTANCE))
				* p.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER));
		if (damage <= most) {
			return false;
		}
		if (most > 0) {
			p.hurtServer(p.level(), source, most);
		}
		return true;
	}

	/* Leaving the game while carried */

	/** A player who was being carried when they, or the server, left the game comes back standing below that place. */
	private static void setDownIfCarried(ServerPlayer p) {
		if (p.removeAttached(CARRIED) == null || !p.isAlive()) {
			return;
		}
		p.resetFallDistance();
		startGrace(p, EldritchHorror.config());
		landingNear(p, EldritchHorror.config()).ifPresentOrElse(
				feet -> {
					p.teleportTo(feet.x, feet.y, feet.z);
					if (isAtSea(p.level(), feet, EldritchHorror.config())) {
						KrakenDirector.startGrace(p, EldritchHorror.config());
					}
				},
				// Nowhere near is safe, so they come back as if from death, but with all they had.
				() -> p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING)));
	}

	/** Whether one who is set down here, on the ground or on the water, is in the deep ocean with no boat. */
	public static boolean isAtSea(ServerLevel level, Vec3 landing, HorrorConfig c) {
		return KrakenDirector.isOnItsWaters(level, landing.add(0, -0.01, 0), c);
	}

	/**
	 * Where there is safe ground and room to stand below the player or, failing that, below the nearest spot to them. On
	 * the deep ocean only if there is no other.
	 */
	private static Optional<Vec3> landingNear(ServerPlayer p, HorrorConfig c) {
		ServerLevel level = p.level();
		int search = c.gauntLandingSearch();
		BlockPos center = p.blockPosition();
		// Unloaded land is never safe, and what is judged reaches two blocks past the search.
		int reach = search + 2;
		for (int x = SectionPos.blockToSectionCoord(center.getX() - reach);
				x <= SectionPos.blockToSectionCoord(center.getX() + reach); x++) {
			for (int z = SectionPos.blockToSectionCoord(center.getZ() - reach);
					z <= SectionPos.blockToSectionCoord(center.getZ() + reach); z++) {
				level.getChunk(x, z);
			}
		}
		Stream<Vec3> columns = BlockPos.betweenClosedStream(center.offset(-search, 0, -search), center.offset(search, 0, search))
				.map(pos -> new Vec3(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5))
				.filter(column -> column.closerThan(p.position(), search))
				.sorted(Comparator.comparingDouble(column -> column.distanceToSqr(p.position())));
		List<Vec3> landings = Stream.concat(Stream.of(p.position()), columns)
				.filter(column -> GauntDropPoint.isSafeBelow(level, column.x, column.y, column.z))
				.map(column -> new Vec3(column.x, GauntDropPoint.groundHeight(level, column.x, column.y, column.z), column.z))
				.filter(feet -> level.noBlockCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(feet)))
				.toList();
		return landings.stream().filter(feet -> !isAtSea(level, feet, c)).findFirst().or(() -> landings.stream().findFirst());
	}
}
