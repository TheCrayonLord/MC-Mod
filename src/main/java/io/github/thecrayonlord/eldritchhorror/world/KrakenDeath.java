package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenKill;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/** What happens as a kraken is killed: its throe, what it leaves, and the quiet for those who were there. */
final class KrakenDeath {
	private static final double SOUND_RANGE = 64;
	/** So far under the surface its remains come up, in blocks. Under a boat, as what comes to lie in one falls out and sinks. */
	private static final double UNDER_THE_SURFACE = 0.8;
	/** How fast they drift apart, in blocks a tick. */
	private static final double SPREAD = 0.02;

	private KrakenDeath() {
	}

	/** Ends this encounter, whose kraken has no life left. All that it held is free. */
	static void of(KrakenVisit visit) {
		ServerLevel level = visit.level();
		KrakenLife life = visit.shade().life();
		HorrorConfig c = life.config();
		Vec3 beak = visit.shade().place();
		visit.end();
		cry(level, beak);
		if (level.getGameRules().get(GameRules.MOB_DROPS)) {
			leaveRemains(level, beak, c);
		}
		List<ServerPlayer> there = level.players().stream().filter(p -> !p.isSpectator()
				&& p.position().closerThan(beak, c.krakenFight().killRadius())).toList();
		there.forEach(p -> KrakenDirector.setQuiet(p, KrakenKill.quietTicks(c)));
		there.forEach(KrakenDirector::forgetHarm);
		life.whoStruck().forEach(id -> KrakenDirector.forgetHarm(level.getServer(), id));
		Set<ServerPlayer> killers = new LinkedHashSet<>(there);
		killers.add(life.killer());
		AdvancementHolder killed = level.getServer().getAdvancements().get(EldritchHorror.id("kill_kraken"));
		if (killed != null) {
			killers.forEach(p -> p.getAdvancements().award(killed, "killed"));
		}
	}

	/** The one place to change once there is a sound for it: for now, its rumble and the rush of water, far lower. */
	private static void cry(ServerLevel level, Vec3 beak) {
		ModSounds.playAround(level, ModSounds.KRAKEN_RUMBLE, SoundSource.HOSTILE, beak, SOUND_RANGE, 0.55F);
		ModSounds.playAround(level, ModSounds.KRAKEN_RISE, SoundSource.HOSTILE, beak, SOUND_RANGE, 0.5F);
	}

	private static void leaveRemains(ServerLevel level, Vec3 beak, HorrorConfig c) {
		Vec3 above = new Vec3(beak.x, DeepWater.openSurfaceOver(level, beak).orElse(beak.y) - UNDER_THE_SURFACE, beak.z);
		leave(level, above, ModItems.KRAKEN_BEAK, 1);
		leave(level, above, ModItems.KRAKEN_INK,
				level.getRandom().nextIntBetweenInclusive(c.krakenFight().inkMin(), c.krakenFight().inkMax()));
		leave(level, above, ModItems.KRAKEN_TENDON,
				level.getRandom().nextIntBetweenInclusive(c.krakenFight().killTendonMin(),
						c.krakenFight().killTendonMax()));
		for (int left = c.krakenFight().killExperience(); left > 0; ) {
			int value = ExperienceOrb.getExperienceValue(left);
			left -= value;
			release(level, new ExperienceOrb(level, above.x, above.y, above.z, value));
		}
	}

	private static void leave(ServerLevel level, Vec3 place, Item item, int count) {
		if (count > 0) {
			ItemEntity left = new ItemEntity(level, place.x, place.y, place.z, new ItemStack(item, count));
			// So that one in a boat right above it sees what comes up.
			left.setDefaultPickUpDelay();
			release(level, left);
		}
	}

	/** Without the leap that the game gives to all that is dropped: from that it would fall back in and sink for a minute. */
	private static void release(ServerLevel level, Entity left) {
		left.setDeltaMovement(level.getRandom().triangle(0, SPREAD), 0, level.getRandom().triangle(0, SPREAD));
		level.addFreshEntity(left);
	}
}
