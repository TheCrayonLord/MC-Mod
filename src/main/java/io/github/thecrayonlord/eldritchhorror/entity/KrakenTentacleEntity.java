package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * One tentacle of the kraken, which grows from the crown of its body, and can be cut. One for a boat stands where it rose
 * through the surface, and that is where it can be struck. One that holds a swimmer can be struck from the crown to them. It hurts nobody,
 * and only players can hurt it. What it does is decided by whoever runs the encounter, with {@link #tend}. Left alone,
 * it sinks.
 *
 * <p>It is no mob, so it has no mind, cannot be leashed, and does not despawn.
 */
public class KrakenTentacleEntity extends LivingEntity implements GeoEntity {
	/** What it is seen to do. Its health is no part of this: one that is cut sinks as any other does. */
	public enum State {
		/** Coming up out of the water. It has hold of the boat already, if that is within its reach. */
		RISING,
		/** Up, and winding itself about the boat. */
		SWAYING,
		/** Crushing the boat. */
		GRIPPING,
		/** Going down. It is removed at the end of that, and can no longer be hit. */
		SINKING
	}

	/** How long it takes to come out of the dark, and to go back into it. */
	private static final int FADE_TICKS = 7;
	/** How long one takes to go down and be gone. As another comes up only then, this is more than looks. */
	public static final int SINK_TICKS = 20;
	/** The same for one that is cut: it thrashes first. */
	public static final int CUT_TICKS = 30;
	/** How long it waits to be tended again before it takes its encounter to be over. */
	private static final int FORGOTTEN_TICKS = 20;
	/**
	 * How much farther out than its own box it can be struck. It bends in over the boat, and with this everyone in
	 * any boat can strike it from their seat. The farthest is the one behind the back seat, at 4.6 blocks, of which
	 * half its width and 3 blocks of reach leave 0.7. The rest is for a boat that drifted a little before it was held.
	 */
	private static final float PICK_RADIUS = 1;
	/**
	 * The same for one that holds a swimmer. They are always nearer to it than a boat is, and the game takes one whose eyes
	 * are within this to aim at what is behind it, which may be the swimmer whom they come to free.
	 */
	private static final float PICK_RADIUS_FOR_SWIMMER = 0.5F;
	/** More than one ever stands over its own place, with the beak as far down as the settings allow. */
	private static final int TALLEST = 64;
	/** The least of it that can be struck when it holds a swimmer, as it bends up beside them at the beak. */
	private static final double SHORTEST = 3;
	/** How much of its way from the crown to a swimmer it is seen to come in a tick, at the most. */
	private static final float GROWS = 0.1F;
	/** How long it takes from one thing that it is seen to do to the next. */
	private static final int BLEND_TICKS = 8;
	private static final int BLEND_TICKS_WHEN_CUT = 2;
	private static final RawAnimation RISE = RawAnimation.begin().thenPlayAndHold("rise");
	private static final RawAnimation SWAY = RawAnimation.begin().thenLoop("sway");
	private static final RawAnimation GRIP = RawAnimation.begin().thenLoop("grip");
	private static final RawAnimation SINK = RawAnimation.begin().thenPlayAndHold("sink");
	private static final RawAnimation CUT = RawAnimation.begin().thenPlayAndHold("cut");

	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.INT);
	/** Where the boat is, from where this stands: with fewer digits to lose than in a place in the world. */
	private static final EntityDataAccessor<Vector3fc> TO_BOAT = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.VECTOR3);

	/** How high the part of it is that can be struck, if it is there for a swimmer. */
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.FLOAT);
	/** The entity id of the body that it grows from, or 0 if that is not to be seen. */
	private static final EntityDataAccessor<Integer> BODY = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.INT);
	/** On which side of the crown it grows if it is there for a swimmer, in radians from the east to the south. */
	private static final EntityDataAccessor<Float> SIDE = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.FLOAT);
	/** How much of its way from the crown to the swimmer it has come, from 0 to 1. */
	private static final EntityDataAccessor<Float> GROWN = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.FLOAT);

	/** The entity id of the swimmer whom it holds, or has held, and 0 if it is there for a boat. */
	private static final EntityDataAccessor<Integer> SWIMMER = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.INT);
	private static final int NOBODY = 0;
	/** One who is farther than this from where it holds them was taken elsewhere, and it has not heard of that yet. */
	private static final double ELSEWHERE = 8;
	/** Where the crown is taken to be if its body was never seen, in blocks below the surface. */
	private static final double CROWN_UNSEEN = 10;

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private int ticksAlone;
	private int ticksSinking;
	private int tendonMin;
	private int tendonMax;
	/** How far it has closed on the boat, from 0 to 1, now and a tick ago. For clients only. */
	private float closing;
	private float closingBefore;
	/** How much of the way its end has come from a boat to a swimmer who jumped out of it, now and a tick ago. */
	private float towardsSwimmer;
	private float towardsSwimmerBefore;
	/** How much of its way from the crown to the swimmer it is seen to have come, now and a tick ago. */
	private float grown;
	private float grownBefore;
	/** Where it stood for a boat, which way it was turned, and where the boat was from there, when it last did. */
	private @Nullable Vec3 stoodForBoat;
	private float turnedToBoat;
	private Vec3 lastToBoat = Vec3.ZERO;
	/** Where the swimmer and the crown were when it was last known. */
	private @Nullable Vec3 lastSwimmer;
	private @Nullable Vec3 lastCrown;
	private final Fading clearness = new Fading();
	private int ticksGoing;

	public KrakenTentacleEntity(EntityType<? extends KrakenTentacleEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		return createLivingAttributes()
				.add(Attributes.MAX_HEALTH, c.kraken().tentacleHealth())
				.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** To be called before it is added to the world, whose settings these need not be. */
	public void prepare(HorrorConfig c) {
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(c.kraken().tentacleHealth());
		setHealth(getMaxHealth());
		tendonMin = c.kraken().tendonMin();
		tendonMax = c.kraken().tendonMax();
	}

	/** Gives it the health of one that holds a swimmer. One that was hurt before is as badly hurt as it was. */
	public void prepareForSwimmer(HorrorConfig c) {
		float share = getHealth() / getMaxHealth();
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(c.kraken().swimTentacleHealth());
		setHealth(share * getMaxHealth());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(STATE, State.RISING.ordinal());
		data.define(TO_BOAT, new Vector3f());
		data.define(HEIGHT, 0F);
		data.define(SWIMMER, NOBODY);
		data.define(BODY, 0);
		data.define(SIDE, 0F);
		data.define(GROWN, 0F);
	}

	/* What it does */

	public State state() {
		return State.values()[entityData.get(STATE)];
	}

	/** Whether it is there for a swimmer, and not for a boat. That never changes back. */
	public boolean isForSwimmer() {
		return entityData.get(SWIMMER) != NOBODY;
	}

	/** Where the boat is that it goes for, or the swimmer. */
	public Vec3 boatPosition() {
		return position().add(new Vec3(entityData.get(TO_BOAT)));
	}

	/** To be called every tick while it has a part in an encounter. */
	public void tend(Vec3 boat, State doing) {
		ticksAlone = 0;
		if (state() == State.SINKING) {
			return;
		}
		entityData.set(STATE, doing.ordinal());
		Vec3 toBoat = boat.subtract(position());
		entityData.set(TO_BOAT, toBoat.toVector3f());
		float yaw = (float) Math.toDegrees(Math.atan2(-toBoat.x, toBoat.z));
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	/** Lets it be seen to grow from this body, given by its id among the entities. */
	public void growFrom(int body) {
		entityData.set(BODY, body);
	}

	/**
	 * To be called every tick while it holds a swimmer, or is on its way to them. It can be struck beside them, from as
	 * high as the crown to as high as they are, or as much of that as it has come.
	 *
	 * @param side on which side of the crown it grows, in radians from the east to the south
	 * @param share how much of its way it has come, from 0 to 1
	 */
	public void hold(Entity swimmer, Vec3 beak, double side, double share, State doing) {
		ticksAlone = 0;
		if (state() == State.SINKING) {
			return;
		}
		entityData.set(STATE, doing.ordinal());
		entityData.set(SWIMMER, swimmer.getId());
		entityData.set(SIDE, (float) side);
		entityData.set(GROWN, (float) share);
		Vec3 feet = swimmer.position();
		Vec3 beside = TentaclePlace.beside(feet, TentaclePlace.rim(beak, side));
		double reached = Mth.lerp(share, beak.y, feet.y + TentaclePlace.WAIST);
		double height = Math.max(SHORTEST, Math.abs(reached - beak.y));
		entityData.set(HEIGHT, (float) height);
		setPos(beside.x, reached < beak.y ? beak.y - height : beak.y, beside.z);
	}

	/** Adds to what the game found in an area those that reach up into it from farther down than it looks. */
	public static List<Entity> withTallOnes(List<Entity> found, Level level, @Nullable Entity except, AABB area,
			Predicate<Entity> matching) {
		List<KrakenTentacleEntity> tall = level.getEntitiesOfClass(KrakenTentacleEntity.class,
				area.expandTowards(0, -TALLEST, 0), tentacle -> tentacle != except
						&& tentacle.getBoundingBox().intersects(area) && matching.test(tentacle) && !found.contains(tentacle));
		return tall.isEmpty() ? found : Stream.concat(found.stream(), tall.stream()).toList();
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		EntityDimensions usual = super.getDefaultDimensions(pose);
		float height = entityData.get(HEIGHT);
		return height > 0 ? EntityDimensions.fixed(usual.width(), height) : usual;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> changed) {
		super.onSyncedDataUpdated(changed);
		if (HEIGHT.equals(changed)) {
			refreshDimensions();
		}
	}

	/** Has it go down and be gone. */
	public void sink() {
		entityData.set(STATE, State.SINKING.ordinal());
	}

	@Override
	public void tick() {
		super.tick();
		closingBefore = closing;
		boolean holds = state() == State.GRIPPING && !isDeadOrDying();
		closing = Approach.value(closing, holds ? 1 : 0, 1F / blendTicks());
		if (level().isClientSide()) {
			seeWhatItHolds();
		}
		boolean goes = state() == State.SINKING || isDeadOrDying();
		// Gone a tick before it is removed, as a client may hear of that a tick early.
		clearness.tick(!goes || ++ticksGoing < (isDeadOrDying() ? CUT_TICKS : SINK_TICKS) - FADE_TICKS, FADE_TICKS);
		// One that is cut is removed as the dead are.
		if (level().isClientSide() || isDeadOrDying()) {
			return;
		}
		if (++ticksAlone > FORGOTTEN_TICKS) {
			sink();
		}
		if (state() == State.SINKING && ++ticksSinking >= SINK_TICKS) {
			discard();
		}
	}

	/**
	 * Takes note of where all is that it is drawn from and to, as some of that may be gone before it is. Clients do this
	 * every tick, and a server has no need to.
	 */
	public void seeWhatItHolds() {
		boolean goes = state() == State.SINKING || isDeadOrDying();
		towardsSwimmerBefore = towardsSwimmer;
		grownBefore = grown;
		if (!isForSwimmer()) {
			stoodForBoat = position();
			turnedToBoat = getYRot();
			lastToBoat = new Vec3(entityData.get(TO_BOAT));
			// If it is lent to a swimmer, it is up already.
			grown = 1;
		} else {
			towardsSwimmer = stoodForBoat == null ? 1 : Approach.value(towardsSwimmer, 1, 1F / BLEND_TICKS);
			grown = Approach.value(grown, goes ? 0 : entityData.get(GROWN),
					goes ? 1F / (isDeadOrDying() ? CUT_TICKS : SINK_TICKS) : GROWS);
			lastSwimmer = swimmer(1);
		}
		lastCrown = crown(1);
	}

	/* Being cut */

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean byPlayer = source.getEntity() instanceof Player;
		return state() != State.SINKING && (byPlayer || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
				&& super.hurtServer(level, source, damage);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		sink();
	}

	/** It goes down whole, without the puff of smoke that mobs leave. */
	@Override
	protected void tickDeath() {
		if (++deathTime >= CUT_TICKS && !level().isClientSide() && !isRemoved()) {
			remove(RemovalReason.KILLED);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		int tendons = random.nextIntBetweenInclusive(tendonMin, tendonMax);
		if (tendons > 0) {
			spawnAtLocation(level, new ItemStack(ModItems.KRAKEN_TENDON, tendons));
		}
	}

	@Override
	public boolean isPickable() {
		return super.isPickable() && state() != State.SINKING;
	}

	@Override
	public float getPickRadius() {
		return isForSwimmer() ? PICK_RADIUS_FOR_SWIMMER : PICK_RADIUS;
	}

	@Override
	protected @Nullable SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.KRAKEN_HURT.value();
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return ModSounds.KRAKEN_HURT.value();
	}

	@Override
	public SoundSource getSoundSource() {
		return SoundSource.HOSTILE;
	}

	/* It stays where it is */

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void knockback(double power, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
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

	/* Nothing else can be done with it. That it cannot be ridden, named or saved also follows from its type not being saved. */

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

	/** So that no mob goes for it. */
	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean attackable() {
		return false;
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}

	/* How it is shown */

	/** How much of the way it has come down on the boat, from 0 to 1, since it took hold of it. */
	public float closing(float partialTick) {
		return Mth.lerp(partialTick, closingBefore, closing);
	}

	/** How much of the way its end has come from a boat to a swimmer, from 0 to 1. Always 0 for one that only had a boat. */
	public float towardsSwimmer(float partialTick) {
		return Mth.lerp(partialTick, towardsSwimmerBefore, towardsSwimmer);
	}

	/** How much of its way from the crown to a swimmer it is seen to have come, from 0 to 1. */
	public float grown(float partialTick) {
		return Mth.lerp(partialTick, grownBefore, grown);
	}

	/** Where it stands in the surface for a boat, or where it did before it let go of that for a swimmer. */
	public Vec3 standsForBoat(float partialTick) {
		return isForSwimmer() && stoodForBoat != null ? stoodForBoat : getPosition(partialTick);
	}

	/** Which way it is turned there, in degrees. */
	public float turnedToBoat(float partialTick) {
		return isForSwimmer() ? turnedToBoat : getYRot(partialTick);
	}

	/** Where the boat is from there. */
	public Vec3 toBoat() {
		return isForSwimmer() ? lastToBoat : new Vec3(entityData.get(TO_BOAT));
	}

	/** On which side of the crown it grows if it is there for a swimmer, in radians from the east to the south. */
	public float side() {
		return entityData.get(SIDE);
	}

	/**
	 * Where the swimmer has their feet. While it holds them this is where they are seen to be, as what clients hear of
	 * where it goes comes late. Once it lets go, it is where they were then. Null if it is there for a boat.
	 */
	public @Nullable Vec3 swimmer(float partialTick) {
		if (!isForSwimmer()) {
			return null;
		}
		if (state() != State.SINKING && !isDeadOrDying() || lastSwimmer == null) {
			Entity swimmer = level().getEntity(entityData.get(SWIMMER));
			if (swimmer != null && swimmer.position().subtract(position()).horizontalDistance() < ELSEWHERE) {
				return swimmer.getPosition(partialTick);
			}
		}
		return lastSwimmer != null ? lastSwimmer : position();
	}

	/** Where the middle of the crown is that it grows from, as its body is seen. */
	public Vec3 crown(float partialTick) {
		if (level().getEntity(entityData.get(BODY)) instanceof KrakenShadowEntity body) {
			return body.getPosition(partialTick);
		}
		return lastCrown != null ? lastCrown : isForSwimmer() ? position() : boatPosition().add(0, -CROWN_UNSEEN, 0);
	}

	/** How clearly it is seen, from 0 to 1. Whoever is under water sees it before it breaks the surface. */
	public float clearness(float partialTick) {
		return clearness.at(partialTick);
	}

	private int blendTicks() {
		return isDeadOrDying() ? BLEND_TICKS_WHEN_CUT : BLEND_TICKS;
	}

	/** What it is seen to do. */
	public RawAnimation animation() {
		if (isDeadOrDying()) {
			return CUT;
		}
		return switch (state()) {
			case RISING -> RISE;
			case SWAYING -> SWAY;
			case GRIPPING -> GRIP;
			case SINKING -> SINK;
		};
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KrakenTentacleEntity>("movement", BLEND_TICKS, test -> {
			KrakenTentacleEntity tentacle = test.animatable();
			test.controller().setTransitionTicks(tentacle.blendTicks());
			return test.setAndContinue(tentacle.animation());
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
