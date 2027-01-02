package io.github.thecrayonlord.eldritchhorror;

import io.github.thecrayonlord.eldritchhorror.block.ModBlocks;
import io.github.thecrayonlord.eldritchhorror.command.EldritchCommand;
import io.github.thecrayonlord.eldritchhorror.core.ConfigIO;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.net.BoatHoldPayload;
import io.github.thecrayonlord.eldritchhorror.net.PhantomPayload;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.Omens;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import io.github.thecrayonlord.eldritchhorror.world.WardingLanterns;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EldritchHorror implements ModInitializer {
	public static final String MOD_ID = "eldritchhorror";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	private static HorrorConfig config = HorrorConfig.defaults();

	/** The settings read at startup. */
	public static HorrorConfig config() {
		return config;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		config = ConfigIO.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
		PlayerHorror.register();
		ModSounds.register();
		ModBlocks.register();
		ModItems.register();
		WardingLanterns.register();
		ModEntities.register();
		ScreecherPart.register();
		PhantomPayload.register();
		StrangerPayload.register();
		BoatHoldPayload.register();
		SwimmerHoldPayload.register();
		NightTracker.register();
		Omens.register();
		SanityTicker.register();
		// After the night tracker, so that a stage that begins at dusk counts for that night's visit.
		ScreecherDirector.register();
		StrangerDirector.register();
		GauntDirector.register();
		DeepOneDirector.register();
		WardingFloats.register();
		KrakenDirector.register();
		EldritchCommand.register();
		LOG.info("Eldritch Horror initialised");
	}
}
