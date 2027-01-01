package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Decides when the kraken comes for the boat that a player is in, and keeps the encounters that are going on.
 *
 * <p>The time afloat until a player's next encounter is saved with them, and so is the time for which they are left
 * alone after one. The encounters themselves are not.
 */
public final class KrakenDirector {
	private static final int TICKS_PER_SECOND = 20;

	/** Ticks until the player's next encounter. Absent until it is first needed. */
	private static final AttachmentType<Integer> COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("kraken_countdown"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** Ticks for which the player is still left alone. Absent if they are not. */
	private static final AttachmentType<Integer> GRACE = AttachmentRegistry.create(
			EldritchHorror.id("kraken_grace"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** The encounters in a dimension. Kept with it, so they go when it does. */
	private static final AttachmentType<List<KrakenAttack>> ATTACKS = AttachmentRegistry.create(
			EldritchHorror.id("kraken_attacks"));

	private KrakenDirector() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KrakenDirector::tickAll);
		// After the boats have moved, and before the game takes note of where each rider's vehicle is.
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.tickRateManager().runsNormally()) {
				tickAttacks(level);
			}
		});
		// Before they are saved. By the time the encounter is seen to have lost them, they have gone.
		ServerPlayerEvents.LEAVE.register(p -> attacks(p.level()).forEach(attack -> attack.onLeave(p)));
	}

	private static void tickAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/* The countdown */

	/** Brings the player's next encounter one tick nearer, if the kraken could come for them now. */
	public static void tick(ServerPlayer p) {
		HorrorConfig c = EldritchHorror.config();
		tickGrace(p);
		if (!mayCome(p, c)) {
			return;
		}
		int left = ticksUntilNext(p) - 1;
		if (left <= 0) {
			begin(p, c);
			left = untilNext(p.getRandom(), c);
		}
		setTicksUntilNext(p, left);
	}

	/** The ticks afloat until the player's next encounter. Draws them if nothing is saved for this player. */
	public static int ticksUntilNext(ServerPlayer p) {
		return p.getAttachedOrCreate(COUNTDOWN, () -> untilNext(p.getRandom(), EldritchHorror.config()));
	}

	public static void setTicksUntilNext(ServerPlayer p, int ticks) {
		p.setAttached(COUNTDOWN, ticks);
	}

	private static int untilNext(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.krakenMinSeconds() * TICKS_PER_SECOND,
				c.krakenMaxSeconds() * TICKS_PER_SECOND);
	}

	/* The grace after an encounter */

	/** For how many more ticks the player is left alone after an encounter. 0 if they are not. */
	public static int graceLeft(ServerPlayer p) {
		return p.getAttachedOrElse(GRACE, 0);
	}

	static void startGrace(ServerPlayer p, HorrorConfig c) {
		if (c.krakenGraceSeconds() > 0) {
			p.setAttached(GRACE, c.krakenGraceSeconds() * TICKS_PER_SECOND);
		}
	}

	private static void tickGrace(ServerPlayer p) {
		Integer left = p.getAttached(GRACE);
		if (left != null) {
			p.setAttached(GRACE, left > 1 ? left - 1 : null);
		}
	}

	/* Whom it comes for */

	private static boolean mayCome(ServerPlayer p, HorrorConfig c) {
		return p.isAlive() && mayCome(p, graceLeft(p) > 0, p.isCreative() || p.isSpectator(), c);
	}

	private static boolean mayCome(ServerPlayer p, boolean inGrace, boolean creativeOrSpectator, HorrorConfig c) {
		// Asked every tick for everyone, so the encounters are looked at only for those in a boat.
		return p.getVehicle() instanceof AbstractBoat boat && mayCome(p, inGrace, nearest(p.level(), boat.position(), c)
				.isPresent(), creativeOrSpectator, p.level().getDifficulty() == Difficulty.PEACEFUL, c);
	}

	private static boolean mayCome(ServerPlayer p, boolean inGrace, boolean encounterNear, boolean creativeOrSpectator,
			boolean peaceful, HorrorConfig c) {
		ServerLevel level = p.level();
		return p.getVehicle() instanceof AbstractBoat boat && !boat.isRemoved() && KrakenRules.mayCome(true,
				level.dimension() == Level.OVERWORLD,
				DeepWater.isOcean(level, boat.blockPosition()),
				DeepWater.depthBelow(level, boat.getX(), boat.getY(), boat.getZ(), c.krakenMinDepth()),
				inGrace, encounterNear, creativeOrSpectator, peaceful, c);
	}

	/** Whether the player is in a boat where the kraken comes, whatever else may keep it from coming now. */
	public static boolean isOnItsWaters(ServerPlayer p) {
		return p.isAlive() && mayCome(p, false, false, false, false, EldritchHorror.config());
	}

	/* The encounters */

	/**
	 * Has the kraken come at once for the boat that this player is in, whoever they are and however lately it came.
	 * False if they are in no boat on deep ocean, if there is an encounter near already, or in Peaceful.
	 */
	public static boolean rise(ServerPlayer p) {
		return rise(p, EldritchHorror.config());
	}

	/** As {@link #rise(ServerPlayer)}, under other settings than those read at startup. */
	public static boolean rise(ServerPlayer p, HorrorConfig c) {
		if (!p.isAlive() || !mayCome(p, false, false, c)) {
			return false;
		}
		begin(p, c);
		return true;
	}

	private static void begin(ServerPlayer p, HorrorConfig c) {
		p.level().getAttachedOrCreate(ATTACKS, ArrayList::new)
				.add(new KrakenAttack(p.level(), (AbstractBoat) p.getVehicle(), c));
	}

	/** Ends the encounter that this player is in or, failing that, the nearest. False if there is none near them. */
	public static boolean end(ServerPlayer p) {
		Optional<KrakenAttack> attack = attacks(p.level()).stream()
				.filter(going -> going.boat() == p.getVehicle()).findFirst()
				.or(() -> nearest(p.level(), p.position(), EldritchHorror.config()));
		attack.ifPresent(KrakenDirector::end);
		return attack.isPresent();
	}

	public static void end(KrakenAttack attack) {
		attack.end();
		forgetThoseOver(attack.level());
	}

	/** To be called as an operator teleports something, before it moves. Such a boat or rider is let go. */
	public static void onTeleport(Entity entity) {
		if (entity.level() instanceof ServerLevel level) {
			attacks(level).forEach(attack -> attack.onTeleport(entity));
		}
	}

	/** Those going on in this dimension. */
	public static List<KrakenAttack> attacks(ServerLevel level) {
		return List.copyOf(level.getAttachedOrElse(ATTACKS, List.of()));
	}

	/** Lets one tick pass for the encounters in this dimension. */
	public static void tickAttacks(ServerLevel level) {
		attacks(level).forEach(KrakenAttack::tick);
		forgetThoseOver(level);
	}

	private static void forgetThoseOver(ServerLevel level) {
		level.getAttachedOrElse(ATTACKS, new ArrayList<>()).removeIf(KrakenAttack::isOver);
	}

	/** The nearest encounter, if it is so near that no other may begin here. */
	private static Optional<KrakenAttack> nearest(ServerLevel level, Vec3 place, HorrorConfig c) {
		return attacks(level).stream()
				.filter(attack -> distance(attack, place) < c.krakenSeparation())
				.min(Comparator.comparingDouble(attack -> distance(attack, place)));
	}

	private static double distance(KrakenAttack attack, Vec3 place) {
		return attack.boat().position().subtract(place).horizontalDistance();
	}
}
