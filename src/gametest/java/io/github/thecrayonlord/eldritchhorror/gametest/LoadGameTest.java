package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

public class LoadGameTest {
	@GameTest
	public void modIsLoaded(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().isModLoaded("eldritchhorror"), "eldritchhorror is not loaded");
		helper.succeed();
	}

	/** The server knows the stranger's entity type, as both sides must, but it is only ever made on a client. */
	@GameTest
	public void strangerIsRegisteredForDisplayOnly(GameTestHelper helper) {
		helper.assertValueEqual(BuiltInRegistries.ENTITY_TYPE.getKey(ModEntities.STRANGER), EldritchHorror.id("stranger"),
				"the id of the stranger's entity type");
		helper.assertFalse(ModEntities.STRANGER.canSerialize(), "the stranger should never be saved");
		helper.assertFalse(ModEntities.STRANGER.canSummon(), "the stranger should not be there to summon");
		helper.succeed();
	}
}
