package io.github.thecrayonlord.eldritchhorror.sound;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The mod's sounds, and how to play one to a single player or to all around. */
public final class ModSounds {
	public static final Holder<SoundEvent> WHISPER = create("whisper");
	public static final Holder<SoundEvent> FALSE_FOOTSTEPS = create("false_footsteps");
	public static final Holder<SoundEvent> SCREECH_FAR = create("screech_far");
	public static final Holder<SoundEvent> SCREECH_NEAR = create("screech_near");
	public static final Holder<SoundEvent> OMEN_DRONE = create("omen_drone");
	public static final Holder<SoundEvent> DEEP_ONE_CROAK = create("deep_one_croak");
	public static final Holder<SoundEvent> DEEP_ONE_HURT = create("deep_one_hurt");
	public static final Holder<SoundEvent> KRAKEN_RUMBLE = create("kraken_rumble");
	public static final Holder<SoundEvent> KRAKEN_RISE = create("kraken_rise");
	public static final Holder<SoundEvent> KRAKEN_HURT = create("kraken_hurt");
	public static final Holder<SoundEvent> KRAKEN_CRUSH = create("kraken_crush");

	/** How far a sound at volume 1 carries. Each further 1 of volume carries it as far again. */
	private static final double RANGE_PER_VOLUME = 16;

	/** How far a sound carries compared with how far off it is: enough to be faint but clear. */
	private static final double RANGE_PER_DISTANCE = 1.5;

	private ModSounds() {
	}

	public static void register() {
		// Loading this class registers the sounds.
	}

	/** Plays a sound at a place to this player and nobody else, loud enough for them to hear it. */
	public static void playTo(ServerPlayer p, Holder<SoundEvent> sound, SoundSource source, Vec3 pos) {
		double distance = pos.distanceTo(p.getEyePosition());
		float volume = (float) Math.max(1, distance * RANGE_PER_DISTANCE / RANGE_PER_VOLUME);
		p.connection.send(new ClientboundSoundPacket(sound, source, pos.x, pos.y, pos.z, volume, 1,
				p.getRandom().nextLong()));
	}

	/** Plays a sound at a place to everyone within this many blocks of it. */
	public static void playAround(ServerLevel level, Holder<SoundEvent> sound, SoundSource source, Vec3 pos,
			double range) {
		playAround(level, sound, source, pos, range, 1);
	}

	/** The same, higher or lower than it was recorded, and so faster or slower. The game goes no lower than 0.5. */
	public static void playAround(ServerLevel level, Holder<SoundEvent> sound, SoundSource source, Vec3 pos,
			double range, float pitch) {
		float volume = (float) Math.max(1, range / RANGE_PER_VOLUME);
		level.playSound(null, pos.x, pos.y, pos.z, sound, source, volume, pitch);
	}

	private static Holder<SoundEvent> create(String name) {
		Identifier id = EldritchHorror.id(name);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
