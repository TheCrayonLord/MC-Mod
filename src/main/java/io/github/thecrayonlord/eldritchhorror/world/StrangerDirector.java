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

	private abstract static sealed class Sighting {
		/** What was sent as it began. All that is sent later differs from it in the action alone. */
		final StrangerPayload appearance;
		int age;

		private Sighting(StrangerPayload appearance) {
			this.appearance = appearance;
		}
	}

	private static final class BehindCover extends Sighting {
		private final StrangerCover.Place place;
		private Phase phase = Phase.PEEKING;
		private int ticksInPhase;

		private BehindCover(StrangerCover.Place place, HorrorConfig c) {
			super(new StrangerPayload(StrangerPayload.APPEAR, place.peek(), place.hide(), place.spots().yawToViewer(),
					place.form().ordinal(), c.stranger().slipTicks()));
			this.place = place;
		}
	}

	private static final class AtWindow extends Sighting {
		private final StrangerCover.Window window;
		private boolean wasSeen;

		private AtWindow(StrangerCover.Window window, HorrorConfig c) {
			super(new StrangerPayload(StrangerPayload.APPEAR, window.feet(), window.feet(), window.yawToPlayer(),
					window.form().ordinal(), c.stranger().slipTicks()));
			this.window = window;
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
				left = fallDue(p, c, p.getRandom()) ? untilNext(p.getRandom(), c)
						: c.stranger().retrySeconds() * TICKS_PER_SECOND;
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
		return random.nextIntBetweenInclusive(c.stranger().minMinutes() * TICKS_PER_MINUTE,
				c.stranger().maxMinutes() * TICKS_PER_MINUTE);
	}

	/* A sighting */

	/**
	 * Has the stranger appear to this player behind cover at once. False if there is no cover for it, if
	 * they have a sighting already, or if {@link #canCome} is false. Unlike the countdown, this does not
	 * require the player to be on the surface, and nor does the command that uses it.
	 */
	public static boolean appear(ServerPlayer p) {
		return appear(p, EldritchHorror.config());
	}

	/** Has the stranger look in at this player's window at once. False as for {@link #appear}, but for want of a window. */
	public static boolean appearAtWindow(ServerPlayer p) {
		HorrorConfig c = EldritchHorror.config();
		return mayBegin(p) && begin(p, StrangerCover.findWindow(p, form(p, c), c).map(window -> new AtWindow(window, c)));
	}

	private static boolean appear(ServerPlayer p, HorrorConfig c) {
		return mayBegin(p) && begin(p, behindCover(p, form(p, c), c));
	}

	/**
	 * What happens when the countdown ends: if the player has a window, the stranger comes to it by chance
	 * or for want of cover, and otherwise behind cover. False if there is no place for it, or if it would
	 * not come. {@code random} decides the chance alone.
	 */
	public static boolean fallDue(ServerPlayer p, HorrorConfig c, RandomSource random) {
		if (!mayBegin(p)) {
			return false;
		}
		StrangerForm form = form(p, c);
		Optional<Sighting> atWindow = StrangerCover.findWindow(p, form, c).map(window -> new AtWindow(window, c));
		if (atWindow.isPresent() && random.nextDouble() < c.stranger().windowChance()) {
			return begin(p, atWindow);
		}
		return begin(p, behindCover(p, form, c).or(() -> atWindow));
	}

	private static Optional<Sighting> behindCover(ServerPlayer p, StrangerForm form, HorrorConfig c) {
		return StrangerCover.findCover(p, form, c).map(place -> new BehindCover(place, c));
	}

	private static boolean mayBegin(ServerPlayer p) {
		return !hasSighting(p) && canCome(p);
	}

	private static boolean begin(ServerPlayer p, Optional<? extends Sighting> found) {
		found.ifPresent(sighting -> {
			p.setAttached(SIGHTING, sighting);
			send(p, sighting, StrangerPayload.APPEAR);
		});
		return found.isPresent();
	}

	/**
	 * Whether the player is alive and about in the Overworld, with no visit of the screecher near them and no
	 * night-gaunt carrying them.
	 */
	public static boolean canCome(ServerPlayer p) {
		return ScreecherDirector.isGoodTarget(p) && !ScreecherDirector.isVisitNear(p) && !GauntDirector.isCarried(p);
	}

	public static boolean hasSighting(ServerPlayer p) {
		return p.hasAttached(SIGHTING);
	}

	/** Ends the player's sighting at once, if they have one. */
	public static void end(ServerPlayer p) {
		Sighting sighting = p.removeAttached(SIGHTING);
		if (sighting != null) {
			send(p, sighting, StrangerPayload.GONE);
		}
	}

	/**
	 * Chosen before the place, as a taller form needs taller cover. So the village is one near the player,
	 * and the land is that where they stand.
	 */
	private static StrangerForm form(ServerPlayer p, HorrorConfig c) {
		ServerLevel level = p.level();
		// The start of the night, which would otherwise count as night and never as dusk.
		boolean dusk = NightTracker.isDusk(level, c.stranger().duskTicks());
		return StrangerForm.choose(NightTracker.isNight(level) && !dusk, dusk,
				StrangerCover.nearVillage(level, p.blockPosition(), c.stranger().villageDistance()),
				SanityModel.tier(PlayerHorror.get(p).sanity(), c), Lands.strangerPlace(p, c), c);
	}

	private static void tickSighting(ServerPlayer p, Sighting sighting, HorrorConfig c) {
		sighting.age++;
		switch (sighting) {
			case BehindCover s -> tickBehindCover(p, s, c);
			case AtWindow s -> tickAtWindow(p, s, c);
		}
	}

	private static void tickAtWindow(ServerPlayer p, AtWindow s, HorrorConfig c) {
		boolean viewerGone = !canCome(p);
		// A window that the player has come out from behind, or can see round, is none: it would be seen in the open.
		boolean windowStands = !viewerGone && StrangerCover.windowStands(p.level(), s.window)
				&& StrangerCover.isIndoors(p) && !StrangerCover.isInTheOpen(p, s.window);
		boolean inView = windowStands && StrangerCover.isInView(p, s.window);
		s.wasSeen |= inView && isLookingAt(p, s.window.framedPart(), c.stranger().seenAngle());
		if (StrangerSighting.nextAtWindow(s.age, p.position().distanceTo(s.window.feet()), windowStands, inView,
				s.wasSeen, viewerGone, c) == Phase.GONE) {
			end(p);
		}
	}

	/** Whether the player looks within this many degrees of the point. */
	private static boolean isLookingAt(ServerPlayer p, Vec3 point, int degrees) {
		Vec3 toPoint = point.subtract(p.getEyePosition()).normalize();
		return p.getLookAngle().dot(toPoint) >= Math.cos(Math.toRadians(degrees));
	}

	private static void tickBehindCover(ServerPlayer p, BehindCover s, HorrorConfig c) {
		s.ticksInPhase++;
		// A viewer whom the screecher is near, or a night-gaunt carries, is as good as gone.
		boolean viewerGone = !canCome(p);
		boolean coverStands = !viewerGone && StrangerCover.coverStands(p.level(), s.place);
		boolean hideSpotInView = coverStands && StrangerCover.canSeeHidingSpot(p, s.place);
		boolean bodyExposed = coverStands && StrangerCover.isBodyExposed(p, s.place);
		// Cover that the player can see right behind is none, and there is nowhere for it to slip to.
		boolean covered = coverStands && (s.phase == Phase.SLIPPING || !hideSpotInView);

		double distance = p.position().distanceTo(s.place.peek());
		Phase next = StrangerSighting.next(s.phase, s.ticksInPhase, distance, covered, bodyExposed, hideSpotInView,
				viewerGone, s.age, c);
		if (next == s.phase) {
			return;
		}
		boolean slipped = s.phase == Phase.SLIPPING;
		s.phase = next;
		s.ticksInPhase = 0;
		if (next == Phase.SLIPPING) {
			send(p, s, StrangerPayload.SLIP);
			return;
		}
		end(p);
		boolean cutShort = !coverStands || distance <= c.stranger().vanishDistance()
				|| s.age >= c.stranger().lifetimeSeconds() * TICKS_PER_SECOND;
		if (slipped && !cutShort && p.getRandom().nextDouble() < c.stranger().leaveChance()) {
			leavePage(p.level(), s.place.peek());
		}
	}

	private static void leavePage(ServerLevel level, Vec3 pos) {
		int number = level.getRandom().nextIntBetweenInclusive(1, ModItems.TORN_PAGES);
		ItemEntity page = new ItemEntity(level, pos.x, pos.y, pos.z, ModItems.tornPage(number), 0, 0, 0);
		page.setDefaultPickUpDelay();
		level.addFreshEntity(page);
	}

	private static void send(ServerPlayer p, Sighting s, int action) {
		StrangerPayload a = s.appearance;
		ServerPlayNetworking.send(p, new StrangerPayload(action, a.peek(), a.hide(), a.yaw(), a.form(), a.slipTicks()));
	}
}
