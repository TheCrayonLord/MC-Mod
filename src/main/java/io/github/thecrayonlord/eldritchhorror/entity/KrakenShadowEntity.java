package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The body of the kraken, deep under a boat. Its place is where its beak is, in the middle of its crown of arms, and it
 * faces the way that its mantle points. It does nothing by itself: whoever runs the encounter moves it with
 * {@link #glideTo}. Left alone, it goes down and is gone.
 *
 * <p>Nothing can touch it, aim at it or hurt it until it has come for its prey. From then on its beak can be struck, and
 * no other part of it. It has no health of its own: whoever runs the encounter hears of each blow.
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

	/** What to do about a blow on its beak. */
	@FunctionalInterface
	public interface Struck {
		/** False if that does nothing. */
		boolean by(DamageSource source, float damage);
	}

	/**
	 * What of it can be struck, in blocks: a box this wide round its beak, from a little behind the middle of that to its
	 * tip, whichever way it is turned. KrakenAssetsTest compares it with what is drawn.
	 */
	public static final double BEAK_WIDTH = 2.6;
	public static final double BEAK_BEHIND = 0.6;
	public static final double BEAK_AHEAD = 1.8;
	/** How long it writhes as it dies, and how fast it goes down in that. At the end it fades as it does when it sinks. */
	public static final int THROE_TICKS = 93;
	private static final double THROE_SPEED = 0.06;
	/** How long its beak starts back from a blow. */
	private static final int FLINCH_TICKS = 7;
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
	/** Whether its beak can be struck. */
	private static final EntityDataAccessor<Boolean> STRIKABLE = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.BOOLEAN);
	/** Whether all its tentacles are cut, and it lies there defenceless. */
	private static final EntityDataAccessor<Boolean> EXPOSED = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DYING = SynchedEntityData.defineId(KrakenShadowEntity.class,
			EntityDataSerializers.BOOLEAN);
	/** How often its beak was hurt. */
	private static final EntityDataAccessor<Integer> HURTS = SynchedEntityData.defineId(KrakenShadowEntity.class,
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
	/** It starts up at once as it dies. An animation begins only when the blend before it is over. */
	public static final int THROE_BLEND_TICKS = 3;
	private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
	private static final RawAnimation REACH = RawAnimation.begin().thenLoop("reach");
	private static final RawAnimation SLACK = RawAnimation.begin().thenLoop("slack");
	private static final RawAnimation DIE = RawAnimation.begin().thenPlayAndHold("die");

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
	private int hurtsSeen;
	private int ticksSinceHurt = FLINCH_TICKS;
	private int ticksDying;
	private Struck struck = (source, damage) -> false;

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
		if (entityData.get(SINKING) || isDying()) {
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
		setYRot(Approach.degrees(getYRot(), heading, TURN_SPEED));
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
		entityData.set(STRIKABLE, false);
	}

	/* Its beak */

	public void whenStruck(Struck struck) {
		this.struck = struck;
	}

	/** From now on its beak can be struck, until it sinks or dies. */
	public void setStrikable() {
		if (!entityData.get(SINKING) && !isDying()) {
			entityData.set(STRIKABLE, true);
		}
	}

	public boolean isStrikable() {
		return entityData.get(STRIKABLE);
	}

	/** Has it lie there with its arms slack, as it has no tentacles left to guard it. */
	public void expose() {
		entityData.set(EXPOSED, true);
		open(1);
	}

	public boolean isExposed() {
		return entityData.get(EXPOSED);
	}

	/** Has it writhe, go down and be gone. */
	public void die() {
		entityData.set(DYING, true);
		entityData.set(STRIKABLE, false);
		open(1);
	}

	public boolean isDying() {
		return entityData.get(DYING);
	}

	/** How often its beak was hurt. */
	public int hurts() {
		return entityData.get(HURTS);
	}

	@Override
	protected AABB makeBoundingBox(Vec3 place) {
		// The game asks for this before there are any values.
		if (entityData == null || !isStrikable()) {
			return super.makeBoundingBox(place);
		}
		boolean down = reaches() == Crown.REACHING_DOWN;
		double half = BEAK_WIDTH / 2;
		return new AABB(place.x - half, place.y - (down ? BEAK_AHEAD : BEAK_BEHIND), place.z - half,
				place.x + half, place.y + (down ? BEAK_BEHIND : BEAK_AHEAD), place.z + half);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> changed) {
		super.onSyncedDataUpdated(changed);
		if (STRIKABLE.equals(changed) || CROWN.equals(changed)) {
			setBoundingBox(makeBoundingBox());
		}
	}

	@Override
	public boolean isPickable() {
		return isStrikable() && !isRemoved();
	}

	@Override
	public boolean isAttackable() {
		return isStrikable();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!isStrikable() || !struck.by(source, damage)) {
			return false;
		}
		entityData.set(HURTS, hurts() + 1);
		playSound(ModSounds.KRAKEN_HURT.value(), 1.5F, 0.7F);
		return true;
	}

	@Override
	public SoundSource getSoundSource() {
		return SoundSource.HOSTILE;
	}

	/**
	 * Leaves out of what a look may have found either its beak or its tentacles. Those are easier to aim at than they are
	 * wide, so that one whom they hold at the beak would strike them wherever they look. There, they strike a tentacle
	 * if they truly look at it, and else the beak if they look at that.
	 */
	public static List<Entity> aimedAt(List<Entity> found, Vec3 from, Vec3 to) {
		double beak = nearest(found, KrakenShadowEntity.class, from, to);
		if (beak == Double.MAX_VALUE) {
			return found;
		}
		double tentacle = nearest(found, KrakenTentacleEntity.class, from, to);
		// Who is in its mouth, at no distance, looks out of it.
		boolean atTentacle = tentacle < beak || beak == 0 && tentacle < Double.MAX_VALUE;
		Class<?> other = atTentacle ? KrakenShadowEntity.class : KrakenTentacleEntity.class;
		return found.stream().filter(entity -> !other.isInstance(entity)).toList();
	}

	/** The square of how far it is to the nearest of this kind that is looked at, and a great number if none is. */
	private static double nearest(List<Entity> found, Class<?> kind, Vec3 from, Vec3 to) {
		return found.stream().filter(kind::isInstance).map(Entity::getBoundingBox)
				.mapToDouble(box -> box.contains(from) ? 0
						: box.clip(from, to).map(from::distanceToSqr).orElse(Double.MAX_VALUE))
				.min().orElse(Double.MAX_VALUE);
	}

	@Override
	public void tick() {
		super.tick();
		boolean dies = isDying();
		ticksDying += dies ? 1 : 0;
		clearness.tick(!entityData.get(SINKING) && ticksDying < THROE_TICKS - SINK_TICKS, FADE_TICKS);
		ticksSinceHurt = hurts() == hurtsSeen ? Math.min(ticksSinceHurt + 1, FLINCH_TICKS) : 0;
		hurtsSeen = hurts();
		turnedBefore = turned;
		turned = Approach.value(turned, switch (reaches()) {
			case SWIMMING -> 0;
			case REACHING_UP -> 1;
			case REACHING_DOWN -> -1;
		}, 1F / TURN_TICKS);
		openBefore = open;
		ticksSinceBite = bites() == bitesSeen ? Math.min(ticksSinceBite + 1, SNAP_TICKS) : 0;
		bitesSeen = bites();
		open = ticksSinceBite < SNAPPED * SNAP_TICKS ? 0 : Approach.value(open, opens(),
				ticksSinceBite < SNAP_TICKS ? 1 / ((1 - SNAPPED) * SNAP_TICKS) : 1F / OPEN_TICKS);
		if (level().isClientSide()) {
			return;
		}
		if (dies) {
			goDown(THROE_SPEED);
			if (ticksDying >= THROE_TICKS) {
				discard();
			}
			return;
		}
		if (++ticksAlone > FORGOTTEN_TICKS) {
			sink();
		}
		if (entityData.get(SINKING)) {
			goDown(SINK_SPEED);
			if (++ticksSinking >= SINK_TICKS) {
				discard();
			}
		}
	}

	private void goDown(double by) {
		Vec3 lower = position().add(0, -by, 0);
		// In the floor it would not be seen for the last of its fading.
		if (level().getFluidState(BlockPos.containing(lower)).is(FluidTags.WATER)) {
			setPos(lower);
		}
	}

	/* Nothing else can be done with it. That it cannot be ridden, named or saved also follows from its type not being saved. */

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
		data.define(STRIKABLE, false);
		data.define(EXPOSED, false);
		data.define(DYING, false);
		data.define(HURTS, 0);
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

	/** How far it starts back from a blow on its beak: 0 when it does not, and 1 at the most. */
	public float flinches(float partialTick) {
		float since = (ticksSinceHurt + partialTick) / FLINCH_TICKS;
		return since >= 1 ? 0 : Mth.sin((float) Math.PI * (1 - since) * (1 - since));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KrakenShadowEntity>("movement", BLEND_TICKS, test -> {
			test.controller().setTransitionTicks(test.animatable().isDying() ? THROE_BLEND_TICKS : BLEND_TICKS);
			return test.setAndContinue(test.animatable().seenTo());
		}));
	}

	private RawAnimation seenTo() {
		return isDying() ? DIE : isExposed() ? SLACK : reaches() == Crown.SWIMMING ? SWIM : REACH;
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
