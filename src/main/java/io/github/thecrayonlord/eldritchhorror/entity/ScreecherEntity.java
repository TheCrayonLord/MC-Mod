package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherGait;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.core.settings.ScreecherSettings;
import io.github.thecrayonlord.eldritchhorror.entity.ai.ScreecherClimb;
import io.github.thecrayonlord.eldritchhorror.entity.ai.ScreecherHunt;
import io.github.thecrayonlord.eldritchhorror.entity.ai.ScreecherNavigation;
import io.github.thecrayonlord.eldritchhorror.entity.ai.ScreecherRoom;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import io.github.thecrayonlord.eldritchhorror.world.Lands;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The screecher: it hunts one player for a night and cannot be killed, only hurt by players, or
 * burnt, until it leaves. It never changes a block, but passes through leaves, as no woodland has room for
 * it. They hide it, and hide others from it, all the same. One that is not on a visit leaves at once.
 */
public class ScreecherEntity extends Monster implements GeoEntity {
	/** Called on the server each time a visit is over, as the screecher is removed from the world. */
	public static final Event<VisitEnded> VISIT_ENDED = EventFactory.createArrayBacked(VisitEnded.class,
			listeners -> screecher -> {
				for (VisitEnded listener : listeners) {
					listener.onVisitEnded(screecher);
				}
			});

	@FunctionalInterface
	public interface VisitEnded {
		/** The screecher is on its way out, but all that it knows of its visit can still be read. */
		void onVisitEnded(ScreecherEntity screecher);
	}

	private static final EntityDataAccessor<Boolean> LEAVING = SynchedEntityData.defineId(ScreecherEntity.class,
			EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> COLOUR_ID = SynchedEntityData.defineId(ScreecherEntity.class,
			EntityDataSerializers.INT);

	private static final EntityDataAccessor<Integer> POSTURE_ID = SynchedEntityData.defineId(ScreecherEntity.class,
			EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(ScreecherEntity.class,
			EntityDataSerializers.BOOLEAN);

	private static final int TICKS_PER_SECOND = 20;
	/** How far ahead it picks each place to flee to. */
	private static final int FLEE_STEP = 16;
	private static final int FLEE_STEP_UP = 7;
	/** The longest line of sight the game itself checks. */
	private static final double LONGEST_SIGHT = 128;
	/** The heights on a body, as shares of the whole, that are checked for a clear line. */
	private static final double[] BODY_HEIGHTS = {0.9, 0.5, 0.1};

	/** The part of a strike that armour and enchantments do nothing against. Its tags say what it ignores. */
	private static final ResourceKey<DamageType> CLAWS = ResourceKey.create(Registries.DAMAGE_TYPE,
			EldritchHorror.id("screecher_claws"));
	/** So little that it does no harm, but a shield still has something to stop. */
	private static final double LEAST_BLOW = 1e-4;

	private static final String MOVEMENT_CONTROLLER = "movement";
	private static final String ACTION_CONTROLLER = "action";
	/** How long it takes to go over from one way of moving to another, so that it does not jump between them. */
	private static final int GAIT_BLEND_TICKS = 4;
	private static final String ATTACK_ANIMATION = "attack";
	private static final String SCREECH_ANIMATION = "screech";
	private static final Map<ScreecherGait, RawAnimation> GAITS = Arrays.stream(ScreecherGait.values()).collect(
			Collectors.toUnmodifiableMap(Function.identity(), gait -> RawAnimation.begin().thenLoop(gait.animation())));

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private final Map<DamageKind, Double> damageThisVisit = new EnumMap<>(DamageKind.class);
	private final ScreecherRoom room = new ScreecherRoom(this);
	private final ScreecherMotion motion = new ScreecherMotion(this);
	private final ScreecherParts parts = new ScreecherParts(this);
	/** Made with its goals, which the game does before any field here is set. */
	private ScreecherClimb climb;
	private @Nullable ScreecherSettings movementSettings;
	private Adaptations adaptations = Adaptations.none();
	/** The player it is here for. Null until its visit begins. */
	private @Nullable ServerPlayer quarry;
	private Vec3 quarryLastPosition = Vec3.ZERO;
	/** Where it last saw or heard its quarry. */
	private Vec3 quarryLastNoticed = Vec3.ZERO;
	private boolean drivenOff;
	private int ticksLeaving;
	private boolean visitEnded;
	private boolean strikeBlocked;
	/* What the game keeps for the moment of safety after a blow, kept apart for burns. */
	private int burnCooldownTime;
	private float lastBurn;

	public ScreecherEntity(EntityType<? extends ScreecherEntity> type, Level level) {
		super(type, level);
		if (climb == null) {
			// On a client the game gives it no goals.
			climb = new ScreecherClimb(this);
		}
		this.xpReward = 0;
		this.setPathfindingMalus(PathType.WATER, 0);
		this.setPathfindingMalus(PathType.WATER_BORDER, 0);
		this.setPathfindingMalus(PathType.LEAVES, 0);
	}

	/** The attack damage is only what armour can lessen. The rest of a strike is dealt in {@link #doHurtTarget}. */
	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		double blow = c.screecher().attackDamage() * (1 - c.screecher().armourPiercingShare());
		return Monster.createMonsterAttributes()
				.add(Attributes.MOVEMENT_SPEED, c.screecher().baseSpeed())
				.add(Attributes.ATTACK_DAMAGE, Math.max(blow, LEAST_BLOW))
				.add(Attributes.FOLLOW_RANGE, c.screecher().sightRange())
				.add(Attributes.STEP_HEIGHT, 1)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
	}

	/* The visit */

	/**
	 * Sets it on this player, whose whereabouts it knows to begin with. Call this when spawning it, once it is in
	 * its place.
	 */
	public void beginVisit(ServerPlayer target, Adaptations a) {
		quarry = target;
		quarryLastPosition = target.position();
		quarryLastNoticed = target.position();
		HorrorConfig c = EldritchHorror.config();
		// The limit may have been lowered since they were saved.
		adaptations = a.limited(c);
		if (level() instanceof ServerLevel level) {
			setColour(Lands.screecherColour(level, blockPosition()));
		}
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(c.screecher().baseSpeed() * (1 + a.speedBonus(c)));
	}

	/** Makes it flee, and vanish once out of sight. Does nothing if it is already leaving. */
	public void leave(boolean drivenOff) {
		if (isLeaving()) {
			return;
		}
		this.drivenOff = drivenOff;
		entityData.set(LEAVING, true);
		setAggressive(false);
		climb.stop();
		getNavigation().stop();
		getNavigation().shunFire();
	}

	public boolean isLeaving() {
		return entityData.get(LEAVING);
	}

	/** Whether it is leaving, or has left, because it was hurt enough. */
	public boolean isDrivenOff() {
		return drivenOff;
	}

	/** The damage that players and fire have done to it, by kind, as it counted towards driving it off. */
	public Map<DamageKind, Double> damageThisVisit() {
		return Map.copyOf(damageThisVisit);
	}

	/** That of the land where its visit began. */
	public ScreecherColour colour() {
		return ScreecherColour.byId(entityData.get(COLOUR_ID));
	}

	public void setColour(ScreecherColour colour) {
		entityData.set(COLOUR_ID, colour.ordinal());
	}

	@Override
	public void tick() {
		if (burnCooldownTime > 0) {
			burnCooldownTime--;
		}
		super.tick();
		motion.tick();
		if (level() instanceof ServerLevel level && !isRemoved()) {
			tickVisit(level);
			if (!isRemoved()) {
				parts.tick(level);
			}
		}
	}

	private void tickVisit(ServerLevel level) {
		HorrorConfig c = EldritchHorror.config();
		if (tickCount % TICKS_PER_SECOND == 0) {
			for (ServerPlayer player : level.players()) {
				if (isVisibleTo(player, c.screecher().sightRange())) {
					SanityTicker.markSeeingHorror(player);
				}
			}
		}
		if (!isLeaving() && (!NightTracker.isNight(level) || !isQuarryHere())) {
			leave(false);
		}
		if (isLeaving()) {
			ticksLeaving++;
			if (ticksLeaving > c.screecher().leaveSeconds() * TICKS_PER_SECOND
					|| level.players().stream().noneMatch(this::isInSightOf)) {
				discard();
			}
		} else {
			noticeQuarry(c);
		}
	}

	/** Whether it is after its quarry, and they are still there. */
	public boolean isHunting() {
		return !isLeaving() && isQuarryHere();
	}

	/** The player it is here for. Null until its visit begins. */
	public @Nullable ServerPlayer quarry() {
		return quarry;
	}

	/** Where it last saw or heard its quarry. */
	public Vec3 quarryLastNoticed() {
		return quarryLastNoticed;
	}

	/** False once they have died, logged out or gone to another dimension. */
	private boolean isQuarryHere() {
		return quarry != null && quarry.isAlive() && !quarry.isRemoved() && quarry.level() == level();
	}

	/** It notices a quarry in range that is in sight, or that moves without sneaking. */
	private void noticeQuarry(HorrorConfig c) {
		boolean heard = !quarry.position().equals(quarryLastPosition) && !quarry.isDiscrete();
		quarryLastPosition = quarry.position();
		boolean noticed = quarry.closerThan(this, c.screecher().sightRange()) && (heard || hasLineOfSight(quarry));
		if (noticed) {
			quarryLastNoticed = quarry.position();
		}
		setAggressive(noticed);
	}

	/** Whether nothing stands between it and this player's eyes, whichever way they are looking. */
	public boolean isInSightOf(ServerPlayer player) {
		return isVisibleTo(player, LONGEST_SIGHT);
	}

	private boolean isVisibleTo(ServerPlayer player, double range) {
		return !player.isSpectator() && player.closerThan(this, range)
				&& isAnyPartClear(player.getEyePosition(), getBoundingBox(), CollisionContext.empty());
	}

	/** Its own collision rules would let it see through leaves. */
	@Override
	public boolean hasLineOfSight(Entity target, ClipContext.Block blocks, ClipContext.Fluid fluids, double eyeHeight) {
		Vec3 eyes = new Vec3(target.getX(), eyeHeight, target.getZ());
		return target.level() == level() && eyes.closerThan(getEyePosition(), LONGEST_SIGHT)
				&& level().clip(new ClipContext(getEyePosition(), eyes, blocks, fluids, CollisionContext.empty()))
						.getType() == HitResult.Type.MISS;
	}

	@Override
	public void onRemoval(Entity.RemovalReason reason) {
		super.onRemoval(reason);
		if (level() instanceof ServerLevel level) {
			parts.remove(level, reason);
		}
		if (quarry != null && !visitEnded) {
			visitEnded = true;
			VISIT_ENDED.invoker().onVisitEnded(this);
		}
	}

	/* Being hurt */

	/** Sorts damage by what it is made of first, so that a fireball is fire, and a thrown trident a projectile. */
	public static DamageKind kindOf(DamageSource source) {
		if (source.is(DamageTypeTags.IS_FIRE)) {
			return DamageKind.FIRE;
		}
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return DamageKind.EXPLOSION;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE)) {
			return DamageKind.PROJECTILE;
		}
		// The game has no tag for magic as such, but this one lists it.
		if (source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
			return DamageKind.MAGIC;
		}
		return source.getEntity() != null && source.isDirect() ? DamageKind.MELEE : DamageKind.OTHER;
	}

	private static boolean isCausedByPlayer(DamageSource source) {
		Entity cause = source.getEntity();
		return cause instanceof Player || cause instanceof OwnableEntity pet && pet.getOwner() instanceof Player;
	}

	/** Nothing but a player can hurt it, save for fire, whoever lit it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (kindOf(source) == DamageKind.FIRE) {
			return burn(level, source, damage);
		}
		return isCausedByPlayer(source) && super.hurtServer(level, source, damage);
	}

	/**
	 * For a moment after it is hurt, the game lets nothing hurt it again but what is stronger. A burn has a moment of
	 * its own, or standing in fire would protect it from blows, and blows from fire.
	 */
	private boolean burn(ServerLevel level, DamageSource source, float damage) {
		int blowCooldownTime = damageCooldownTime;
		float lastBlow = lastHurt;
		damageCooldownTime = burnCooldownTime;
		lastHurt = lastBurn;
		boolean burnt = super.hurtServer(level, source, damage);
		burnCooldownTime = damageCooldownTime;
		lastBurn = lastHurt;
		damageCooldownTime = blowCooldownTime;
		lastHurt = lastBlow;
		return burnt;
	}

	/** Counts the damage towards driving it off, in place of taking it from its health. */
	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float damage) {
		if (isLeaving() || quarry == null) {
			return;
		}
		HorrorConfig c = EldritchHorror.config();
		DamageKind kind = kindOf(source);
		double factor = kind == DamageKind.FIRE ? c.screecher().fireFactor() : 1;
		damageThisVisit.merge(kind, damage * factor * adaptations.damageMultiplier(kind, c), Double::sum);
		if (damageThisVisit.values().stream().mapToDouble(Double::doubleValue).sum() >= c.screecher().driveOffDamage()) {
			driveOff(level, c);
		}
	}

	private void driveOff(ServerLevel level, HorrorConfig c) {
		ModSounds.playAround(level, ModSounds.SCREECH_NEAR, SoundSource.HOSTILE, getEyePosition(),
				c.screecher().sightRange());
		triggerAnim(ACTION_CONTROLLER, SCREECH_ANIMATION);
		int sinews = getRandom().nextIntBetweenInclusive(c.screecher().sinewMin(), c.screecher().sinewMax());
		spawnAtLocation(level, new ItemStack(ModItems.STRANGE_SINEW, sinews));
		leave(true);
	}

	@Override
	public void kill(ServerLevel level) {
		// It cannot be killed, by command or otherwise.
	}

	@Override
	public void setHealth(float health) {
		super.setHealth(Math.max(1, health));
	}

	@Override
	protected void onBelowWorld() {
		discard();
	}

	/* Staying in the hunt: nothing carries it off, and distance does not make it vanish. */

	@Override
	public boolean removeWhenFarAway(double distanceSquared) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	/* Leaving blocks alone. Brittle ice is seen to by an entity type tag. */

	/** Falls neither hurt it nor trample what it lands on. */
	@Override
	protected void checkFallDamage(boolean onGround, BlockState onState, BlockPos pos) {
		if (onGround) {
			resetFallDistance();
		}
	}

	/** Keeps it from crushing turtle eggs. Magma would not burn it if it always did so. */
	@Override
	public boolean isSteppingCarefully() {
		return !level().getBlockState(getOnPosLegacy()).is(Blocks.MAGMA_BLOCK);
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

	/* Moving and striking */

	/** How it holds itself, which gives its size. Clients know it too. */
	public ScreecherPosture posture() {
		return ScreecherPosture.byId(entityData.get(POSTURE_ID));
	}

	/** There must be room for it here. */
	public void setPosture(ScreecherPosture posture) {
		entityData.set(POSTURE_ID, posture.ordinal());
	}

	/** Whether it hangs on a wall, which it then faces, or is going over its edge. Clients know it too. */
	public boolean isClimbing() {
		return entityData.get(CLIMBING);
	}

	/** For {@link ScreecherClimb}, which moves it while it climbs. */
	public void setClimbing(boolean climbing) {
		entityData.set(CLIMBING, climbing);
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		ScreecherPosture posture = posture();
		return EntityDimensions.scalable((float) posture.width(), (float) posture.height())
				.withEyeHeight((float) posture.eyeHeight());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (POSTURE_ID.equals(accessor)) {
			refreshDimensions();
		}
	}

	/** The game would push it about to make room as it grows. It only grows where there is room. */
	@Override
	public boolean fudgePositionAfterSizeChange(EntityDimensions before) {
		return false;
	}

	/** Where its body fits. */
	public ScreecherRoom room() {
		return room;
	}

	/** The settings that it moves and strikes by. */
	public ScreecherSettings movementSettings() {
		return movementSettings != null ? movementSettings : EldritchHorror.config().screecher();
	}

	/** Has this one move by other settings than the rest, for tests. */
	public void setMovementSettings(ScreecherSettings settings) {
		movementSettings = settings;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new ScreecherNavigation(this, level);
	}

	@Override
	public ScreecherNavigation getNavigation() {
		return (ScreecherNavigation) super.getNavigation();
	}

	/** Bent low it is slower. What the game calls speed counts twice over in how fast a creature walks. */
	@Override
	public void setSpeed(float speed) {
		super.setSpeed(posture().isLow() ? speed * (float) Math.sqrt(movementSettings().crawlSpeed()) : speed);
	}

	/** Falls do it no harm, so it drops from as high up as it climbs. */
	@Override
	public int getMaxFallDistance() {
		return Math.max(super.getMaxFallDistance(), movementSettings().climbHeight());
	}

	@Override
	public void travel(Vec3 input) {
		if (climb.isOnWall()) {
			climb.move();
		} else {
			super.travel(input);
		}
	}

	/** How it is seen to move. Clients know it too. */
	public ScreecherMotion motion() {
		return motion;
	}

	@Override
	public int getMaxHeadYRot() {
		return (int) ScreecherBody.MAX_HEAD_YAW;
	}

	@Override
	public int getMaxHeadXRot() {
		return (int) ScreecherBody.MAX_HEAD_PITCH;
	}

	/** On a wall its body keeps facing the wall, wherever it looks. */
	@Override
	protected void tickHeadTurn(float bodyYaw) {
		if (isClimbing()) {
			yBodyRot = getYRot();
		} else {
			super.tickHeadTurn(bodyYaw);
		}
	}

	@Override
	protected void registerGoals() {
		climb = new ScreecherClimb(this);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new FleeGoal());
		goalSelector.addGoal(1, new ScreecherHunt(this, climb));
	}

	/** Afloat it would be slowed even with full water efficiency, so it always swims as if wading. */
	@Override
	protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
		setOnGround(true);
		super.travelInWater(input, baseGravity, isFalling, oldY);
	}

	/** Whether it can hit this target from where it stands: in reach, with an opening to reach through. */
	public boolean canStrike(LivingEntity target) {
		return target.level() == level() && canAttack(target)
				&& canReach(position(), posture(), target.getBoundingBox());
	}

	/** Whether it could reach this body if its feet were here and it held itself like this. */
	public boolean canReach(Vec3 feet, ScreecherPosture posture, AABB body) {
		double arm = Math.clamp(body.getCenter().y, feet.y, feet.y + posture.height());
		double reach = movementSettings().reach();
		if (body.distanceToSqr(new Vec3(feet.x, arm, feet.z)) > reach * reach) {
			return false;
		}
		// What it can move through, it can strike through.
		CollisionContext own = CollisionContext.of(this);
		if (isAnyPartClear(feet.add(0, posture.eyeHeight(), 0), body, own)) {
			return true;
		}
		// It can also bend down to an opening at any height of its own body.
		for (double share : BODY_HEIGHTS) {
			Vec3 part = partOf(body, share);
			double level = Math.clamp(part.y, feet.y, feet.y + posture.height());
			if (isClear(new Vec3(feet.x, level, feet.z), part, own)) {
				return true;
			}
		}
		return false;
	}

	/** Whether there is a clear line from here to any part of this body, past what collides in this context. */
	private boolean isAnyPartClear(Vec3 from, AABB body, CollisionContext context) {
		for (double share : BODY_HEIGHTS) {
			if (isClear(from, partOf(body, share), context)) {
				return true;
			}
		}
		return false;
	}

	private static Vec3 partOf(AABB body, double share) {
		Vec3 center = body.getCenter();
		return new Vec3(center.x, Mth.lerp(share, body.minY, body.maxY), center.z);
	}

	private boolean isClear(Vec3 from, Vec3 to, CollisionContext context) {
		return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context))
				.getType() == HitResult.Type.MISS;
	}

	/** One strike, and the movement that goes with it. */
	public void strike(ServerLevel level, LivingEntity target) {
		triggerAnim(ACTION_CONTROLLER, ATTACK_ANIMATION);
		doHurtTarget(level, target);
	}

	/**
	 * One strike in two parts: an ordinary blow, then a part that goes through armour. A shield that
	 * stops the blow stops both. The game lets no shield stop what ignores armour, so this sees to it.
	 */
	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		HorrorConfig c = EldritchHorror.config();
		strikeBlocked = false;
		boolean hurt = super.doHurtTarget(level, target);
		if (strikeBlocked) {
			return false;
		}
		float piercing = (float) (c.screecher().attackDamage() * c.screecher().armourPiercingShare());
		return piercing > 0 && target.hurtServer(level, damageSources().source(CLAWS, this), piercing) || hurt;
	}

	@Override
	protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
		super.blockedByItem(defender, source, damage, fullyBlocked);
		strikeBlocked = fullyBlocked;
	}

	@Override
	public float getSecondsToDisableBlocking() {
		return (float) EldritchHorror.config().screecher().shieldDisableSeconds();
	}

	/** Runs from the nearest player. */
	private final class FleeGoal extends Goal {
		private FleeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return isLeaving();
		}

		/** Drops any path that it was following to its quarry. */
		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			Player nearest = level().getNearestPlayer(ScreecherEntity.this, -1);
			if (nearest != null && getNavigation().isDone()) {
				Vec3 away = DefaultRandomPos.getPosAway(ScreecherEntity.this, FLEE_STEP, FLEE_STEP_UP, nearest.position());
				if (away != null) {
					getNavigation().moveTo(away.x, away.y, away.z, 1);
				}
			}
		}
	}

	/* Animation. The names are those of the animations that its model must have. */

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(LEAVING, false);
		data.define(COLOUR_ID, ScreecherColour.BONE_GREY.ordinal());
		data.define(POSTURE_ID, ScreecherPosture.STANDING.ordinal());
		data.define(CLIMBING, false);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<ScreecherEntity>(MOVEMENT_CONTROLLER, GAIT_BLEND_TICKS, test -> {
			PlayState state = test.setAndContinue(GAITS.get(motion.gait()));
			// At a standstill it would never get from one way of moving to the next.
			test.controller().setAnimationSpeed(test.controller().isTransitioning() ? 1 : motion.rate());
			return state;
		}));
		controllers.add(new AnimationController<ScreecherEntity>(ACTION_CONTROLLER, test -> PlayState.STOP)
				.triggerableAnim(ATTACK_ANIMATION, RawAnimation.begin().thenPlay(ATTACK_ANIMATION))
				.triggerableAnim(SCREECH_ANIMATION, RawAnimation.begin().thenPlay(SCREECH_ANIMATION)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
