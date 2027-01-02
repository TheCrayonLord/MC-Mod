package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.SanityInputs;
import io.github.thecrayonlord.eldritchhorror.core.SanityModel;
import io.github.thecrayonlord.eldritchhorror.net.PhantomPayload;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Applies the rules of hidden sanity to each player once a second, and gives them the false
 * sounds and sights that come with losing it. Only the player concerned is ever sent anything.
 */
public final class SanityTicker {
	private static final int TICKS_PER_SECOND = 20;
	private static final int TICK_INTERVAL = TICKS_PER_SECOND;
	private static final double MINUTES_PER_TICK = 1 / 60.0;

	/** Present while a horror has been in the player's sight since their last tick here. */
	private static final AttachmentType<Boolean> SEEING_HORROR = AttachmentRegistry.create(
			EldritchHorror.id("seeing_horror"));

	private static final AttachmentType<Countdowns> COUNTDOWNS = AttachmentRegistry.create(
			EldritchHorror.id("false_sense_countdowns"), builder -> builder.copyOnDeath());

	/**
	 * Seconds until each kind of false sound or sight. Each only runs down while that kind can come, and those of the
	 * night go no faster than the night is strong.
	 */
	private record Countdowns(int sound, double screech, double phantom) {
	}

	private SanityTicker() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SanityTicker::tickAll);
	}

	/** To be called by a horror at least once a second while this player can see it. */
	public static void markSeeingHorror(ServerPlayer p) {
		p.setAttached(SEEING_HORROR, true);
	}

	private static void tickAll(MinecraftServer server) {
		if (server.getTickCount() % TICK_INTERVAL != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/** Applies one second of the player's surroundings to them. Does nothing to the dead or to spectators. */
	public static void tick(ServerPlayer p) {
		tick(p, EldritchHorror.config());
	}

	/** As {@link #tick(ServerPlayer)}, by these settings. */
	public static void tick(ServerPlayer p, HorrorConfig c) {
		if (!p.isAlive() || p.isSpectator()) {
			p.removeAttached(SEEING_HORROR);
			return;
		}
		PlayerHorror state = PlayerHorror.get(p);
		double sanity = SanityModel.step(state.sanity(), surroundings(p), MINUTES_PER_TICK, c);
		PlayerHorror.set(p, state.withSanity(sanity));
		p.removeAttached(SEEING_HORROR);
		tickEffects(p, c);
	}

	/** Brings on at once every false sound and sight that the player's state and the time of day allow. */
	public static void forceEffects(ServerPlayer p) {
		p.setAttached(COUNTDOWNS, new Countdowns(0, 0, 0));
		tickEffects(p, EldritchHorror.config());
	}

	private static SanityInputs surroundings(ServerPlayer p) {
		ServerLevel level = p.level();
		BlockPos eyes = BlockPos.containing(p.getEyePosition());
		boolean night = NightTracker.isNight(level);
		boolean elsewhere = isElsewhere(p);
		boolean outdoors = !elsewhere && NightTracker.hasOpenSky(level, eyes);
		// By night only the light of fires and the like, so that the End's sky does not pass for one.
		int light = night ? level.getBrightness(LightLayer.BLOCK, eyes) : level.getMaxLocalRawBrightness(eyes);
		return new SanityInputs(night, outdoors, NightTracker.isUnderground(p), light, p.hasAttached(SEEING_HORROR),
				elsewhere);
	}

	private static boolean isElsewhere(ServerPlayer p) {
		return p.level().dimension() != Level.OVERWORLD;
	}

	private static void tickEffects(ServerPlayer p, HorrorConfig config) {
		int tier = SanityModel.tier(PlayerHorror.get(p).sanity(), config);
		if (tier < 1) {
			return;
		}
		RandomSource random = p.getRandom();
		Countdowns left = p.getAttachedOrGet(COUNTDOWNS,
				() -> new Countdowns(untilNextSound(random, config), untilNextScreech(random, config),
						untilNextPhantom(random, config)));

		int sound = left.sound() - 1;
		if (sound <= 0) {
			playFrom(p, random.nextBoolean() ? ModSounds.WHISPER : ModSounds.FALSE_FOOTSTEPS, SoundSource.AMBIENT,
					config.falseSenses().falseSoundDistance() * (0.5 + 0.5 * random.nextDouble()));
			sound = untilNextSound(random, config);
		}
		double nightRate = SanityModel.nightRate(NightTracker.isNight(p.level()), isElsewhere(p), config);
		double screech = left.screech();
		if (tier >= 2 && nightRate > 0) {
			screech -= nightRate;
			if (screech <= 0) {
				playFrom(p, ModSounds.SCREECH_FAR, SoundSource.HOSTILE, config.falseSenses().falseScreechDistance());
				screech = untilNextScreech(random, config);
			}
		}
		double phantom = left.phantom();
		if (tier >= 3 && nightRate > 0 && canSeePhantoms(p)) {
			phantom -= nightRate;
			if (phantom <= 0) {
				sendPhantom(p, config);
				phantom = untilNextPhantom(random, config);
			}
		}
		p.setAttached(COUNTDOWNS, new Countdowns(sound, screech, phantom));
	}

	/** A phantom beside the real screecher would give itself away, so there is none while that is about. */
	private static boolean canSeePhantoms(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !ScreecherDirector.isVisitNear(p);
	}

	/** Has the player's own client show them a phantom that faces them, if there is a place for one. */
	private static void sendPhantom(ServerPlayer p, HorrorConfig c) {
		ScreecherSpawnPoint.besideOrBehind(p, c.falseSenses().phantomMinDistance(),
				c.falseSenses().phantomMaxDistance()).ifPresent(pos -> {
			Vec3 toPlayer = p.position().subtract(pos);
			float yaw = (float) Math.toDegrees(Math.atan2(-toPlayer.x, toPlayer.z));
			ServerPlayNetworking.send(p, new PhantomPayload(pos, yaw, c.falseSenses().phantomLifetimeTicks(),
					c.falseSenses().phantomVanishDistance(),
					c.falseSenses().phantomStareSeconds() * TICKS_PER_SECOND,
					Lands.screecherColour(p.level(), BlockPos.containing(pos))));
		});
	}

	private static int untilNextSound(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.falseSenses().falseSoundMinSeconds(),
				c.falseSenses().falseSoundMaxSeconds());
	}

	private static int untilNextScreech(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.falseSenses().falseScreechMinSeconds(),
				c.falseSenses().falseScreechMaxSeconds());
	}

	private static int untilNextPhantom(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.falseSenses().phantomMinSeconds(), c.falseSenses().phantomMaxSeconds());
	}

	/** Plays a sound to this player alone, from a random direction. */
	private static void playFrom(ServerPlayer p, Holder<SoundEvent> sound, SoundSource source, double distance) {
		double angle = p.getRandom().nextDouble() * 2 * Math.PI;
		Vec3 pos = p.getEyePosition().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
		ModSounds.playTo(p, sound, source, pos);
	}
}
