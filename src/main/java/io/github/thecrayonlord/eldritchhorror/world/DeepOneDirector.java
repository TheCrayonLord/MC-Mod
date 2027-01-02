package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.DeepOneRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Decides when Deep Ones come ashore for each player and how many, and keeps the grudge that they bear each
 * player for those of them that the player has killed.
 *
 * <p>The time until the next raid on a player, and the grudge, are saved with them. The time stands still while
 * no raid could come.
 */
public final class DeepOneDirector {
	private static final int TICKS_PER_SECOND = 20;
	/** How long what was seen of the shore near a player holds while their countdown runs. */
	private static final int SHORE_TICKS = 20;

	/** Absent until it is first needed. */
	private static final AttachmentType<Countdown> COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("deep_one_countdown"), builder -> builder.persistent(Countdown.CODEC).copyOnDeath());

	/** Absent if there never was one. Read it only through {@link #grudge(ServerPlayer, HorrorConfig)}. */
	private static final AttachmentType<Integer> GRUDGE = AttachmentRegistry.create(
			EldritchHorror.id("deep_one_grudge"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** The index of the last night in which the player killed a Deep One. Absent if there is none. */
	private static final AttachmentType<Long> LAST_KILL_NIGHT = AttachmentRegistry.create(
			EldritchHorror.id("deep_one_last_kill_night"), builder -> builder.persistent(Codec.LONG).copyOnDeath());

	private static final AttachmentType<Shore> SHORE = AttachmentRegistry.create(EldritchHorror.id("deep_one_shore"));

	/**
	 * The time until the next raid. The wait is kept as it was drawn, before any grudge shortens it, so that a
	 * grudge that changes while it runs still tells.
	 */
	private record Countdown(int drawn, int passed) {
		private static final Codec<Countdown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("drawn").forGetter(Countdown::drawn),
				Codec.INT.fieldOf("passed").forGetter(Countdown::passed)
		).apply(instance, Countdown::new));

		private int left(int grudge, HorrorConfig c) {
			return Math.max(0, DeepOneRules.wait(drawn, grudge, c) - passed);
		}
	}

	/** Whether there was shore water near the player when it was last looked for, and for how long that holds. */
	private record Shore(boolean near, int ticksLeft) {
	}

	private DeepOneDirector() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DeepOneDirector::tickAll);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			// For an arrow, this is whoever shot it.
			if (entity instanceof DeepOneEntity && source.getEntity() instanceof ServerPlayer killer) {
				onKill(killer);
			}
		});
	}

	private static void tickAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/* The countdown */

	/** Brings the next raid on the player one tick nearer, if one could come now. */
	public static void tick(ServerPlayer p) {
		tick(p, EldritchHorror.config());
	}

	/** As {@link #tick(ServerPlayer)}, under other settings than those read at startup. */
	public static void tick(ServerPlayer p, HorrorConfig c) {
		// Asked every tick for everyone, so what costs more is looked at only if all else allows a raid.
		if (!isRaidNight(p.level()) || !p.isAlive() || p.isRemoved()) {
			return;
		}
		int stage = GroupStage.effectiveStage(p.level(), p.position(), c);
		if (!mayRaid(p, stage, true, c) || !mayRaid(p, stage, isShoreNear(p, c), c)) {
			return;
		}
		Countdown now = countdown(p, c);
		Countdown next = new Countdown(now.drawn(), now.passed() + 1);
		if (next.left(grudge(p, c), c) > 0) {
			p.setAttached(COUNTDOWN, next);
			return;
		}
		// What is known of the shore may be a second old, and the player far from there by now.
		if (!lookForShore(p, c)) {
			return;
		}
		boolean full = roomNear(p, c) <= 0;
		if (raid(p, stage, c) == 0 && !full) {
			// A grudge shortens this like any other wait.
			setTicksUntilNext(p, c.deepOne().retrySeconds() * TICKS_PER_SECOND);
		} else {
			p.setAttached(COUNTDOWN, draw(p, c));
		}
	}

	/** The ticks until the next raid on the player. Draws them if nothing is saved for this player. */
	public static int ticksUntilNext(ServerPlayer p) {
		return ticksUntilNext(p, EldritchHorror.config());
	}

	/** As {@link #ticksUntilNext(ServerPlayer)}, under other settings than those read at startup. */
	public static int ticksUntilNext(ServerPlayer p, HorrorConfig c) {
		return countdown(p, c).left(grudge(p, c), c);
	}

	/** Sets the wait for a player whom the Deep Ones bear no grudge. A grudge shortens it. */
	public static void setTicksUntilNext(ServerPlayer p, int ticks) {
		p.setAttached(COUNTDOWN, new Countdown(ticks, 0));
	}

	private static Countdown countdown(ServerPlayer p, HorrorConfig c) {
		return p.getAttachedOrCreate(COUNTDOWN, () -> draw(p, c));
	}

	private static Countdown draw(ServerPlayer p, HorrorConfig c) {
		return new Countdown(p.getRandom().nextIntBetweenInclusive(c.deepOne().minSeconds() * TICKS_PER_SECOND,
				c.deepOne().maxSeconds() * TICKS_PER_SECOND), 0);
	}

	/* Whom they come for */

	/** Whether it is a time at which there are Deep Ones. */
	private static boolean isRaidNight(ServerLevel level) {
		return NightTracker.isNight(level) && level.getDifficulty() != Difficulty.PEACEFUL;
	}

	private static boolean mayRaid(ServerPlayer p, int groupStage, boolean nearShore, HorrorConfig c) {
		ServerLevel level = p.level();
		return DeepOneRules.mayRaid(
				groupStage,
				NightTracker.isNight(level),
				level.dimension() == Level.OVERWORLD,
				nearShore,
				p.isCreative() || p.isSpectator(),
				p.isSleeping(),
				GauntDirector.isCarried(p),
				ScreecherDirector.isVisitNear(p),
				level.getDifficulty() == Difficulty.PEACEFUL, c);
	}

	private static boolean isShoreNear(ServerPlayer p, HorrorConfig c) {
		Shore known = p.getAttached(SHORE);
		if (known == null || known.ticksLeft() <= 0) {
			return lookForShore(p, c);
		}
		p.setAttached(SHORE, new Shore(known.near(), known.ticksLeft() - 1));
		return known.near();
	}

	private static boolean lookForShore(ServerPlayer p, HorrorConfig c) {
		boolean near = Shoreline.isNear(p.level(), p.position(), c);
		p.setAttached(SHORE, new Shore(near, SHORE_TICKS - 1));
		return near;
	}

	/* Coming ashore */

	/**
	 * Whether Deep Ones could be sent for this player now, if there is a way ashore. False if it is day or
	 * Peaceful, if the player is dead, in creative, a spectator or outside the Overworld, or if there are as many
	 * near them as there can be.
	 */
	public static boolean canCome(ServerPlayer target) {
		return canCome(target, EldritchHorror.config());
	}

	private static boolean canCome(ServerPlayer target, HorrorConfig c) {
		return ScreecherDirector.isGoodTarget(target) && !target.isCreative() && isRaidNight(target.level())
				&& roomNear(target, c) > 0;
	}

	/**
	 * Sends a group out of the water after this player now, whatever their stage and wherever they shelter.
	 * Returns how many came: 0 if they have no way ashore near the player, or if none {@link #canCome}.
	 */
	public static int raid(ServerPlayer target) {
		return raid(target, EldritchHorror.config());
	}

	/** As {@link #raid(ServerPlayer)}, under other settings than those read at startup. */
	public static int raid(ServerPlayer target, HorrorConfig c) {
		return raid(target, GroupStage.effectiveStage(target.level(), target.position(), c), c);
	}

	private static int raid(ServerPlayer target, int groupStage, HorrorConfig c) {
		if (!canCome(target, c)) {
			return 0;
		}
		ServerLevel level = target.level();
		Optional<BlockPos> entry = Shoreline.findEntry(level, target.position(), c, target.getRandom());
		if (entry.isEmpty()) {
			return 0;
		}
		int size = DeepOneRules.groupSize(groupStage, grudge(target, c), target.getRandom().nextDouble(), c);
		int coming = Math.min(size, roomNear(target, c));
		int came = 0;
		for (BlockPos place : placesAround(target, entry.get(), coming, c)) {
			if (comeOut(target, entry.get(), place)) {
				came++;
			}
		}
		return came;
	}

	/** How many more there can be near the player. */
	private static int roomNear(ServerPlayer p, HorrorConfig c) {
		return c.deepOne().maxNearPlayer() - p.level().getEntities(ModEntities.DEEP_ONE,
				deepOne -> deepOne.isAlive() && countsNear(p, deepOne.position(), c)).size();
	}

	/** Over the land, so that whoever comes up no farther off than this by any measure counts, however deep they begin. */
	private static boolean countsNear(ServerPlayer p, Vec3 pos, HorrorConfig c) {
		return pos.subtract(p.position()).horizontalDistance() <= c.deepOne().capRadius();
	}

	/**
	 * Up to this many places for one each to come out at: the surface of the water around the entry where it is deep
	 * enough for them, nearest first, and where they count towards how many there can be.
	 */
	private static List<BlockPos> placesAround(ServerPlayer target, BlockPos entry, int most, HorrorConfig c) {
		ServerLevel level = target.level();
		List<BlockPos> places = new ArrayList<>();
		BlockPos.breadthFirstTraversal(entry, most, most,
				(pos, neighbours) -> Direction.Plane.HORIZONTAL.forEach(way -> neighbours.accept(pos.relative(way))),
				pos -> {
					if (!level.getWorldBorder().isWithinBounds(pos) || !countsNear(target, startingPoint(pos), c)
							|| Shoreline.surfaceOver(level, pos).filter(pos::equals).isEmpty()) {
						return BlockPos.TraversalNodeStatus.SKIP;
					}
					places.add(pos);
					return BlockPos.TraversalNodeStatus.ACCEPT;
				});
		return places;
	}

	/** Just under the surface. */
	private static Vec3 startingPoint(BlockPos surface) {
		return Vec3.atBottomCenterOf(surface.below());
	}

	private static boolean comeOut(ServerPlayer target, BlockPos homeWater, BlockPos surface) {
		ServerLevel level = target.level();
		DeepOneEntity deepOne = ModEntities.DEEP_ONE.create(level, EntitySpawnReason.EVENT);
		if (deepOne == null) {
			return false;
		}
		deepOne.snapTo(startingPoint(surface));
		deepOne.setHomeWater(homeWater);
		// It may come out farther off than it notices anyone by itself.
		deepOne.setTarget(target);
		return level.addFreshEntity(deepOne);
	}

	/* The grudge */

	/** What the Deep Ones hold against this player, which makes raids on them larger and more frequent. */
	public static int grudge(ServerPlayer p) {
		return grudge(p, EldritchHorror.config());
	}

	/**
	 * As {@link #grudge(ServerPlayer)}, under other settings than those read at startup. What is saved may be over
	 * the limit, if that was higher once.
	 */
	public static int grudge(ServerPlayer p, HorrorConfig c) {
		return Math.clamp(p.getAttachedOrElse(GRUDGE, 0), 0, c.deepOne().grudgeMax());
	}

	public static void setGrudge(ServerPlayer p, int grudge) {
		p.setAttached(GRUDGE, grudge);
	}

	private static void onKill(ServerPlayer killer) {
		HorrorConfig c = EldritchHorror.config();
		setGrudge(killer, DeepOneRules.grudgeAfterKill(grudge(killer, c), c));
		ServerLevel level = killer.level();
		if (NightTracker.isNight(level)) {
			killer.setAttached(LAST_KILL_NIGHT, NightTracker.nightIndex(level));
		}
	}

	/** To be called once when a night is over for a player. */
	static void onNightEnded(ServerPlayer p, long night) {
		Long lastKill = p.getAttached(LAST_KILL_NIGHT);
		setGrudge(p, DeepOneRules.grudgeAfterNight(grudge(p), lastKill != null && lastKill == night));
	}
}
