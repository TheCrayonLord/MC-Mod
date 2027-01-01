package io.github.thecrayonlord.eldritchhorror.core;

/**
 * When a phantom, a screecher that only one player sees, vanishes.
 *
 * @param vanishDistance how near the player can come, in blocks
 * @param stareTicks how long they can look straight at it without a break
 * @param lifetimeTicks how long it lasts if left alone
 */
public record PhantomRules(int vanishDistance, int stareTicks, int lifetimeTicks) {
	/** How long the player has now been looking straight at it, given how long that was a tick ago. */
	public static int ticksStared(int before, boolean lookedAt) {
		return lookedAt ? before + 1 : 0;
	}

	public boolean vanishes(double distance, int ticksStared, int age, boolean hit) {
		return hit || distance <= vanishDistance || ticksStared >= stareTicks || age >= lifetimeTicks;
	}
}
