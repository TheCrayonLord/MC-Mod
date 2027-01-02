package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Those who jump out of one boat while the kraken holds it, and what becomes of them in the water. */
final class KrakenJumpers {
	private final ServerLevel level;
	/** Those who got out, and have not been in the water since. */
	private final Set<UUID> jumped = new HashSet<>();
	/** Those of them who are held. Each is held for as long as it lasts, even if the boat is crushed before that. */
	private final List<SwimmerAttack> held = new ArrayList<>();
	/** Everyone who was ever one of them, as nobody is taken twice. */
	private final Set<UUID> taken = new HashSet<>();

	private final Set<UUID> notToBeSpared = new HashSet<>();
	/** Whether it was by cutting the tentacle that the last one of them got free. */
	private boolean lastWasCutFree;

	KrakenJumpers(ServerLevel level) {
		this.level = level;
	}

	List<SwimmerAttack> held() {
		return List.copyOf(held);
	}

	/**
	 * Those of them who died there, or who got out of its hold without being cut free of it. They are not left alone for
	 * a while after this.
	 */
	Set<UUID> notToBeSpared() {
		noteThoseNotToBeSpared();
		return notToBeSpared;
	}

	private void noteThoseNotToBeSpared() {
		held.stream().filter(SwimmerAttack::isNotToBeSpared).forEach(one -> notToBeSpared.add(one.swimmer().getUUID()));
	}

	boolean holds(ServerPlayer p) {
		return held.stream().anyMatch(one -> one.holds(p));
	}

	boolean lastWasCutFree() {
		return lastWasCutFree;
	}

	void add(UUID id) {
		jumped.add(id);
	}

	void forgetThoseWhoJumped() {
		jumped.clear();
	}

	/**
	 * To be called every tick while the boat is held, as there is no warning for them.
	 *
	 * @param take takes this player if it can: if they are in the water, and a tentacle is free that can hold them
	 */
	void takeThoseInTheWater(Function<ServerPlayer, Optional<SwimmerAttack>> take) {
		jumped.removeIf(id -> {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
			if (p == null || KrakenDirector.isAboard(p) || !p.isAlive() || p.level() != level || taken.contains(id)) {
				return true;
			}
			if (p.isCreative() || p.isSpectator()) {
				return false;
			}
			Optional<SwimmerAttack> grab = take.apply(p);
			grab.ifPresent(held::add);
			return grab.isPresent() && taken.add(id);
		});
	}

	void tick() {
		held.forEach(SwimmerAttack::tick);
		noteThoseNotToBeSpared();
		held.stream().filter(SwimmerAttack::isOver)
				.forEach(one -> lastWasCutFree = one.state().end() == KrakenGrab.End.CUT);
		held.removeIf(SwimmerAttack::isOver);
	}

	void end() {
		held.forEach(SwimmerAttack::end);
		noteThoseNotToBeSpared();
		held.clear();
	}
}
