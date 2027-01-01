package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;

class StageRulesTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static int stageFor(double count) {
		return StageRules.stageFor(count, CONFIG);
	}

	private static StageRules.Advance atDusk(int stage, boolean omenPending, double count, boolean onSurface) {
		return StageRules.atDusk(stage, omenPending, count, onSurface, CONFIG);
	}

	@Test
	void stageStartsAtItsThreshold() {
		assertEquals(1, stageFor(0));
		assertEquals(1, stageFor(4.99));
		assertEquals(2, stageFor(5));
		assertEquals(3, stageFor(10));
		assertEquals(4, stageFor(20));
		assertEquals(5, stageFor(35));
		assertEquals(6, stageFor(50));
		assertEquals(7, stageFor(75));
		assertEquals(7, stageFor(1000));
	}

	@Test
	void reachingAThresholdBringsAnOmenFirst() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, false, 5, true));
	}

	@Test
	void stageAdvancesAtTheDuskAfterTheOmen() {
		assertEquals(new StageRules.Advance(2, false), atDusk(1, true, 5, true));
	}

	@Test
	void noOmenAwayFromTheSurface() {
		assertEquals(new StageRules.Advance(1, false), atDusk(1, false, 5, false));
	}

	@Test
	void pendingAdvanceWaitsForTheSurface() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, true, 5, false));
	}

	@Test
	void stagesAreNeverSkipped() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, false, 25, true));
		assertEquals(new StageRules.Advance(2, false), atDusk(1, true, 25, true));
	}

	/** The whole way from where a night was spent to the stage it earns, with nothing at its default. */
	@Test
	void weightsAndThresholdsComeFromTheSettings() {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(CONFIG).getAsJsonObject();
		json.addProperty("undergroundWeight", 0.5);
		json.addProperty("otherDimensionWeight", 2);
		json.add("stageThresholds", gson.toJsonTree(List.of(1, 2, 3, 4, 6, 8)));
		HorrorConfig c = gson.fromJson(json, HorrorConfig.class).sanitized();

		double count = NightTally.weight(0, 12000, 0, false, c);
		assertEquals(0.5, count);
		assertEquals(1, StageRules.stageFor(count, c));
		count += NightTally.weight(0, 0, 12000, false, c);
		assertEquals(2.5, count);
		assertEquals(3, StageRules.stageFor(count, c));
		count += NightTally.weight(3000, 6000, 3000, false, c);
		assertEquals(3.5, count);
		assertEquals(4, StageRules.stageFor(count, c));
		assertEquals(new StageRules.Advance(3, true), StageRules.atDusk(3, false, count, true, c));
		assertEquals(7, StageRules.stageFor(8, c));
	}

	@Test
	void lastStageStays() {
		assertEquals(new StageRules.Advance(7, false), atDusk(7, false, 1000, true));
	}
}
