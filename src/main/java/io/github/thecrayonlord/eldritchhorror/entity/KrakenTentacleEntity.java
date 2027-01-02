package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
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
 * One tentacle of the kraken, which stands where it rose, or goes down with a swimmer, and can be cut. It hurts nobody,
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
	/** More than one ever stands over its own place, with a swimmer as far down as the settings allow. */
	private static final int TALLEST = 64;
	/** How long it takes from one thing that it is seen to do to the next. */
	private static final int BLEND_TICKS = 8;
	private static final int BLEND_TICKS_WHEN_CUT = 2;
	/** How fast its bend comes up to the surface over a swimmer who was far below when it took them, in blocks a tick. */
	private static final double DRAW_OUT_SPEED = 1;
	/** What is left of that bend a tick later, once it lets go. */
	private static final double DRAW_IN = 0.8;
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

	/** How high the part of it is that can be struck. */
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.FLOAT);

	/** The entity id of the swimmer whom it holds, or has held, and 0 if it is there for a boat. */
	private static final EntityDataAccessor<Integer> SWIMMER = SynchedEntityData.defineId(KrakenTentacleEntity.class,
			EntityDataSerializers.INT);
	private static final int NOBODY = 0;
	/** One who is farther than this from where it holds them was taken elsewhere, and it has not heard of that yet. */
	private static final double ELSEWHERE = 8;
	/** How far off and how far down the body can be that it comes from. */
	private static final double BODY_ASIDE = 13;
	private static final double BODY_BELOW = 36;

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private int ticksAlone;
	private int ticksSinking;
	private int tendonMin;
	private int tendonMax;
	/** How far it has closed on the boat, from 0 to 1, now and a tick ago. For clients only. */
	private float closing;
	private float closingBefore;
	/** How far its bend stands above its own place to reach the surface, in blocks, now and a tick ago. */
	private double drawnOut;
	private double drawnOutBefore;
	/** How much of the way its end has come from a boat to a swimmer who jumped out of it, now and a tick ago. */
	private float towardsSwimmer;
	private float towardsSwimmerBefore;
	/** How much of its root is drawn in, as there is no body below for it to come from, now and a tick ago. */
	private float rootless;
	private float rootlessBefore;
	/** Where the boat was from here, and the swimmer, when it last went for them. */
	private Vec3 lastToBoat = Vec3.ZERO;
	private @Nullable Vec3 lastToSwimmer;
	private final Fading clearness = new Fading();
	private int ticksGoing;

	public KrakenTentacleEntity(EntityType<? extends KrakenTentacleEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		return createLivingAttributes()
				.add(Attributes.MAX_HEALTH, c.krakenTentacleHealth())
				.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** To be called before it is added to the world, whose settings these need not be. */
	public void prepare(HorrorConfig c) {
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(c.krakenTentacleHealth());
		setHealth(getMaxHealth());
		tendonMin = c.krakenTendonMin();
		tendonMax = c.krakenTendonMax();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(STATE, State.RISING.ordinal());
		data.define(TO_BOAT, new Vector3f());
		data.define(HEIGHT, 0F);
		data.define(SWIMMER, NOBODY);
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

	/**
	 * Has it stand for this swimmer with its usual height above this place, or more if the surface is higher than that.
	 * So one that holds them far down can also be struck from a boat above, by someone who looks down at it.
	 */
	public void stand(Entity swimmer, Vec3 place, double surface) {
		setPos(place);
		entityData.set(SWIMMER, swimmer.getId());
		entityData.set(HEIGHT, (float) Math.max(0, surface - place.y));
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
		return height > usual.height() ? EntityDimensions.fixed(usual.width(), height) : usual;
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
		towardsSwimmerBefore = towardsSwimmer;
		if (!isForSwimmer()) {
			lastToBoat = new Vec3(entityData.get(TO_BOAT));
		} else {
			// One that holds nothing yet has no way to come from a boat.
			towardsSwimmer = closing == 0 ? 1 : Mth.approach(towardsSwimmer, 1, 1F / BLEND_TICKS);
			lastToSwimmer = toSwimmer(1);
		}
		rootlessBefore = rootless;
		if (holds && isForSwimmer()) {
			rootless = Mth.approach(rootless, isOverTheBody() ? 0 : 1, 1F / BLEND_TICKS);
		}
		closing = Mth.approach(closing, holds ? 1 : 0, 1F / blendTicks());
		drawnOutBefore = drawnOut;
		drawnOut = holds ? Math.min(entityData.get(HEIGHT), drawnOut + DRAW_OUT_SPEED) : drawnOut * DRAW_IN;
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
		return PICK_RADIUS;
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

	/** Where the boat is, from here, or where it was before it let go of it for a swimmer. */
	public Vec3 toBoat() {
		return isForSwimmer() ? lastToBoat : new Vec3(entityData.get(TO_BOAT));
	}

	/**
	 * Where the swimmer is, from here. While it holds them this is where they are seen to be, as what clients hear of
	 * where it goes comes late. Once it lets go, it is where they were then. Null if it is there for a boat.
	 */
	public @Nullable Vec3 toSwimmer(float partialTick) {
		if (!isForSwimmer()) {
			return null;
		}
		if (state() == State.GRIPPING && !isDeadOrDying() || lastToSwimmer == null) {
			Entity swimmer = level().getEntity(entityData.get(SWIMMER));
			if (swimmer != null && swimmer.position().closerThan(boatPosition(), ELSEWHERE)) {
				return swimmer.getPosition(partialTick).subtract(getPosition(partialTick));
			}
		}
		return lastToSwimmer != null ? lastToSwimmer : new Vec3(entityData.get(TO_BOAT));
	}

	/**
	 * How much of its root is to be drawn in, from 0 to 1. One that took somebody from a boat can go down past the body,
	 * which stays below the boat, and would trail its root in the open water below them.
	 */
	public float rootless(float partialTick) {
		return Mth.lerp(partialTick, rootlessBefore, rootless);
	}

	private boolean isOverTheBody() {
		AABB below = new AABB(getX(), getY() - BODY_BELOW, getZ(), getX(), getY() - 1, getZ()).inflate(BODY_ASIDE, 0, BODY_ASIDE);
		return !level().getEntitiesOfClass(KrakenShadowEntity.class, below, shadow -> shadow.getY() < getY() - 1).isEmpty();
	}

	/** How far above its own place its bend stands, in blocks, so that it is seen from the surface to the swimmer. */
	public double drawnOut(float partialTick) {
		return Mth.lerp(partialTick, drawnOutBefore, drawnOut);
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
