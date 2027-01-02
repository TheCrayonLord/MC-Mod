package io.github.thecrayonlord.eldritchhorror.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;

public class WorldHorrorGameTest {
	/** The state is shared by the whole world, so each test finishes within one tick. */
	@GameTest
	public void worldStateSurvivesReload(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		WorldHorror state = WorldHorror.get(server);
		Adaptations adaptations = new Adaptations(List.of(DamageKind.MELEE, DamageKind.FIRE,
				DamageKind.MELEE), 3);

		WorldState before = WorldState.of(state);
		try {
			state.setNightsUntilVisit(5);
			state.setAdaptations(adaptations);
			state.setVisitActive(true);
			state.setVisitDodgeable(true);
			state.setLastVisitDodged(true);
			state.setLastTickedNight(42);
			helper.assertTrue(state.isDirty(), "changes were not marked for saving");
			server.overworld().getDataStorage().saveAndJoin();

			WorldHorror loaded = reload(server);
			helper.assertTrue(loaded != null && loaded != state, "nothing was read back from disk");
			helper.assertValueEqual(loaded.nightsUntilVisit(), 5, "nights until visit");
			helper.assertValueEqual(loaded.adaptations(), adaptations, "adaptations");
			helper.assertValueEqual(loaded.visitActive(), true, "visit active");
			helper.assertValueEqual(loaded.visitDodgeable(), true, "visit dodgeable");
			helper.assertValueEqual(loaded.lastVisitDodged(), true, "last visit dodged");
			helper.assertValueEqual(loaded.lastTickedNight(), 42L, "last ticked night");
		} finally {
			before.restore(state);
		}
		helper.succeed();
	}

	@GameTest
	public void saveWithoutFieldsLoadsAsAFreshWorld(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		WorldHorror state = WorldHorror.TYPE.codec().parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();

		for (int i = 0; i < 100; i++) {
			for (WorldHorror fresh : List.of(WorldHorror.TYPE.constructor().get(),
					WorldHorror.TYPE.codec().parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow())) {
				helper.assertTrue(fresh.nightsUntilVisit() >= c.screecher().firstVisitMinNights()
						&& fresh.nightsUntilVisit() <= c.screecher().firstVisitMaxNights(),
						"nights until the first visit: " + fresh.nightsUntilVisit());
			}
		}
		helper.assertValueEqual(state.adaptations(), Adaptations.none(), "adaptations");
		helper.assertValueEqual(state.visitActive(), false, "visit active");
		helper.assertValueEqual(state.visitDodgeable(), false, "visit dodgeable");
		helper.assertValueEqual(state.lastVisitDodged(), false, "last visit dodged");
		helper.assertValueEqual(state.lastTickedNight(), -1L, "last ticked night");
		helper.succeed();
	}

	/** As steps 1 to 3 saved them: how many times each kind was resisted, and not in which order. */
	@GameTest
	public void oldSavesKeepTheirResistances(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		WorldHorror old = WorldHorror.TYPE.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(
				"{\"adaptations\": {\"resist_stacks\": {\"FIRE\": 1, \"MELEE\": 3}, \"returns\": 6}}")).getOrThrow();
		Adaptations expected = new Adaptations(List.of(DamageKind.MELEE, DamageKind.MELEE, DamageKind.MELEE,
				DamageKind.FIRE), 6);
		helper.assertValueEqual(old.adaptations(), expected, "adaptations");
		helper.assertValueEqual(old.adaptations().damageMultiplier(DamageKind.MELEE, c), 0.125, "share of blows");
		helper.assertValueEqual(old.adaptations().damageMultiplier(DamageKind.FIRE, c), 0.5, "share of fire");
		helper.assertValueEqual(old.adaptations().damageMultiplier(DamageKind.MAGIC, c), 1.0, "share of magic");

		JsonObject saved = WorldHorror.TYPE.codec().encodeStart(JsonOps.INSTANCE, old).getOrThrow().getAsJsonObject();
		JsonObject adaptations = saved.getAsJsonObject("adaptations");
		helper.assertValueEqual(adaptations.get("resisted"),
				JsonParser.parseString("[\"MELEE\", \"MELEE\", \"MELEE\", \"FIRE\"]"), "what is saved");
		helper.assertFalse(adaptations.has("resist_stacks"), "only the list should be saved: " + adaptations);
		helper.assertValueEqual(WorldHorror.TYPE.codec().parse(JsonOps.INSTANCE, saved).getOrThrow().adaptations(),
				expected, "adaptations once saved again");
		helper.succeed();
	}

	/**
	 * The director runs during every test, and other tests' players and clocks would otherwise
	 * bring the next visit due. See {@link GameTestSetup}.
	 */
	@GameTest
	public void noUnrelatedTestCanBringAVisit(GameTestHelper helper) {
		WorldHorror state = WorldHorror.get(helper.getLevel().getServer());
		helper.assertTrue(state.nightsUntilVisit() > 1_000_000, "nights until visit: " + state.nightsUntilVisit());
		helper.succeed();
	}

	/** Reads the Overworld's saved file with a new storage, as a restarted server would. */
	private static WorldHorror reload(MinecraftServer server) {
		Path folder = DimensionType.getStorageFolder(Level.OVERWORLD, server.getWorldPath(LevelResource.ROOT))
				.resolve("data");
		return new SavedDataStorage(folder, server.getFixerUpper(), server.registryAccess()).get(WorldHorror.TYPE);
	}
}
