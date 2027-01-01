package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.SanityModel;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.core.StrangerSighting;
import io.github.thecrayonlord.eldritchhorror.core.StrangerSighting.Phase;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Decides when each player sees the stranger, and runs the sighting. It is never an entity on the
 * server: only the client of the player concerned is told of it.
 *
 * <p>A sighting is not saved, only the time until the next one, which stands still during a sighting
 * and while the player is anywhere that the stranger would not come.
 */
public final class StrangerDirector {
	private static final int TICKS_PER_SECOND = 20;
	private static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;

	/** Ticks until the player's next sighting. Absent until it is first needed. */
	private static final AttachmentType<Integer> COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("stranger_countdown"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** Present while the player has a sighting. */
	private static final AttachmentType<Sighting> SIGHTING = AttachmentRegistry.create(
			EldritchHorror.id("stranger_sighting"));

	private static final class Sighting {
		private final StrangerCover.Place place;
		private final StrangerForm form;
		private Phase phase = Phase.PEEKING;
		private int ticksInPhase;
		private int age;

		private Sighting(StrangerCover.Place place, StrangerForm form) {
			this.place = place;
			this.form = form;
		}
	}

	private StrangerDirector() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(StrangerDirector::tickAll);
	}

	private static void tickAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/** Moves the player's sighting forward by one tick or, if they have none, the countdown to the next. */
	public static void tick(ServerPlayer p) {
		tick(p, EldritchHorror.config());
	}

	/** As {@link #tick(ServerPlayer)}, under other settings than those read at startup. */
	public static void tick(ServerPlayer p, HorrorConfig c) {
		Sighting sighting = p.getAttached(SIGHTING);
		if (sighting != null) {
			tickSighting(p, sighting, c);
		} else if (ScreecherDirector.isGoodTarget(p) && !NightTracker.isUnderground(p)) {
			int left = ticksUntilNext(p) - 1;
			if (left <= 0) {
				left = appear(p, c) ? untilNext(p.getRandom(), c) : c.strangerRetrySeconds() * TICKS_PER_SECOND;
			}
			setTicksUntilNext(p, left);
		}
	}

	/* The countdown */

	/** The ticks until the player's next sighting. Draws them if nothing is saved for this player. */
	public static int ticksUntilNext(ServerPlayer p) {
		return p.getAttachedOrCreate(COUNTDOWN, () -> untilNext(p.getRandom(), EldritchHorror.config()));
	}

	public static void setTicksUntilNext(ServerPlayer p, int ticks) {
		p.setAttached(COUNTDOWN, ticks);
	}

	private static int untilNext(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.strangerMinMinutes() * TICKS_PER_MINUTE,
				c.strangerMaxMinutes() * TICKS_PER_MINUTE);
	}

	/* A sighting */

	/**
	 * Has the stranger appear to this player behind cover at once. False if there is no cover for it, or
	 * if they have a sighting already, a visit of the screecher is near them or they are not there to see it.
	 */
	public static boolean appear(ServerPlayer p) {
		return appear(p, EldritchHorror.config());
	}

	private static boolean appear(ServerPlayer p, HorrorConfig c) {
		if (hasSighting(p) || !ScreecherDirector.isGoodTarget(p) || ScreecherDirector.isVisitNear(p)) {
			return false;
		}
		Optional<StrangerCover.Place> place = StrangerCover.findCover(p, c);
		place.ifPresent(found -> {
			Sighting sighting = new Sighting(found, form(p, found.peek(), c));
			p.setAttached(SIGHTING, sighting);
			send(p, sighting, StrangerPayload.APPEAR, c);
		});
		return place.isPresent();
	}

	public static boolean hasSighting(ServerPlayer p) {
		return p.hasAttached(SIGHTING);
	}

	/** Ends the player's sighting at once, if they have one. */
	public static void end(ServerPlayer p) {
		Sighting sighting = p.removeAttached(SIGHTING);
		if (sighting != null) {
			send(p, sighting, StrangerPayload.GONE, EldritchHorror.config());
		}
	}

	private static StrangerForm form(ServerPlayer p, Vec3 pos, HorrorConfig c) {
		ServerLevel level = p.level();
		// The start of the night, which would otherwise count as night and never as dusk.
		boolean dusk = NightTracker.isDusk(level, c.strangerDuskTicks());
		return StrangerForm.choose(NightTracker.isNight(level) && !dusk, dusk,
				StrangerCover.nearVillage(level, BlockPos.containing(pos), c.strangerVillageDistance()),
				SanityModel.tier(PlayerHorror.get(p).sanity(), c), c);
	}

	private static void tickSighting(ServerPlayer p, Sighting s, HorrorConfig c) {
		s.age++;
		s.ticksInPhase++;
		boolean viewerGone = !ScreecherDirector.isGoodTarget(p);
		boolean coverStands = !viewerGone && StrangerCover.coverStands(p.level(), s.place);
		boolean hideSpotInView = coverStands && StrangerCover.canSeeHidingSpot(p, s.place);
		// Cover that the player can see behind is none, even if they are not near enough for it to slip away.
		boolean covered = coverStands && (s.phase == Phase.SLIPPING || !hideSpotInView);

		Phase next = StrangerSighting.next(s.phase, s.ticksInPhase, p.position().distanceTo(s.place.peek()),
				covered, hideSpotInView, viewerGone, s.age, c);
		if (next == s.phase) {
			return;
		}
		boolean slipped = s.phase == Phase.SLIPPING;
		s.phase = next;
		s.ticksInPhase = 0;
		if (next == Phase.SLIPPING) {
			send(p, s, StrangerPayload.SLIP, c);
			return;
		}
		end(p);
		boolean timeUp = s.age >= c.strangerLifetimeSeconds() * TICKS_PER_SECOND;
		if (slipped && coverStands && !timeUp && p.getRandom().nextDouble() < c.strangerLeaveChance()) {
			leavePage(p.level(), s.place.peek());
		}
	}

	private static void leavePage(ServerLevel level, Vec3 pos) {
		int number = level.getRandom().nextIntBetweenInclusive(1, ModItems.TORN_PAGES);
		ItemEntity page = new ItemEntity(level, pos.x, pos.y, pos.z, ModItems.tornPage(number), 0, 0, 0);
		page.setDefaultPickUpDelay();
		level.addFreshEntity(page);
	}

	private static void send(ServerPlayer p, Sighting s, int action, HorrorConfig c) {
		ServerPlayNetworking.send(p, new StrangerPayload(action, s.place.peek(), s.place.hide(),
				s.place.spots().yawToViewer(), s.form.ordinal(), c.strangerSlipTicks()));
	}
}
