package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.IntSummaryStatistics;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScreecherScheduleTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static IntSummaryStatistics draws(boolean dodged, HorrorConfig c) {
		RandomGenerator rng = new Random(1);
		return IntStream.range(0, 10_000)
				.map(i -> ScreecherSchedule.nextInterval(rng, dodged, c))
				.summaryStatistics();
	}

	private static HorrorConfig with(String overrides) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(CONFIG).getAsJsonObject();
		JsonParser.parseString(overrides).getAsJsonObject().entrySet()
				.forEach(e -> json.add(e.getKey(), e.getValue()));
		return gson.fromJson(json, HorrorConfig.class);
	}

	@Test
	void intervalCoversTheConfiguredRange() {
		var stats = draws(false, CONFIG);
		assertEquals(8, stats.getMin());
		assertEquals(15, stats.getMax());
	}

	@Test
	void dodgedIntervalIsHalvedAndRoundedUp() {
		var stats = draws(true, CONFIG);
		assertEquals(4, stats.getMin());
		assertEquals(8, stats.getMax());
	}

	@Test
	void firstIntervalHasItsOwnRange() {
		RandomGenerator rng = new Random(1);
		var stats = IntStream.range(0, 10_000).map(i -> ScreecherSchedule.firstInterval(rng, CONFIG)).summaryStatistics();
		assertEquals(1, stats.getMin());
		assertEquals(3, stats.getMax());
	}

	@Test
	void floorHoldsWhenTheConfiguredMaximumIsLow() {
		var stats = draws(true, with("{\"screecherMinNights\": 4, \"screecherMaxNights\": 4}"));
		assertEquals(3, stats.getMin());
		assertEquals(3, stats.getMax());
	}

	@Test
	void largestPossibleMaximumDoesNotOverflow() {
		HorrorConfig c = with("{\"screecherMinNights\": 2147483647, \"screecherMaxNights\": 2147483647}");
		assertEquals(Integer.MAX_VALUE, ScreecherSchedule.nextInterval(new Random(1), false, c));
	}
}
