package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.fabricmc.api.ClientModInitializer;

public class EldritchHorrorClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EldritchHorror.LOG.info("Eldritch Horror client initialised");
	}
}
