package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab;
import io.github.thecrayonlord.eldritchhorror.core.KrakenKill;
import io.github.thecrayonlord.eldritchhorror.core.KrakenWounds;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * The life in the kraken of one encounter. Some of its wounds are remembered for those who struck it, and the next one
 * that comes for them has those left that have not healed. It loses it to what players do to its beak, and
 * less of it while it has tentacles to guard itself with. Until then the beak also bites whoever comes near, or strikes
 * it by hand.
 */
final class KrakenLife {
	private final ServerLevel level;
	private final HorrorConfig c;
	private double health;
	private boolean exposed;
	/** Who struck the last blow. Null while it lives. */
	private @Nullable ServerPlayer killer;
	/** For how many ticks each of those whom it can bite has been within its reach. */
	private final Map<UUID, Integer> ticksInReach = new HashMap<>();
	/** The last blow that counted of each player who struck it, by hand or with what they shot or threw. */
	private final Map<UUID, KrakenKill.Blow> blows = new HashMap<>();
	/** For how many more ticks it takes each of those who struck it by hand to be near enough. */
	private final Map<UUID, Integer> strikers = new HashMap<>();

	/** @param owed the harm that it still has from earlier encounters */
	KrakenLife(ServerLevel level, double owed, HorrorConfig c) {
		this.level = level;
		this.c = c;
		this.health = KrakenWounds.healthWith(owed, c);
	}

	KrakenDirector.Health health() {
		return new KrakenDirector.Health(Mth.ceil(health), c.krakenFight().health());
	}

	boolean isDead() {
		return killer != null;
	}

	@Nullable ServerPlayer killer() {
		return killer;
	}

	HorrorConfig config() {
		return c;
	}

	/** From now on it is defenceless. */
	void expose() {
		exposed = true;
	}

	/**
	 * To be called as its beak is hit. Only what a player does hurts it.
	 *
	 * @param now a count of ticks that runs on while the game does
	 */
	boolean strike(DamageSource source, float damage, int now) {
		if (isDead() || damage <= 0 || !(source.getEntity() instanceof ServerPlayer p)) {
			return false;
		}
		if (source.isDirect()) {
			strikers.put(p.getUUID(), KrakenGrab.biteTicks(c));
		}
		KrakenKill.Blow last = blows.getOrDefault(p.getUUID(), KrakenKill.Blow.NONE);
		blows.put(p.getUUID(), KrakenKill.Blow.after(last, damage, now));
		double counted = KrakenKill.Blow.counted(last, damage, now);
		if (counted <= 0) {
			return false;
		}
		health = KrakenKill.healthAfter(health, counted, exposed, c);
		if (health <= 0) {
			killer = p;
		} else {
			whoStruck().forEach(one -> KrakenDirector.noteHarm(one, c.krakenFight().health() - health, c));
		}
		return true;
	}

	/** Everyone who struck it, by hand or from afar, and is in the game. */
	List<ServerPlayer> whoStruck() {
		return blows.keySet().stream().map(level.getServer().getPlayerList()::getPlayer).filter(Objects::nonNull).toList();
	}

	/**
	 * To be called every tick while it has tentacles that are not cut.
	 *
	 * @param held whether a player is held by one of them at the beak, and bitten there as it is
	 */
	void guard(KrakenShadowEntity body, Predicate<ServerPlayer> held) {
		for (ServerPlayer p : level.players()) {
			Integer struck = strikers.computeIfPresent(p.getUUID(), (id, left) -> left > 0 ? left - 1 : null);
			double reach = c.kraken().biteReach();
			boolean near = struck != null
					|| p.getBoundingBox().distanceToSqr(body.getBoundingBox()) <= reach * reach;
			// Where there is less water it may lie right below the boat. Its riders it leaves to the tentacles, until they strike it.
			boolean fair = p.isInWater() && !p.isPassenger() || blows.containsKey(p.getUUID());
			if (!near || !fair || !p.isAlive() || p.isCreative() || p.isSpectator() || held.test(p)) {
				ticksInReach.remove(p.getUUID());
				continue;
			}
			if (ticksInReach.merge(p.getUUID(), 1, Integer::sum) % KrakenGrab.biteTicks(c) == 0) {
				body.bite();
				p.hurtServer(level, level.damageSources().source(SwimmerAttack.BEAK, body), (float) c.kraken().biteDamage());
			}
		}
	}
}
