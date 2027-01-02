package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The time after all the tentacles of an encounter are cut, in which the kraken lies where it was with its beak exposed,
 * and hurts nobody. Then it sinks away. It is for no one, and nobody is held by it.
 */
public final class KrakenExposed implements KrakenVisit {
	private static final int TICKS_PER_SECOND = 20;

	private final ServerLevel level;
	private final KrakenShade shade;
	private int ticksLeft;
	private boolean over;

	private KrakenExposed(ServerLevel level, KrakenShade shade, HorrorConfig c) {
		this.level = level;
		this.shade = shade;
		this.ticksLeft = c.krakenFight().exposedSeconds() * TICKS_PER_SECOND;
	}

	/** Has the body stay with its beak exposed. False if the settings leave that out, and then nothing is done. */
	static boolean begin(ServerLevel level, KrakenShade shade, HorrorConfig c) {
		if (c.krakenFight().exposedSeconds() == 0) {
			return false;
		}
		shade.expose();
		KrakenDirector.add(new KrakenExposed(level, shade, c));
		return true;
	}

	@Override
	public ServerLevel level() {
		return level;
	}

	@Override
	public Vec3 place() {
		return shade.beak();
	}

	@Override
	public KrakenShade shade() {
		return shade;
	}

	@Override
	public boolean isFor(ServerPlayer p) {
		return false;
	}

	@Override
	public void tick() {
		if (level.getDifficulty() == Difficulty.PEACEFUL || --ticksLeft < 0) {
			end();
		} else {
			shade.stay();
		}
	}

	@Override
	public void onFrozen() {
	}

	@Override
	public void end() {
		over = true;
		shade.sink();
	}

	@Override
	public boolean isOver() {
		return over;
	}

	@Override
	public void onLeave(ServerPlayer p) {
	}

	@Override
	public void onTeleport(Entity entity) {
	}

	@Override
	public void onMoved(ServerPlayer p) {
	}
}
