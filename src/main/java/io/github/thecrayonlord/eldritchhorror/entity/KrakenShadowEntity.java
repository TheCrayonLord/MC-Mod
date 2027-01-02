package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The body of the kraken, deep under a boat. Its place is where its beak is, in the middle of its crown of arms, and it
 * faces the way that its mantle points. Nothing can touch it, aim at it or hurt it, and it does nothing by
 * itself: whoever runs the encounter moves it with {@link #glideTo}. Left alone, it goes down and is gone.
 */
public class KrakenShadowEntity extends Entity implements GeoEntity {
	/** What its crown of arms does. */
	public enum Crown {
		/** It trails behind, as the body swims mantle first. */
		SWIMMING,
		/** It is turned up, with the arms spread, to prey above it. */
		REACHING_UP,
		/** The same down, to prey below it. */
		REACHING_DOWN
	}

	/** How long it waits to be moved again before it takes its encounter to be over. */
	private static final int FORGOTTEN_TICKS = 20;
	private static final int FADE_TICKS = 30;
	/** A little longer than it takes to fade, as clients hear late that it sinks. */
	static final int SINK_TICKS = FADE_TICKS + 4;
	private static final double SINK_SPEED = 0.3;
	/** The farthest it glides in a tick: faster than any boat is rowed. */
	private static final double GLIDE_SPEED = 0.6;
	/** How fast it drifts before it faces the way that it is to go. */
	private static final double DRIFT_SPEED = 0.05;
	/** So near to its place, in blocks, it no longer turns towards that: it only comes to lie in line with its way there. */
	private static final double NEAR = 0.5;
	/** The most that it turns in a tick, in degrees. Anything so large is slow to come about. */
	private static final float TURN_SPEED = 4.5F;
	private static final EntityDataAccessor<Boolean> SINKING = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> CROWN = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.INT);
	/** How far its beak is open, from 0 to 1. */
	private static final EntityDataAccessor<Float> OPEN = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.FLOAT);
	/** How often it has bitten. */
	private static final EntityDataAccessor<Integer> BITES = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.INT);
	/** So near to its place it lies the way it is told to, and not the way it came. */
	private static final double ABOUT_THERE = 3;
	/** How long it takes to turn its crown to its prey, to open its beak, and to snap it shut and open it again. */
	private static final int TURN_TICKS = 25;
	private static final int OPEN_TICKS = 10;
	private static final int SNAP_TICKS = 8;
	/** How much of a snap it is shut for. */
	private static final float SNAPPED = 0.3F;
	private static final int BLEND_TICKS = 25;
	private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
	private static final RawAnimation REACH = RawAnimation.begin().thenLoop("reach");

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private int ticksAlone;
	/** Which way it last had to go, or not a number before it was ever told. */
	private float heading = Float.NaN;
	private int ticksSinking;
	private final Fading clearness = new Fading();
	/** Which way its crown is turned, from -1 for down to 1 for up, now and a tick ago. For clients only. */
	private float turned;
	private float turnedBefore;
	/** How far its beak is open, now and a tick ago. */
	private float open;
	private float openBefore;
	private int bitesSeen;
	private int ticksSinceBite = SNAP_TICKS;

	public KrakenShadowEntity(EntityType<? extends KrakenShadowEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/**
	 * To be called every tick while the encounter goes on. It goes no farther than land that is loaded.
	 *
	 * @param lie which way its mantle is to point once it is there, or null if that is to be the way it goes
	 */
	public void glideTo(Vec3 place, @Nullable Float lie) {
		ticksAlone = 0;
		if (entityData.get(SINKING)) {
			return;
		}
		Vec3 way = place.subtract(position());
		double off = way.horizontalDistance();
		if (lie != null && off <= ABOUT_THERE) {
			heading = lie;
		} else if (off > NEAR) {
			heading = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		} else if (Float.isNaN(heading)) {
			heading = getYRot();
		}
		setYRot(Mth.approachDegrees(getYRot(), heading, TURN_SPEED));
		// It goes as fast as it faces the way. While it still comes about, it drifts.
		double facing = off > NEAR ? way.dot(Vec3.directionFromRotation(0, getYRot())) / off : 1;
		double speed = off > NEAR ? Math.max(DRIFT_SPEED, GLIDE_SPEED * facing) : GLIDE_SPEED;
		double share = Math.min(1, speed / Math.max(off, 1.0E-9));
		Vec3 next = position().add(way.x * share, Math.clamp(way.y, -GLIDE_SPEED, GLIDE_SPEED), way.z * share);
		if (((ServerLevel) level()).isPositionEntityTicking(BlockPos.containing(next))) {
			setPos(next);
		}
	}

	public void reach(Crown crown) {
		entityData.set(CROWN, crown.ordinal());
	}

	public Crown reaches() {
		return Crown.values()[entityData.get(CROWN)];
	}

	/** Has its beak open this far, from 0 to 1. */
	public void open(float share) {
		entityData.set(OPEN, share);
	}

	/** How far its beak is to be open, from 0 to 1, when it does not just bite. */
	public float opens() {
		return entityData.get(OPEN);
	}

	/** Has its beak snap shut once. */
	public void bite() {
		entityData.set(BITES, bites() + 1);
	}

	public int bites() {
		return entityData.get(BITES);
	}

	/** Has it go down and be gone. */
	public void sink() {
		entityData.set(SINKING, true);
	}

	@Override
	public void tick() {
		super.tick();
		clearness.tick(!entityData.get(SINKING), FADE_TICKS);
		turnedBefore = turned;
		turned = Mth.approach(turned, switch (reaches()) {
			case SWIMMING -> 0;
			case REACHING_UP -> 1;
			case REACHING_DOWN -> -1;
		}, 1F / TURN_TICKS);
		openBefore = open;
		ticksSinceBite = bites() == bitesSeen ? Math.min(ticksSinceBite + 1, SNAP_TICKS) : 0;
		bitesSeen = bites();
		open = ticksSinceBite < SNAPPED * SNAP_TICKS ? 0 : Mth.approach(open, opens(),
				ticksSinceBite < SNAP_TICKS ? 1 / ((1 - SNAPPED) * SNAP_TICKS) : 1F / OPEN_TICKS);
		if (level().isClientSide()) {
			return;
		}
		if (++ticksAlone > FORGOTTEN_TICKS) {
			sink();
		}
		if (entityData.get(SINKING)) {
			Vec3 lower = position().add(0, -SINK_SPEED, 0);
			// In the floor it would not be seen for the last of its fading.
			if (level().getFluidState(BlockPos.containing(lower)).is(FluidTags.WATER)) {
				setPos(lower);
			}
			if (++ticksSinking >= SINK_TICKS) {
				discard();
			}
		}
	}

	/* Nothing can be done with it. That it cannot be ridden, named or saved also follows from its type not being saved. */

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public void push(Entity other) {
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE_ENTITY;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected boolean couldAcceptPassenger() {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public void setCustomName(@Nullable Component name) {
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(SINKING, false);
		data.define(CROWN, Crown.SWIMMING.ordinal());
		data.define(OPEN, 0F);
		data.define(BITES, 0);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	/** So that clients see it glide, and not jump from one place to the next that they hear of. */
	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this);
	}

	/** How clearly it is seen, from 0 to 1. It starts from 0 for every viewer, whenever they first see it. */
	public float clearness(float partialTick) {
		return clearness.at(partialTick);
	}

	/** Which way its crown is turned: 0 to what lies behind its mantle, 1 straight up, and -1 straight down. */
	public float turned(float partialTick) {
		return Mth.lerp(partialTick, turnedBefore, turned);
	}

	/** How far its beak is open, from 0 to 1. */
	public float opened(float partialTick) {
		return Mth.lerp(partialTick, openBefore, open);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KrakenShadowEntity>("movement", BLEND_TICKS, test ->
				test.setAndContinue(test.animatable().reaches() == Crown.SWIMMING ? SWIM : REACH)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
