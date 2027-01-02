package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherSchedule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Everything the mod remembers about the world as a whole: the one screecher all players
 * share. Saved with the Overworld.
 */
public final class WorldHorror extends SavedData {
	/** The night index before a world's first dusk, so never the index of a real night. */
	private static final long NO_NIGHT = -1;

	private static final Codec<DamageKind> DAMAGE_KIND_CODEC = Codec.STRING.comapFlatMap(
			name -> {
				for (DamageKind kind : DamageKind.values()) {
					if (kind.name().equals(name)) {
						return DataResult.success(kind);
					}
				}
				return DataResult.error(() -> "Unknown damage kind: " + name);
			},
			DamageKind::name);

	private static final Codec<Adaptations> ADAPTATIONS_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			DAMAGE_KIND_CODEC.listOf().optionalFieldOf("resisted").forGetter(a -> Optional.of(a.resisted())),
			// As steps 1 to 3 saved it. Read if there is no list, and no longer written.
			Codec.unboundedMap(DAMAGE_KIND_CODEC, Codec.INT).optionalFieldOf("resist_stacks", Map.of())
					.forGetter(a -> Map.of()),
			Codec.INT.optionalFieldOf("returns", 0).forGetter(Adaptations::returns)
	).apply(instance, (resisted, stacks, returns) ->
			new Adaptations(resisted.orElseGet(() -> inOrderOfKind(stacks)), returns)));

	/** Nobody knows any more which of them came first. */
	private static List<DamageKind> inOrderOfKind(Map<DamageKind, Integer> stacks) {
		List<DamageKind> resisted = new ArrayList<>();
		for (DamageKind kind : DamageKind.values()) {
			resisted.addAll(Collections.nCopies(Math.max(0, stacks.getOrDefault(kind, 0)), kind));
		}
		return resisted;
	}

	// Every field is optional, so that a field added later does not lose older saves.
	private static final Codec<WorldHorror> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("nights_until_visit")
					.forGetter(w -> Optional.of(w.nightsUntilVisit)),
			ADAPTATIONS_CODEC.optionalFieldOf("adaptations", Adaptations.none())
					.forGetter(WorldHorror::adaptations),
			Codec.BOOL.optionalFieldOf("visit_active", false).forGetter(WorldHorror::visitActive),
			Codec.BOOL.optionalFieldOf("visit_dodgeable", false).forGetter(WorldHorror::visitDodgeable),
			Codec.BOOL.optionalFieldOf("last_visit_dodged", false).forGetter(WorldHorror::lastVisitDodged),
			Codec.LONG.optionalFieldOf("last_ticked_night", NO_NIGHT).forGetter(WorldHorror::lastTickedNight)
	).apply(instance, WorldHorror::new));

	// Fabric allows a null data-fix type: the game has no fixes for a mod's data.
	public static final SavedDataType<WorldHorror> TYPE = new SavedDataType<>(
			EldritchHorror.id("world"), WorldHorror::fresh, CODEC, null);

	private int nightsUntilVisit;
	private Adaptations adaptations;
	private boolean visitActive;
	private boolean visitDodgeable;
	private boolean lastVisitDodged;
	private long lastTickedNight;

	private WorldHorror(Optional<Integer> nightsUntilVisit, Adaptations adaptations, boolean visitActive,
			boolean visitDodgeable, boolean lastVisitDodged, long lastTickedNight) {
		this.nightsUntilVisit = nightsUntilVisit.orElseGet(WorldHorror::firstInterval);
		this.adaptations = adaptations;
		this.visitActive = visitActive;
		this.visitDodgeable = visitDodgeable;
		this.lastVisitDodged = lastVisitDodged;
		this.lastTickedNight = lastTickedNight;
	}

	private static WorldHorror fresh() {
		return new WorldHorror(Optional.empty(), Adaptations.none(), false, false, false, NO_NIGHT);
	}

	private static int firstInterval() {
		return ScreecherSchedule.firstInterval(ThreadLocalRandom.current(), EldritchHorror.config());
	}

	public static WorldHorror get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	public int nightsUntilVisit() {
		return nightsUntilVisit;
	}

	public Adaptations adaptations() {
		return adaptations;
	}

	public boolean visitActive() {
		return visitActive;
	}

	/**
	 * Whether the visit that is on would be dodged if it ended now: it is one on which the screecher
	 * comes, and has not yet ended as it should.
	 */
	public boolean visitDodgeable() {
		return visitDodgeable;
	}

	public boolean lastVisitDodged() {
		return lastVisitDodged;
	}

	public long lastTickedNight() {
		return lastTickedNight;
	}

	public void setNightsUntilVisit(int nights) {
		nightsUntilVisit = nights;
		setDirty();
	}

	public void setAdaptations(Adaptations value) {
		adaptations = value;
		setDirty();
	}

	public void setVisitActive(boolean active) {
		visitActive = active;
		setDirty();
	}

	public void setVisitDodgeable(boolean dodgeable) {
		visitDodgeable = dodgeable;
		setDirty();
	}

	public void setLastVisitDodged(boolean dodged) {
		lastVisitDodged = dodged;
		setDirty();
	}

	public void setLastTickedNight(long night) {
		lastTickedNight = night;
		setDirty();
	}
}
