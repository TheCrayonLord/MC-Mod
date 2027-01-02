package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.core.DeepOneRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.GroupStage;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import io.github.thecrayonlord.eldritchhorror.world.Shoreline;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Util;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A Deep One: it comes out of the water after players, drags those it hits towards the water and takes
 * their air. It goes only so far from its water, and returns there at dawn or when it has nobody to hunt,
 * to be gone once it is under. Doors stop it, and it never changes a block.
 */
public class DeepOneEntity extends Monster implements GeoEntity {
	private static final int TICKS_PER_SECOND = 20;
	/** The air at which the game has a player take harm from drowning, and which it never goes below. */
	private static final int LEAST_AIR = -20;
	/**
	 * The pace on land, in blocks per tick, is this times the square of the movement speed attribute, as the game
	 * has a monster push forwards by its speed, at its speed. It takes 2% off that push, and friction leaves
	 * 0.6 * 0.91 of the speed from one tick to the next.
	 */
	private static final double LAND_PACE = 0.98 / (1 - 0.6 * 0.91);
	/** The share of the difference between how it swims and how it means to that it makes up each tick. */
	private static final double SWIM_STEERING = 0.2;
	private static final float SWIM_TURN_DEGREES = 20;
	/** The leap with which the game has a swimmer get out over a bank, and how much room above that takes. */
	private static final double LEAP = 0.3;
	private static final double LEAP_ROOM = 0.6;
	/** How often it looks for a way back to its water again if it has none. */
	private static final int REPATH_TICKS = 20;
	private static final String HOME_WATER = "home_water";
	private static final String HAD_WATER = "had_water";
	private static final String VARIANT = "variant";

	private static final EntityDataAccessor<Integer> VARIANT_ID = SynchedEntityData.defineId(DeepOneEntity.class,
			EntityDataSerializers.INT);

	/** The least time between two croaks. Most come within a few seconds of it. */
	private static final int CROAK_TICKS = 30 * TICKS_PER_SECOND;

	private static final String MOVEMENT_CONTROLLER = "movement";
	private static final String ACTION_CONTROLLER = "action";
	/** How long it takes to go over from one way of moving to another, so that it does not jump between them. */
	private static final int GAIT_BLEND_TICKS = 5;
	private static final int ATTACK_BLEND_TICKS = 2;
	private static final String ATTACK_ANIMATION = "attack";
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	/** The shore water that it last came out of, at the surface. Null until it is told, or has looked for some. */
	private @Nullable BlockPos homeWater;
	/** Whether it ever had water of its own. One called far inland has not, and only stays where it is. */
	private boolean hadWater;
	/** The last open water that it swam in, at the surface. Null if it has been in none. */
	private @Nullable BlockPos lastSurface;
	private boolean wasInDeepWater;
	/** Whether it has gone too far from its water, and has not been back in any since. */
	private boolean strayed;
	/** Whether it has turned on a player who struck it on its way back. */
	private boolean fightingBack;
	private boolean returning;
	private int ticksWithoutTarget;
	/** For how long it has been day with no water where it is to go back to. */
	private int ticksStranded;
	/** The players who have hurt it, whom it goes for whatever their stage. */
	private final Set<UUID> attackers = new HashSet<>();

	public DeepOneEntity(EntityType<? extends DeepOneEntity> type, Level level) {
		super(type, level);
		moveControl = new AmphibiousMoveControl(this);
		if (!level.isClientSide()) {
			chooseVariant();
		}
	}

	/** The summon command loads each from a tag without a variant, so one has to be chosen again after that. */
	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
			EntitySpawnReason reason, @Nullable SpawnGroupData group) {
		chooseVariant();
		return super.finalizeSpawn(level, difficulty, reason, group);
	}

	private void chooseVariant() {
		entityData.set(VARIANT_ID, Util.getRandom(DeepOneVariant.values(), getRandom()).ordinal());
	}

	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, c.deepOne().health())
				.add(Attributes.ATTACK_DAMAGE, c.deepOne().damage())
				.add(Attributes.MOVEMENT_SPEED, c.deepOne().landSpeed())
				.add(Attributes.FOLLOW_RANGE, c.deepOne().followRange())
				.add(Attributes.STEP_HEIGHT, 1);
	}

	/* Its water */

	/**
	 * Tells it the surface water that it comes out of. Call this when spawning it, or it finds some itself.
	 * When it leaves other shore water later, that becomes its water instead.
	 */
	public void setHomeWater(BlockPos surfaceWater) {
		homeWater = surfaceWater.immutable();
		hadWater = true;
	}

	/** The water that it goes back to. Null if it was not told, and has yet to look for some. */
	public @Nullable BlockPos homeWater() {
		return homeWater;
	}

	/** Whether it has given up the hunt, at least for now, and is on its way back to its water. */
	public boolean isReturning() {
		return returning;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable(HOME_WATER, BlockPos.CODEC, homeWater);
		output.putBoolean(HAD_WATER, hadWater);
		output.store(VARIANT, DeepOneVariant.CODEC, variant());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		homeWater = input.read(HOME_WATER, BlockPos.CODEC).orElse(null);
		// Before this was saved, every one of them counted as having had some.
		hadWater = input.getBooleanOr(HAD_WATER, homeWater != null);
		entityData.set(VARIANT_ID, input.read(VARIANT, DeepOneVariant.CODEC).orElse(DeepOneVariant.DEFAULT).ordinal());
	}

	/* What it does each tick */

	@Override
	protected void customServerAiStep(ServerLevel level) {
		HorrorConfig c = EldritchHorror.config();
		if (homeWater == null) {
			Shoreline.findNearest(level, position(), c).ifPresentOrElse(this::setHomeWater, () -> homeWater = blockPosition());
		}
		forgetLostTarget(c);
		ticksWithoutTarget = getTarget() == null ? ticksWithoutTarget + 1 : 0;
		boolean dawn = !NightTracker.isNight(level);
		if (isUnderWater() && (dawn || ticksWithoutTarget > c.deepOne().patienceSeconds() * TICKS_PER_SECOND)) {
			discard();
			return;
		}
		ticksStranded = dawn && isStranded(level) ? ticksStranded + 1 : 0;
		if (ticksStranded > c.deepOne().patienceSeconds() * TICKS_PER_SECOND) {
			discard();
			return;
		}
		boolean inDeepWater = isInDeepWater();
		noteWater(level, inDeepWater, c);
		// In any water deep enough to swim in, it is as good as in its own.
		boolean tooFar = !inDeepWater && isTooFarFromWater(this, c);
		fightingBack &= getTarget() != null && !isTooFarFromWater(getTarget(), c);
		strayed = !inDeepWater && (strayed || tooFar && !fightingBack);
		returning = strayed || DeepOneRules.turnsBack(0, dawn, getTarget() != null, c);
		if (tickCount % TICKS_PER_SECOND == 0) {
			markThoseWhoSeeIt(level, c);
		}
	}

	/** Whether the water that it had was drained, or froze. What is not loaded counts as being as it was. */
	private boolean isStranded(ServerLevel level) {
		if (!hadWater) {
			return false;
		}
		// To ask the level itself every tick would keep the land there loaded.
		LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(homeWater.getX()),
				SectionPos.blockToSectionCoord(homeWater.getZ()));
		return chunk != null && !chunk.getFluidState(homeWater).is(FluidTags.WATER);
	}

	/** Makes the shore water that it has just come out of its own. A pond on its way is not, or it could go on from there. */
	private void noteWater(ServerLevel level, boolean inDeepWater, HorrorConfig c) {
		if (inDeepWater) {
			Shoreline.surfaceOver(level, blockPosition()).ifPresent(surface -> lastSurface = surface);
		} else if (wasInDeepWater && lastSurface != null && !lastSurface.equals(homeWater)
				&& Shoreline.isShoreWater(level, lastSurface, c)) {
			setHomeWater(lastSurface);
		}
		wasInDeepWater = inDeepWater;
	}

	/** Whether this is farther from its water than it goes. */
	private boolean isTooFarFromWater(Entity entity, HorrorConfig c) {
		double distance = Vec3.atCenterOf(homeWater).subtract(entity.position()).horizontalDistance();
		return DeepOneRules.turnsBack(distance, false, true, c);
	}

	/** A target that it was given, rather than picked itself, is not otherwise let go of. */
	private void forgetLostTarget(HorrorConfig c) {
		LivingEntity target = getTarget();
		if (target != null && !canHunt(target, c)) {
			setTarget(null);
		}
	}

	/** Whether it can hurt them, and they are no farther off than it ever hunts anyone. */
	private boolean canHunt(LivingEntity target, HorrorConfig c) {
		double reach = Math.max(c.deepOne().followRange(), c.deepOne().spawnMaxDistance());
		return !target.isRemoved() && target.level() == level() && canAttack(target) && target.closerThan(this, reach);
	}

	private boolean isInDeepWater() {
		return isInWater() && (isWater(blockPosition().below()) || isWater(blockPosition().above()));
	}

	private boolean isWater(BlockPos pos) {
		return level().getFluidState(pos).is(FluidTags.WATER);
	}

	private void markThoseWhoSeeIt(ServerLevel level, HorrorConfig c) {
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.closerThan(this, c.deepOne().horrorDistance()) && player.hasLineOfSight(this)) {
				SanityTicker.markSeeingHorror(player);
			}
		}
	}

	/* The hunt */

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new ReturnGoal());
		goalSelector.addGoal(2, new HuntGoal());
		targetSelector.addGoal(1, new NoticeGoal());
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		triggerAnim(ACTION_CONTROLLER, ATTACK_ANIMATION);
		boolean hurt = super.doHurtTarget(level, target);
		if (hurt && target instanceof LivingEntity victim) {
			HorrorConfig c = EldritchHorror.config();
			drag(victim, c.deepOne().pull());
			int air = victim.getAirSupply();
			victim.setAirSupply(Math.min(air, Math.max(LEAST_AIR, air - c.deepOne().airDrainSeconds() * TICKS_PER_SECOND)));
		}
		return hurt;
	}

	/**
	 * Turns on a player who strikes it, whomever it was after, if they are no farther from its water than it goes, and
	 * near enough to be hunted. Else one arrow from afar would call it off its prey. On its way back it may itself be
	 * farther off then, and not give up again for that while they stay within its range.
	 */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (!hurt || !(source.getEntity() instanceof Player player)) {
			return hurt;
		}
		attackers.add(player.getUUID());
		HorrorConfig c = EldritchHorror.config();
		if (canHunt(player, c) && NightTracker.isNight(level) && homeWater != null && !isTooFarFromWater(player, c)) {
			setTarget(player);
			fightingBack |= returning;
			strayed = false;
			returning = false;
		}
		return true;
	}

	/** Sends its victim towards its water in place of away from itself, or down if there is water under them. */
	private void drag(LivingEntity victim, double speed) {
		if (speed <= 0) {
			return;
		}
		if (victim.isInWater() && isWater(victim.blockPosition().below())) {
			victim.setDeltaMovement(0, -speed, 0);
		} else if (homeWater != null) {
			Vec3 way = Vec3.atCenterOf(homeWater).subtract(victim.position()).horizontal().normalize().scale(speed);
			// The blow has already lifted them off the ground, over which they would hardly slide. In water they do.
			victim.setDeltaMovement(way.x, victim.isInWater() ? 0 : victim.getDeltaMovement().y, way.z);
		}
		// Players move on their own client, which has to be told.
		victim.syncVelocity = true;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		HorrorConfig c = EldritchHorror.config();
		int scales = getRandom().nextIntBetweenInclusive(c.deepOne().scaleMin(), c.deepOne().scaleMax());
		if (scales > 0) {
			spawnAtLocation(level, new ItemStack(ModItems.DEEP_SCALE, scales));
		}
		if (getRandom().nextDouble() < c.deepOne().idolChance()) {
			spawnAtLocation(level, ModItems.seaIdol(getRandom().nextIntBetweenInclusive(1, ModItems.SEA_IDOLS)));
		}
	}

	/**
	 * Hunts the nearest player in range, in sight or not, when it has nobody to hunt. Otherwise the bank would hide
	 * them from it under water, and a shut door would send it home rather than have it wait outside. It passes over
	 * those for whom no raid could come yet, and whoever is close to them, unless they have hurt it.
	 */
	private final class NoticeGoal extends NearestAttackableTargetGoal<Player> {
		private NoticeGoal() {
			super(DeepOneEntity.this, Player.class, false, (player, level) -> {
				HorrorConfig c = EldritchHorror.config();
				return attackers.contains(player.getUUID())
						|| GroupStage.effectiveStage(level, player.position(), c) >= c.deepOne().fromStage();
			});
			targetConditions.ignoreLineOfSight();
		}

		/** A raid stays after the player it was sent for. */
		@Override
		public boolean canUse() {
			return getTarget() == null && super.canUse();
		}
	}

	/** Goes after its target and strikes as the game's own monsters do, until it turns back. */
	private final class HuntGoal extends MeleeAttackGoal {
		private HuntGoal() {
			super(DeepOneEntity.this, 1, true);
		}

		@Override
		public boolean canUse() {
			return !returning && getTarget() != null && super.canUse();
		}

		@Override
		public boolean canContinueToUse() {
			return !returning && super.canContinueToUse();
		}

		/** Goals are only chosen afresh every second tick, so the hunt may already be over. */
		@Override
		protected boolean canPerformAttack(LivingEntity target) {
			return !returning && super.canPerformAttack(target);
		}
	}

	/** Goes back to its water, and down to the bed of it. */
	private final class ReturnGoal extends Goal {
		private int untilRepath;

		private ReturnGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return returning && homeWater != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		/** Drops any path that it was following to its target. */
		@Override
		public void start() {
			getNavigation().stop();
			untilRepath = 0;
		}

		/** Goes no farther home once it has somebody to hunt. */
		@Override
		public void stop() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			untilRepath--;
			if (!getNavigation().isDone()) {
				return;
			}
			Vec3 bed = Vec3.atBottomCenterOf(homeWater.below());
			if (untilRepath <= 0) {
				untilRepath = REPATH_TICKS;
				getNavigation().moveTo(bed.x, bed.y, bed.z, 0, 1);
			} else if (isInWater()) {
				// A path ends a little short of where it leads, with its head perhaps still out of the water.
				getMoveControl().setWantedPosition(bed.x, bed.y, bed.z, 1);
			}
		}
	}

	/* Moving. On land it walks as any monster does. */

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new AmphibiousPathNavigation(this, level);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	/** In water its speed is all its own doing, and it neither sinks nor drifts. */
	@Override
	protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
		move(MoverType.SELF, getDeltaMovement());
		Vec3 movement = getDeltaMovement();
		if (horizontalCollision && isFree(movement.x, movement.y + LEAP_ROOM - getY() + oldY, movement.z)) {
			setDeltaMovement(movement.x, LEAP, movement.z);
		}
	}

	private static final class AmphibiousMoveControl extends MoveControl<DeepOneEntity> {
		private AmphibiousMoveControl(DeepOneEntity deepOne) {
			super(deepOne);
		}

		@Override
		public void tick() {
			if (!mob.isInWater()) {
				super.tick();
				return;
			}
			double landSpeed = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
			double pace = LAND_PACE * landSpeed * landSpeed * EldritchHorror.config().deepOne().swimSpeed();
			Vec3 way = operation == Operation.WAIT ? Vec3.ZERO
					: new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
			operation = Operation.WAIT;
			if (way.length() > pace) {
				way = way.normalize().scale(pace);
			}
			mob.setDeltaMovement(mob.getDeltaMovement().lerp(way, SWIM_STEERING));
			// Navigation goes by this to tell when it is stuck. It also sets the push forwards, of which there is none.
			mob.setSpeed((float) pace);
			mob.setZza(0);
			if (way.horizontalDistanceSqr() > 1e-6) {
				float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
				mob.setYRot(Approach.degrees(mob.getYRot(), yaw, SWIM_TURN_DEGREES));
				mob.yBodyRot = mob.getYRot();
			}
		}
	}

	/* Staying by its water: nothing carries it off. */

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	/* Leaving blocks, doors and items alone. Its navigation opens no doors. */

	/** Falls neither hurt it nor trample what it lands on. */
	@Override
	protected void checkFallDamage(boolean onGround, BlockState onState, BlockPos pos) {
		if (onGround) {
			resetFallDistance();
		}
	}

	/** Keeps it from crushing turtle eggs. */
	@Override
	public boolean isSteppingCarefully() {
		return true;
	}

	/** Keeps it from opening doors by way of pressure plates and tripwires. */
	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	/** Keeps it from melting powder snow and emptying cauldrons when on fire. */
	@Override
	public boolean mayInteract(ServerLevel level, BlockPos pos) {
		return false;
	}

	@Override
	public boolean canPickUpLoot() {
		return false;
	}

	/* Its voice */

	/** Nothing is heard of it in water, neither its voice nor its swimming. */
	@Override
	public void playSound(SoundEvent sound, float volume, float pitch) {
		if (!isInWater()) {
			super.playSound(sound, volume, pitch);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return ModSounds.DEEP_ONE_CROAK.value();
	}

	@Override
	public int getAmbientSoundInterval() {
		return CROAK_TICKS;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.DEEP_ONE_HURT.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.DEEP_ONE_HURT.value();
	}

	/* Its look. The names are those of the animations that its model must have. */

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(VARIANT_ID, DeepOneVariant.DEFAULT.ordinal());
	}

	/** Chosen at random when it is made, and kept for good. */
	public DeepOneVariant variant() {
		return DeepOneVariant.byId(entityData.get(VARIANT_ID));
	}

	/**
	 * The game's own flag for swimming, which clients are told of, is set while it is in water deep enough to swim in.
	 * It stays upright in shallower water.
	 */
	@Override
	public void updateSwimming() {
		if (!level().isClientSide()) {
			setSwimming(isInDeepWater());
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<DeepOneEntity>(MOVEMENT_CONTROLLER, GAIT_BLEND_TICKS, test -> {
			if (test.animatable().isSwimming()) {
				return test.setAndContinue(SWIM);
			}
			return test.setAndContinue(test.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<DeepOneEntity>(ACTION_CONTROLLER, ATTACK_BLEND_TICKS, test -> PlayState.STOP)
				.triggerableAnim(ATTACK_ANIMATION, RawAnimation.begin().thenPlay(ATTACK_ANIMATION)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
