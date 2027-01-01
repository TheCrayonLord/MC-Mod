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
	/** The wait before a raid that found no way ashore is tried again. A grudge shortens it like any other. */
	private static final int RETRY_TICKS = 10 * TICKS_PER_SECOND;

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
		if (!mayRaid(p, c)) {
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
		if (raid(p, c) == 0 && !full) {
			setTicksUntilNext(p, RETRY_TICKS);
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
		return new Countdown(p.getRandom().nextIntBetweenInclusive(c.deepOneMinSeconds() * TICKS_PER_SECOND,
				c.deepOneMaxSeconds() * TICKS_PER_SECOND), 0);
	}

	/* Whom they come for */

	private static boolean mayRaid(ServerPlayer p, HorrorConfig c) {
		// Asked every tick for everyone, so the shore is looked for only if all else allows a raid.
		return p.isAlive() && !p.isRemoved() && mayRaid(p, true, c) && mayRaid(p, isShoreNear(p, c), c);
	}

	private static boolean mayRaid(ServerPlayer p, boolean nearShore, HorrorConfig c) {
		ServerLevel level = p.level();
		return DeepOneRules.mayRaid(
				GroupStage.effectiveStage(level, p.position(), c),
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
	 * Peaceful, if the player is dead, a spectator or outside the Overworld, or if there are as many near them as
	 * there can be.
	 */
	public static boolean canCome(ServerPlayer target) {
		return canCome(target, EldritchHorror.config());
	}

	private static boolean canCome(ServerPlayer target, HorrorConfig c) {
		ServerLevel level = target.level();
		return ScreecherDirector.isGoodTarget(target) && NightTracker.isNight(level)
				&& level.getDifficulty() != Difficulty.PEACEFUL && roomNear(target, c) > 0;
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
		if (!canCome(target, c)) {
			return 0;
		}
		ServerLevel level = target.level();
		Optional<BlockPos> entry = Shoreline.findEntry(level, target.position(), c, target.getRandom());
		if (entry.isEmpty()) {
			return 0;
		}
		int size = DeepOneRules.groupSize(GroupStage.effectiveStage(level, target.position(), c), grudge(target, c),
				target.getRandom().nextDouble(), c);
		int coming = Math.min(size, roomNear(target, c));
		List<BlockPos> places = waterAround(level, entry.get(), coming);
		int came = 0;
		for (int i = 0; i < coming; i++) {
			// In water with fewer places than that, some have to share one.
			if (comeOut(target, entry.get(), places.get(i % places.size()))) {
				came++;
			}
		}
		return came;
	}

	/** How many more there can be near the player. */
	private static int roomNear(ServerPlayer p, HorrorConfig c) {
		return c.deepOneMaxNearPlayer() - p.level().getEntities(ModEntities.DEEP_ONE,
				deepOne -> deepOne.isAlive() && deepOne.closerThan(p, c.deepOneCapRadius())).size();
	}

	/** Up to this many places at the surface of one body of water that is deep enough for them, nearest first. */
	private static List<BlockPos> waterAround(ServerLevel level, BlockPos entry, int most) {
		List<BlockPos> places = new ArrayList<>();
		BlockPos.breadthFirstTraversal(entry, most, most,
				(pos, neighbours) -> Direction.Plane.HORIZONTAL.forEach(way -> neighbours.accept(pos.relative(way))),
				pos -> {
					if (!level.getWorldBorder().isWithinBounds(pos)
							|| Shoreline.surfaceOver(level, pos).filter(pos::equals).isEmpty()) {
						return BlockPos.TraversalNodeStatus.SKIP;
					}
					places.add(pos);
					return BlockPos.TraversalNodeStatus.ACCEPT;
				});
		return places;
	}

	private static boolean comeOut(ServerPlayer target, BlockPos homeWater, BlockPos surface) {
		ServerLevel level = target.level();
		DeepOneEntity deepOne = ModEntities.DEEP_ONE.create(level, EntitySpawnReason.EVENT);
		if (deepOne == null) {
			return false;
		}
		deepOne.snapTo(Vec3.atBottomCenterOf(surface.below()));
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
		return Math.clamp(p.getAttachedOrElse(GRUDGE, 0), 0, c.deepOneGrudgeMax());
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
