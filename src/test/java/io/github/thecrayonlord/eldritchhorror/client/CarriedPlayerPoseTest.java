package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.junit.jupiter.api.Test;

class CarriedPlayerPoseTest {
	private static final float HEADING = 170;

	@Test
	void theBodyKeepsToTheHeadingWhateverWayTheyLook() {
		for (int turn = -180; turn <= 180; turn += 5) {
			AvatarRenderState player = carried(turn, false);
			assertEquals(HEADING, player.bodyRot, "looking " + turn + " away from it");
			assertFalse(player.isPassenger, "they should hang, not sit");
			assertFalse(player.isCrouching, "nor crouch, which would also draw them lower");
		}
	}

	@Test
	void theHeadTurnsAsFarAsItCan() {
		assertEquals(0, carried(0, false).yRot, 1e-3);
		assertEquals(40, carried(40, false).yRot, 1e-3);
		assertEquals(-60, carried(-60, false).yRot, 1e-3);
		assertEquals(68, carried(120, false).yRot, 1e-3);
		assertEquals(-68, carried(-170, false).yRot, 1e-3);
		assertEquals(-40, carried(40, true).yRot, 1e-3, "upside down, the game turns the head the other way");
	}

	@Test
	void theGameLoadsTheMixin() throws IOException {
		assertTrue(Files.readString(Path.of("src/main/resources/fabric.mod.json")).contains("eldritchhorror.client.mixins.json"));
		assertTrue(Files.readString(Path.of("src/client/resources/eldritchhorror.client.mixins.json")).contains("\"AvatarRendererMixin\""));
	}

	private static AvatarRenderState carried(float turn, boolean upsideDown) {
		AvatarRenderState player = new AvatarRenderState();
		player.isPassenger = true;
		player.isCrouching = true;
		player.isUpsideDown = upsideDown;
		CarriedPlayerPose.apply(player, HEADING, HEADING + turn);
		return player;
	}
}
