package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.EnumSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** The warning signs of the night before a player's next stage. */
public final class Omens {
	private static final int REFRESH_INTERVAL = 20;

	/** Ahead of everything an animal does by itself, fleeing included. */
	private static final int STARE_PRIORITY = -1;

	/** The index of the player's latest omen night. */
	private static final AttachmentType<Long> OMEN_NIGHT = AttachmentRegistry.create(
			EldritchHorror.id("omen_night"), builder -> builder.persistent(Codec.LONG).copyOnDeath());

	private Omens() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Omens::tickAll);
	}

	/** Makes the current night an omen night for this player, until dawn. */
	public static void begin(ServerPlayer p, int upcomingStage) {
		EldritchHorror.LOG.debug("Omen of stage {} for {}", upcomingStage, p.getPlainTextName());
		p.setAttached(OMEN_NIGHT, NightTracker.nightIndex(p.level()));
		playDrone(p);
	}

	public static boolean isActive(ServerPlayer p) {
		Long omenNight = p.getAttached(OMEN_NIGHT);
		return omenNight != null && NightTracker.isNight(p.level()) && omenNight == NightTracker.nightIndex(p.level());
	}

	/** Plays the low drone that opens an omen night, to this player only. */
	private static void playDrone(ServerPlayer p) {
		ModSounds.playTo(p, ModSounds.OMEN_DRONE, SoundSource.AMBIENT, p.getEyePosition());
	}

	private static void tickAll(MinecraftServer server) {
		if (server.getTickCount() % REFRESH_INTERVAL != 0) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (isActive(player)) {
				hushAndTurnMobs(player);
			}
		}
	}

	private static void hushAndTurnMobs(ServerPlayer player) {
		AABB reach = player.getBoundingBox().inflate(EldritchHorror.config().nights().omenRadius());
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, reach, mob -> inReach(mob, player))) {
			// Ambient sounds only play once this has counted up past zero, which takes longer than a refresh.
			mob.ambientSoundTime = -mob.getAmbientSoundInterval();
			if (mob instanceof Animal animal && !(mob instanceof Enemy)) {
				makeStare(animal, player);
			}
		}
	}

	private static boolean inReach(Mob mob, ServerPlayer player) {
		return mob.closerThan(player, EldritchHorror.config().nights().omenRadius());
	}

	private static void makeStare(Animal animal, ServerPlayer player) {
		boolean alreadyStaring = animal.getGoalSelector().getAvailableGoals().stream()
				.anyMatch(goal -> goal.getGoal() instanceof StareGoal stare && stare.canUse());
		if (!alreadyStaring) {
			animal.removeAllGoals(goal -> goal instanceof StareGoal);
			animal.getGoalSelector().addGoal(STARE_PRIORITY, new StareGoal(animal, player));
		}
	}

	/** Holds an animal still, facing the player, until the omen night ends or they part. */
	private static final class StareGoal extends Goal {
		private final Animal animal;
		private @Nullable ServerPlayer player;

		StareGoal(Animal animal, ServerPlayer player) {
			this.animal = animal;
			this.player = player;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return player != null && player.isAlive() && !player.isRemoved() && player.level() == animal.level()
					&& animal.getTarget() == null
					&& inReach(animal, player)
					&& isActive(player);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		@SuppressWarnings("unchecked")
		public void start() {
			// Ends anything already under way, such as a goat lining up a charge.
			((Brain<Animal>) animal.getBrain()).stopAll(getServerLevel(animal), animal);
		}

		@Override
		public void tick() {
			animal.getNavigation().stop();
			animal.getLookControl().setLookAt(player);
			// The head only turns so far from the body, and some animals barely turn it at all.
			float towardsPlayer = (float) (Mth.atan2(player.getZ() - animal.getZ(), player.getX() - animal.getX())
					* Mth.RAD_TO_DEG) - 90;
			animal.setYBodyRot(Approach.degrees(animal.yBodyRot, towardsPlayer, animal.getHeadRotSpeed()));
			// Some animals are driven by memories rather than goals. A position is used, not the player,
			// because they drop a target that they cannot see.
			animal.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
			animal.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(player.getEyePosition()));
			putOff(MemoryModuleType.RAM_COOLDOWN_TICKS);
			putOff(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS);
		}

		/** Keeps a cooldown from running out. Ignored by animals that do not have it. */
		private void putOff(MemoryModuleType<Integer> cooldown) {
			Brain<?> brain = animal.getBrain();
			if (brain.checkMemory(cooldown, MemoryStatus.REGISTERED)
					&& brain.getMemory(cooldown).orElse(0) < REFRESH_INTERVAL) {
				brain.setMemory(cooldown, REFRESH_INTERVAL);
			}
		}

		@Override
		public void stop() {
			// Spent: a new goal is given if the animal is still to stare. Lets go of the player.
			player = null;
		}
	}
}
