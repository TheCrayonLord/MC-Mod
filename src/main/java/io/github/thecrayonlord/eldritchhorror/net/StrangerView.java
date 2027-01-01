package io.github.thecrayonlord.eldritchhorror.net;

import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What one client shows of the stranger: takes what the server sends, and says what that changes. */
public final class StrangerView {
	/** What the client is to do about it. */
	public enum Change {
		NONE,
		/** Show it where it peeks, in place of any that is there. */
		APPEARED,
		SLIPPING,
		GONE
	}

	/** What was sent as it appeared. Null while there is nothing to show. */
	private @Nullable StrangerPayload shown;
	private boolean slipping;
	private int ticksSlipping;

	public Change accept(StrangerPayload payload) {
		if (payload.action() == StrangerPayload.APPEAR) {
			forget();
			shown = payload;
			return Change.APPEARED;
		}
		if (payload.action() == StrangerPayload.SLIP && isShown() && !slipping) {
			slipping = true;
			return Change.SLIPPING;
		}
		if (payload.action() == StrangerPayload.GONE && isShown()) {
			forget();
			return Change.GONE;
		}
		return Change.NONE;
	}

	/** For when the world that it was shown in is no more. */
	public void forget() {
		shown = null;
		slipping = false;
		ticksSlipping = 0;
	}

	public boolean isShown() {
		return shown != null;
	}

	/** Lets one tick pass, and returns where its feet are then. Only for while it is shown. */
	public Vec3 tick() {
		if (!slipping) {
			return shown.peek();
		}
		ticksSlipping = Math.min(ticksSlipping + 1, shown.slipTicks());
		return ticksSlipping == shown.slipTicks() ? shown.hide()
				: shown.peek().lerp(shown.hide(), (double) ticksSlipping / shown.slipTicks());
	}

	/** Whether its hiding spot is to its own right as it faces the player. Only for while it is shown. */
	public boolean slipsToItsRight() {
		double yaw = Math.toRadians(shown.yaw());
		Vec3 way = shown.hide().subtract(shown.peek());
		return -Math.cos(yaw) * way.x - Math.sin(yaw) * way.z > 0;
	}
}
