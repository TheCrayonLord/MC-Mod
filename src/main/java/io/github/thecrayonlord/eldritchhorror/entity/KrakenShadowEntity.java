package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * The shape of the kraken, deep under a boat. Nothing can touch it, aim at it or hurt it, and it does nothing by
 * itself: whoever runs the encounter moves it with {@link #glideTo}. Left alone, it goes down and is gone.
 */
public class KrakenShadowEntity extends Entity implements GeoEntity {
	/** How long it waits to be moved again before it takes its encounter to be over. */
	private static final int FORGOTTEN_TICKS = 20;
	private static final int SINK_TICKS = 20;
	private static final double SINK_SPEED = 0.3;
	/** The farthest it glides in a tick: faster than any boat is rowed. */
	private static final double GLIDE_SPEED = 0.6;
	/** The most that it turns in a tick, in degrees. Anything so large is slow to come about. */
	private static final float TURN_SPEED = 2;
	private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private int ticksAlone;
	private int ticksSinking;
	private boolean sinking;
	/** How clearly it is seen, from 0 to 1, now and a tick ago. For clients only. */
	private float clearness;
	private float clearnessBefore;

	public KrakenShadowEntity(EntityType<? extends KrakenShadowEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** To be called every tick while the encounter goes on. It goes no farther than land that is loaded. */
	public void glideTo(Vec3 place) {
		ticksAlone = 0;
		Vec3 way = place.subtract(position());
		Vec3 next = way.length() > GLIDE_SPEED ? position().add(way.normalize().scale(GLIDE_SPEED)) : place;
		if (!sinking && ((ServerLevel) level()).isPositionEntityTicking(BlockPos.containing(next))) {
			if (way.horizontalDistanceSqr() > 1.0E-4) {
				float heading = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
				setYRot(Mth.approachDegrees(getYRot(), heading, TURN_SPEED));
			}
			setPos(next);
		}
	}

	/** Has it go down and be gone. */
	public void sink() {
		sinking = true;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clearnessBefore = clearness;
			// Clients are not told that it sinks, but they see it go down.
			clearness = Mth.approach(clearness, yo - getY() > SINK_SPEED / 2 ? 0 : 1, 1F / SINK_TICKS);
			return;
		}
		if (++ticksAlone > FORGOTTEN_TICKS) {
			sink();
		}
		if (sinking) {
			setPos(position().add(0, -SINK_SPEED, 0));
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

	public float clearness(float partialTick) {
		return Mth.lerp(partialTick, clearnessBefore, clearness);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KrakenShadowEntity>("movement", 0, test -> test.setAndContinue(SWIM)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
