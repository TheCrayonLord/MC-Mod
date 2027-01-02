package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.WardingFloatRules;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Reads the files of the warding float with GeckoLib's own readers. */
class WardingFloatAssetsTest {
	private static BufferedImage picture(String path) throws IOException {
		try (var file = WardingFloatAssetsTest.class.getResourceAsStream("/assets/eldritchhorror/textures/" + path + ".png")) {
			assertNotNull(file, path);
			return ImageIO.read(file);
		}
	}

	private static double brightness(BufferedImage picture) {
		double all = 0;
		for (int x = 0; x < picture.getWidth(); x++) {
			for (int y = 0; y < picture.getHeight(); y++) {
				all += picture.getRGB(x, y) >> 8 & 0xFF;
			}
		}
		return all;
	}

	@Test
	void hasATextureForEachStepAndEachIsBrighterThanTheLast() throws IOException {
		GeometryDefinition geometry = CreatureFiles.geometry("warding_float", "block");
		assertTrue(CreatureFiles.boneNames(geometry).contains("lantern"), "the renderer turns this");
		CreatureFiles.assertEveryParentIsABone(geometry);
		double last = 0;
		for (int step = 1; step <= WardingFloatRules.STEPS; step++) {
			BufferedImage texture = picture("block/warding_float_" + step);
			CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
			CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, texture);
			assertTrue(brightness(texture) > last, "step " + step);
			last = brightness(texture);
		}
	}

	@Test
	void theItemsHaveTheirPictures() throws IOException {
		for (String item : List.of("warding_float", "kraken_beak", "kraken_ink")) {
			assertEquals(16, picture("item/" + item).getWidth(), item);
		}
	}
}
