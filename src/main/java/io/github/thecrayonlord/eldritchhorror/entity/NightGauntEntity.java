package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.GauntFlight;
import io.github.thecrayonlord.eldritchhorror.core.GauntRules;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDropPoint;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A night-gaunt: it comes for one player, and if they are under open sky it snatches them up, carries
 * them off as its passenger and lets go of them far away. It makes no sound, never strikes and never
 * changes a block. One that hunts nobody leaves at once.
 *
 * <p>It has no goals or pathfinding: each tick it picks the way it would fly, goes round what is in
 * the way, and moves by exactly that much, so its speed is steady with or without a rider.
 */
public class NightGauntEntity extends Monster implements GeoEntity {
	private static final EntityDataAccessor<Boolean> SWOOPING = SynchedEntityData.defineId(NightGauntEntity.class,
			EntityDataSerializers.BOOLEAN);

	private static final int TICKS_PER_SECOND = 20;
	/** How far round its circle, in radians, the point is that it flies towards. */
	private static final double CIRCLE_LEAD = 0.6;

	/** The most of its speed that goes into sinking and into rising while it flies somewhere. */
	private static final double SINK_SHARE = 0.5;
	private static final double RISE_SHARE = 0.7;
	/** How much of a difference in height it makes up each tick, so that it levels out smoothly. */
	private static final double HEIGHT_GAIN = 0.2;
	/** How far ahead it looks for rising ground. */
	private static final double LOOK_AHEAD = 8;
	private static final float TURN_DEGREES = 15;
	/** Rounding must not keep it from ever being quite as low as it lets go. */
	private static final double HEIGHT_TOLERANCE = 0.01;
	/** How much larger than its body the target for a blow is while it carries, so that it takes in its rider's eyes. */
	private static final float CARRYING_PICK_RADIUS = 0.5F;

	private static final String MOVEMENT_CONTROLLER = "movement";
	private static final int BLEND_TICKS = 5;
	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation SWOOP = RawAnimation.begin().thenLoop("swoop");
	private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("carry");

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private HorrorConfig config = EldritchHorror.config();
	/** The player it came for. Null until its hunt begins. */
	private @Nullable ServerPlayer target;
	private @Nullable GauntCarry carry;
	private int ticksWithoutATarget;
	private boolean leaving;
	private int ticksLeaving;

	public NightGauntEntity(EntityType<? extends NightGauntEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes(HorrorConfig c) {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, c.gauntHealth())
				.add(Attributes.ATTACK_DAMAGE, 0);
	}

	/** Sets it on this player, under these settings. Call this when spawning it. */
	public void beginHunt(ServerPlayer player, HorrorConfig c) {
		target = player;
		config = c;
	}

	/** Whether it has given up, or has let go of its player, and is on its way out. */
	public boolean isLeaving() {
		return leaving;
	}

	/** Whether it is coming down on its prey. Clients know this too, and show it. */
	public boolean isSwooping() {
		return entityData.get(SWOOPING);
	}

	/** Where it is taking the player it carries. Null if it carries nobody. */
	public GauntFlight.@Nullable Plan course() {
		return carry == null ? null : carry.plan;
	}

	private void leave() {
		leaving = true;
		entityData.set(SWOOPING, false);
	}

	/* What it does each tick */

	@Override
	public void tick() {
		if (!level().isClientSide()) {
			// The game lets a player who sneaks off whatever they ride, just after this. Not off this one.
			getPassengers().forEach(passenger -> passenger.setShiftKeyDown(false));
		}
		super.tick();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (carry != null) {
			tickCarry(level, carry);
		} else if (leaving) {
			tickLeaving(level);
		} else {
			tickHunt(level);
		}
	}

	private void tickHunt(ServerLevel level) {
		boolean here = target != null && target.isAlive() && !target.isRemoved() && target.level() == level;
		boolean mayTake = here && GauntDirector.mayTake(target, config);
		ticksWithoutATarget = mayTake ? 0 : ticksWithoutATarget + 1;
		if (!here || GauntRules.givesUp(ticksWithoutATarget, !NightTracker.isNight(level), config)) {
			leave();
			return;
		}
		Vec3 toTarget = target.position().subtract(position());
		// Right above them it can come no nearer but by swooping, whatever its height is set to.
		boolean swooping = mayTake && (toTarget.length() < config.gauntSwoopDistance()
				|| toTarget.horizontalDistance() <= config.gauntFlySpeed());
		entityData.set(SWOOPING, swooping);
		if (!mayTake) {
			circle(level, target.position());
		} else if (!swooping) {
			flyOver(level, toTarget, getY(), target.getY() + config.gauntApproachHeight(), config.gauntApproachHeight(),
					config.gauntFlySpeed());
		} else if (!snatch(level, target)) {
			Vec3 way = target.position().subtract(hangingSpot(target));
			fly(level, way.length() > config.gauntFlySpeed() ? way.normalize().scale(config.gauntFlySpeed()) : way);
		}
	}

	private void circle(ServerLevel level, Vec3 center) {
		double angle = Math.atan2(getZ() - center.z, getX() - center.x) + CIRCLE_LEAD;
		Vec3 next = center.add(Math.cos(angle) * config.gauntCircleRadius(), 0, Math.sin(angle) * config.gauntCircleRadius());
		flyOver(level, next.subtract(position()), getY(), center.y + config.gauntCircleHeight(), config.gauntApproachHeight(),
				config.gauntFlySpeed());
	}

	private void tickLeaving(ServerLevel level) {
		ticksLeaving++;
		List<ServerPlayer> near = level.players().stream()
				.filter(player -> player.closerThan(this, config.gauntLeaveDistance())).toList();
		if (ticksLeaving > config.gauntLeaveSeconds() * TICKS_PER_SECOND || near.isEmpty()) {
			discard();
			return;
		}
		Vec3 away = position().subtract(near.getFirst().position()).horizontal().normalize();
		fly(level, away.scale(0.6).add(0, 0.8, 0).scale(config.gauntFlySpeed()));
	}

	/* Carrying */

	/** Takes hold of the player if they are in reach, with nothing between, and there is room for them below it. */
	private boolean snatch(ServerLevel level, ServerPlayer player) {
		Vec3 lift = hangingSpot(player).subtract(player.position());
		return lift.length() <= config.gauntGrabReach() && hasLineOfSight(player)
				&& level.noBlockCollision(player, player.getBoundingBox().move(lift))
				&& player.startRiding(this, true, true);
	}

	/** Where the feet of this player are, or would be, while it carries them. */
	private Vec3 hangingSpot(ServerPlayer player) {
		return getPassengerRidingPosition(player).subtract(player.getVehicleAttachmentPoint(this));
	}

	private void tickCarry(ServerLevel level, GauntCarry c) {
		if (!c.player.isAlive()) {
			c.player.stopRiding();
			return;
		}
		if (tickCount % TICKS_PER_SECOND == 0) {
			SanityTicker.markSeeingHorror(c.player);
		}
		Vec3 feet = c.player.position();
		double height = feet.y - GauntDropPoint.groundHeight(level, feet.x, feet.y, feet.z);
		// Out there nothing but a boat would help them. So that is only for when there is no land anywhere about.
		boolean atSea = GauntDirector.isAtSea(level, feet.add(0, -height, 0), config);
		boolean canSetDown = c.travelled >= c.plan.distance() && (!atSea || c.hasTurnedBack)
				&& canSetDown(level, c.player, height);
		c.phase = GauntFlight.next(c.phase, height - HEIGHT_TOLERANCE, c.travelled, c.plan, canSetDown, c.damage, config);
		double speed = config.gauntCarrySpeed();
		switch (c.phase) {
			case CLIMB -> fly(level, c.heading().scale(0.4).add(0, 0.9, 0).scale(speed));
			case CRUISE -> cruise(level, c, feet, feet.y - height);
			case DESCEND -> fly(level, new Vec3(0, -Math.min(speed, height - config.gauntDropHeight()), 0));
			case DROP -> {
				c.player.stopRiding();
				if (canSetDown && atSea) {
					KrakenDirector.startGrace(c.player, config);
				}
				return;
			}
		}
		c.addDistance(getDeltaMovement().horizontalDistance());
	}

	/** Flies on or, if it has found nowhere to let go for too long, back to where it took the player and past there. */
	private void cruise(ServerLevel level, GauntCarry c, Vec3 feet, double ground) {
		double speed = config.gauntCarrySpeed();
		// Over the void it keeps its height, or it would come back below the land that it left.
		double height = ground > level.getMinY() ? ground + config.gauntCarryHeight() : feet.y;
		c.returning |= GauntFlight.turnsBack(c.outward, c.plan, config);
		c.hasTurnedBack |= c.returning;
		if (c.returning) {
			Vec3 back = c.from.subtract(feet).horizontal();
			if (back.length() <= speed) {
				// Right over the spot, so that a step past it cannot make it miss the only safe ground.
				c.arrive();
				fly(level, back);
				return;
			}
			c.headBack(back);
			height = Math.max(height, c.from.y + config.gauntCarryHeight());
		}
		flyOver(level, c.heading(), feet.y, height, config.gauntCarryHeight(), speed);
	}

	/** Whether the landing below is safe, and it can come down to where it lets go without touching anything. */
	private boolean canSetDown(ServerLevel level, ServerPlayer player, double height) {
		Vec3 feet = player.position();
		double lowest = feet.y - Math.max(0, height - config.gauntDropHeight());
		return level.getWorldBorder().isWithinBounds(player.getBoundingBox())
				&& GauntDropPoint.isSafeBelow(level, feet.x, feet.y, feet.z)
				&& level.noBlockCollision(this, flyingBox().setMinY(lowest));
	}

	/** Everyone who rides it is being carried off, however they came to. */
	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);
		if (passenger instanceof ServerPlayer player) {
			carry = new GauntCarry(player, GauntFlight.plan(getRandom().nextDouble(), getRandom().nextDouble(), config));
			entityData.set(SWOOPING, false);
			GauntDirector.onTaken(player);
		}
	}

	/** However a carry ends, the night-gaunt's night ends with it. */
	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (passenger instanceof ServerPlayer player) {
			carry = null;
			GauntDirector.onReleased(player, config);
			player.setShiftKeyDown(player.getLastClientInput().shift());
			leave();
		}
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player && super.canAddPassenger(passenger);
	}

	/** They fall from where they hang, in place of being set on top of it. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return passenger.position();
	}

	/** The game lets nobody aim at what they ride, unless their eyes are inside it. */
	@Override
	public boolean canBePickedFromInside() {
		return isVehicle();
	}

	@Override
	public float getPickRadius() {
		return isVehicle() ? CARRYING_PICK_RADIUS : super.getPickRadius();
	}

	/* Flying */

	@Override
	public void travel(Vec3 input) {
		move(MoverType.SELF, getDeltaMovement());
	}

	/**
	 * Flies this way over the land, drawing level with a height, but never nearer to the ground than it must.
	 *
	 * @param way only its level part counts
	 * @param y the height now of what is to be that high: itself, or its rider's feet
	 */
	private void flyOver(ServerLevel level, Vec3 way, double y, double wantedY, double leastAboveGround, double speed) {
		Vec3 heading = way.horizontal().normalize();
		Vec3 ahead = position().add(heading.scale(LOOK_AHEAD));
		double ground = Math.max(GauntDropPoint.groundHeight(level, getX(), y, getZ()),
				GauntDropPoint.groundHeight(level, ahead.x, y, ahead.z));
		double rise = Math.clamp((Math.max(wantedY, ground + leastAboveGround) - y) * HEIGHT_GAIN,
				-SINK_SHARE * speed, RISE_SHARE * speed);
		fly(level, heading.scale(Math.sqrt(speed * speed - rise * rise)).add(0, rise, 0));
	}

	/** Moves by this much in this tick or, if something is in the way, climbs or goes round it. */
	private void fly(ServerLevel level, Vec3 wanted) {
		Vec3 way = wayRound(level, wanted);
		setDeltaMovement(way);
		if (way.horizontalDistanceSqr() > 1e-6) {
			float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), TURN_DEGREES);
			setYRot(yaw);
			setYBodyRot(yaw);
			setYHeadRot(yaw);
		}
	}

	private Vec3 wayRound(ServerLevel level, Vec3 unbounded) {
		// The border reaches up for ever, so there is no climbing over it.
		Vec3 wanted = withinBorder(level, unbounded);
		if (carry != null && !wanted.equals(unbounded)) {
			carry.turnInwards(unbounded, wanted);
		}
		// Land that is still loading is waited for.
		if (!level.isPositionEntityTicking(BlockPos.containing(position().add(wanted)))) {
			return Vec3.ZERO;
		}
		if (isClear(level, wanted)) {
			return wanted;
		}
		Vec3 flat = wanted.horizontal();
		if (wanted.y < 0 && isClear(level, flat)) {
			return flat;
		}
		Vec3 up = new Vec3(0, wanted.length(), 0);
		if (isClear(level, up)) {
			return up;
		}
		if (carry != null) {
			// Turned for good, so that it does not come straight back to where there was no way on.
			carry.turn();
			return Vec3.ZERO;
		}
		return List.of(flat.yRot(Mth.HALF_PI), flat.yRot(-Mth.HALF_PI), flat.reverse()).stream()
				.filter(aside -> isClear(level, aside))
				.findFirst().orElse(Vec3.ZERO);
	}

	/** Whether it, and whoever it carries, can move by this much without touching a block or leaving the world's border. */
	private boolean isClear(ServerLevel level, Vec3 movement) {
		return level.noBlockCollision(this, flyingBox().expandTowards(movement))
				&& withinBorder(level, movement).equals(movement);
	}

	/** This movement without what would take it, or whoever it carries, out past the world's border, or farther out. */
	private Vec3 withinBorder(ServerLevel level, Vec3 movement) {
		WorldBorder border = level.getWorldBorder();
		AABB box = flyingBox();
		return new Vec3(
				Math.clamp(movement.x, Math.min(0, border.getMinX() - box.minX), Math.max(0, border.getMaxX() - box.maxX)),
				movement.y,
				Math.clamp(movement.z, Math.min(0, border.getMinZ() - box.minZ), Math.max(0, border.getMaxZ() - box.maxZ)));
	}

	private AABB flyingBox() {
		return carry == null ? getBoundingBox() : getBoundingBox().minmax(carry.player.getBoundingBox());
	}

	/* Being hurt */

	@Override
	protected void actuallyHurt(ServerLevel level, DamageSource source, float damage) {
		float before = getHealth() + getAbsorptionAmount();
		super.actuallyHurt(level, source, damage);
		if (carry != null && source.getEntity() == carry.player) {
			carry.damage += before - getHealth() - getAbsorptionAmount();
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		ejectPassengers();
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		int hides = getRandom().nextIntBetweenInclusive(config.gauntHideMin(), config.gauntHideMax());
		if (killedByPlayer && hides > 0) {
			spawnAtLocation(level, new ItemStack(ModItems.GAUNT_HIDE, hides));
		}
	}

	/** It has no voice, and its wings make no sound. */
	@Override
	public boolean isSilent() {
		return true;
	}

	/**
	 * It is never saved. Its type cannot say so, as the game lets nobody ride what has an unsaved type. Nor may
	 * {@link #shouldBeSaved()}: when land unloads, the game removes only those that it means to save.
	 */
	@Override
	public boolean saveAsPassenger(ValueOutput output) {
		return false;
	}

	/* Staying in the air, and leaving blocks alone. */

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean onClimbable() {
		return false;
	}

	@Override
	protected void checkFallDamage(boolean onGround, BlockState onState, BlockPos pos) {
		// It never falls.
	}

	@Override
	public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
		// Cobwebs and the like do not hold it.
	}

	@Override
	public boolean isSteppingCarefully() {
		return true;
	}

	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean mayInteract(ServerLevel level, BlockPos pos) {
		return false;
	}

	/* Animation. The names are those of the animations that its model must have. */

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SWOOPING, false);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<NightGauntEntity>(MOVEMENT_CONTROLLER, BLEND_TICKS, test -> {
			NightGauntEntity gaunt = test.animatable();
			if (gaunt.isVehicle()) {
				return test.setAndContinue(CARRY);
			}
			return test.setAndContinue(gaunt.isSwooping() ? SWOOP : FLY);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
