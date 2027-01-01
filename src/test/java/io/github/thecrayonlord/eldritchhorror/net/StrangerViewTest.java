package io.github.thecrayonlord.eldritchhorror.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.thecrayonlord.eldritchhorror.net.StrangerView.Change;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class StrangerViewTest {
	private static final Vec3 PEEK = new Vec3(10, 64, 20);
	private static final Vec3 HIDE = new Vec3(11, 64, 22);
	private static final int SLIP_TICKS = 4;

	private final StrangerView view = new StrangerView();

	@Test
	void showsNothingUntilItAppears() {
		assertFalse(view.isShown());
		assertEquals(Change.NONE, view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE)));
		assertEquals(Change.NONE, view.accept(payload(StrangerPayload.GONE, PEEK, HIDE)));
		assertFalse(view.isShown());
	}

	@Test
	void staysWhereItPeeks() {
		assertEquals(Change.APPEARED, view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE)));
		assertTrue(view.isShown());
		for (int i = 0; i < 100; i++) {
			assertEquals(PEEK, view.tick());
		}
	}

	@Test
	void slipsInAStraightLineAndWaitsOutOfSight() {
		view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE));
		view.tick();
		assertEquals(Change.SLIPPING, view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE)));
		for (int i = 1; i <= SLIP_TICKS; i++) {
			assertEquals(PEEK.lerp(HIDE, (double) i / SLIP_TICKS), view.tick());
		}
		assertEquals(HIDE, view.tick());
		assertEquals(HIDE, view.tick());
	}

	@Test
	void aSecondSlipDoesNotStartItAgain() {
		view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE));
		view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE));
		view.tick();
		assertEquals(Change.NONE, view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE)));
		assertEquals(PEEK.lerp(HIDE, 2.0 / SLIP_TICKS), view.tick());
	}

	@Test
	void aSecondAppearanceReplacesTheFirst() {
		view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE));
		view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE));
		view.tick();
		Vec3 elsewhere = new Vec3(-30, 70, 5);
		assertEquals(Change.APPEARED, view.accept(payload(StrangerPayload.APPEAR, elsewhere, HIDE)));
		assertEquals(elsewhere, view.tick());
		assertEquals(elsewhere, view.tick());
	}

	@Test
	void isGoneOnceItIsSaidToBe() {
		view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE));
		assertEquals(Change.GONE, view.accept(payload(StrangerPayload.GONE, PEEK, HIDE)));
		assertFalse(view.isShown());
		assertEquals(Change.NONE, view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE)));
	}

	@Test
	void forgetsItWhenTheWorldIsLeft() {
		view.accept(payload(StrangerPayload.APPEAR, PEEK, HIDE));
		view.accept(payload(StrangerPayload.SLIP, PEEK, HIDE));
		view.forget();
		assertFalse(view.isShown());
		assertEquals(Change.NONE, view.accept(payload(StrangerPayload.GONE, PEEK, HIDE)));
	}

	/** A yaw of 0 faces +Z, where -X is to the right, and one of 90 faces -X, where -Z is. */
	@Test
	void knowsToWhichSideItSlips() {
		assertTrue(slipsRight(0, new Vec3(-1, 0, 0)));
		assertFalse(slipsRight(0, new Vec3(1, 0, 0)));
		assertTrue(slipsRight(90, new Vec3(0, 0, -1)));
		assertFalse(slipsRight(90, new Vec3(0, 0, 1)));
	}

	private boolean slipsRight(float yaw, Vec3 way) {
		view.accept(new StrangerPayload(StrangerPayload.APPEAR, PEEK, PEEK.add(way), yaw, 0, SLIP_TICKS));
		return view.slipsToItsRight();
	}

	private static StrangerPayload payload(int action, Vec3 peek, Vec3 hide) {
		return new StrangerPayload(action, peek, hide, 0, 0, SLIP_TICKS);
	}
}
