package io.github.thecrayonlord.eldritchhorror.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

public class LoadGameTest {
	@GameTest
	public void modIsLoaded(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().isModLoaded("eldritchhorror"), "eldritchhorror is not loaded");
		helper.succeed();
	}
}
