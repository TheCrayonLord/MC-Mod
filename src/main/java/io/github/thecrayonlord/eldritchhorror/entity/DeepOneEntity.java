package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.DeepOneRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import io.github.thecrayonlord.eldritchhorror.world.Shoreline;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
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
import net.minecraft.world.level.block.state.BlockState;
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
	/** The pace on land, in blocks per tick, that a point of the movement speed attribute comes to, or near enough. */
	private static final double PACE = 0.5;
	/** The share of the difference between how it swims and how it means to that it makes up each tick. */
	private static final double SWIM_STEERING = 0.2;
	private static final float SWIM_TURN_DEGREES = 20;
	/** The leap with which the game has a swimmer get out over a bank, and how much room above that takes. */
	private static final double LEAP = 0.3;
	private static final double LEAP_ROOM = 0.6;
	/** How often it looks for a way back to its water again if it has none. */
	private static final int REPATH_TICKS = 20;
	private static final String HOME_WATER = "home_water";

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	/** The water that it came out of, at the surface. Null until it is told, or has looked for some. */
	private @Nullable BlockPos homeWater;
	/** Whether it has gone too far from its water, and has not been back in any since. */
	private boolean strayed;
	private boolean returning;
	private int ticksWithoutTarget;

	public DeepOneEntity(EntityType<? extends DeepOneEntity> type, Level level) {
		super(type, level);
		moveControl = new AmphibiousMoveControl(this);
	}

	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, c.deepOneHealth())
				.add(Attributes.ATTACK_DAMAGE, c.deepOneDamage())
				.add(Attributes.MOVEMENT_SPEED, c.deepOneLandSpeed())
				.add(Attributes.FOLLOW_RANGE, c.deepOneFollowRange())
				.add(Attributes.STEP_HEIGHT, 1);
	}

	/* Its water */

	/** Tells it the surface water that it comes out of. Call this when spawning it, or it finds some itself. */
	public void setHomeWater(BlockPos surfaceWater) {
		homeWater = surfaceWater.immutable();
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
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		homeWater = input.read(HOME_WATER, BlockPos.CODEC).orElse(null);
	}

	/* What it does each tick */

	@Override
	protected void customServerAiStep(ServerLevel level) {
		HorrorConfig c = EldritchHorror.config();
		if (homeWater == null) {
			homeWater = Shoreline.findNearest(level, position(), c).orElse(blockPosition());
		}
		forgetLostTarget(c);
		ticksWithoutTarget = getTarget() == null ? ticksWithoutTarget + 1 : 0;
		boolean dawn = !NightTracker.isNight(level);
		if (isUnderWater() && (dawn || ticksWithoutTarget > c.deepOnePatienceSeconds() * TICKS_PER_SECOND)) {
			discard();
			return;
		}
		// In any water deep enough to swim in, it is as good as in its own.
		double fromWater = isInDeepWater() ? 0 : Vec3.atCenterOf(homeWater).subtract(position()).horizontalDistance();
		strayed = fromWater > 0 && (strayed || DeepOneRules.turnsBack(fromWater, false, true, c));
		returning = strayed || DeepOneRules.turnsBack(fromWater, dawn, getTarget() != null, c);
		if (tickCount % TICKS_PER_SECOND == 0) {
			markThoseWhoSeeIt(level, c);
		}
	}

	/** A target that it was given, rather than picked itself, is not otherwise let go of. */
	private void forgetLostTarget(HorrorConfig c) {
		LivingEntity target = getTarget();
		double reach = Math.max(c.deepOneFollowRange(), c.deepOneSpawnMaxDistance());
		if (target != null && (target.isRemoved() || target.level() != level() || !canAttack(target)
				|| !target.closerThan(this, reach))) {
			setTarget(null);
		}
	}

	private boolean isInDeepWater() {
		return isInWater() && (isWater(blockPosition().below()) || isWater(blockPosition().above()));
	}

	private boolean isWater(BlockPos pos) {
		return level().getFluidState(pos).is(FluidTags.WATER);
	}

	private void markThoseWhoSeeIt(ServerLevel level, HorrorConfig c) {
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.closerThan(this, c.deepOneHorrorDistance()) && player.hasLineOfSight(this)) {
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
		boolean hurt = super.doHurtTarget(level, target);
		if (hurt && target instanceof LivingEntity victim) {
			HorrorConfig c = EldritchHorror.config();
			drag(victim, c.deepOnePull());
			int air = victim.getAirSupply();
			victim.setAirSupply(Math.min(air, Math.max(LEAST_AIR, air - c.deepOneAirDrainSeconds() * TICKS_PER_SECOND)));
		}
		return hurt;
	}

	/** Sends its victim towards its water in place of away from itself, or down if they are in water. */
	private void drag(LivingEntity victim, double speed) {
		if (speed <= 0) {
			return;
		}
		if (victim.isInWater()) {
			victim.setDeltaMovement(0, -speed, 0);
		} else if (homeWater != null) {
			Vec3 way = Vec3.atCenterOf(homeWater).subtract(victim.position()).horizontal().normalize().scale(speed);
			// The blow has already lifted them off the ground, over which they would hardly slide.
			victim.setDeltaMovement(way.x, victim.getDeltaMovement().y, way.z);
		}
		// Players move on their own client, which has to be told.
		victim.syncVelocity = true;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		HorrorConfig c = EldritchHorror.config();
		int scales = getRandom().nextIntBetweenInclusive(c.deepOneScaleMin(), c.deepOneScaleMax());
		if (scales > 0) {
			spawnAtLocation(level, new ItemStack(ModItems.DEEP_SCALE, scales));
		}
	}

	/**
	 * Hunts the nearest player in range, in sight or not. Otherwise the bank would hide them from it under water,
	 * and a shut door would send it home rather than have it wait outside.
	 */
	private final class NoticeGoal extends NearestAttackableTargetGoal<Player> {
		private NoticeGoal() {
			super(DeepOneEntity.this, Player.class, false);
			targetConditions.ignoreLineOfSight();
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
			double pace = mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * PACE * EldritchHorror.config().deepOneSwimSpeed();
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
				mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, SWIM_TURN_DEGREES));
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

	/* Animation */

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// It has no model yet, and so no animations.
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
