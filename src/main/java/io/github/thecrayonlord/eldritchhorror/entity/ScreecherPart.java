package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The head or a claw of a screecher, as a target that is not seen by itself and is in nobody's way. A blow at it, and what
 * is shot at it, hits the body in its place, unless there is a block between the two: the screecher cannot strike through
 * one either. All else that could hurt it reaches the body without it.
 */
public class ScreecherPart extends Entity implements ScreecherBody.Target {
	/** How far a player's look is followed to where it meets a part, in blocks. No blow reaches farther. */
	private static final double LOOK = 16;

	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(ScreecherPart.class,
			EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(ScreecherPart.class,
			EntityDataSerializers.INT);

	private EntityDimensions size = getType().getDimensions();

	public ScreecherPart(EntityType<? extends ScreecherPart> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** One of this screecher's, by its place in the list that {@link ScreecherBody} gives. */
	ScreecherPart(ScreecherEntity owner, int index) {
		this(ModEntities.SCREECHER_PART, owner.level());
		entityData.set(OWNER_ID, owner.getId());
		entityData.set(INDEX, index);
	}

	/** Does to the screecher what a player does to a part of it, on the server and on their own client. */
	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (!(target instanceof ScreecherPart part) || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			ScreecherEntity owner = part.owner();
			// A client knows only about where the two are, so it leaves it to the server.
			if (owner == null || !level.isClientSide() && !part.isOpenTo(player)) {
				return InteractionResult.FAIL;
			}
			player.attack(owner);
			if (level.isClientSide()) {
				// The game does this after each blow, but not after one that this takes the place of.
				player.resetAttackStrengthTicker();
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** What a blow at this is really at: the screecher, if this is a part of one. */
	public static Entity wholeOf(Entity target) {
		return target instanceof ScreecherPart part && part.owner() != null ? part.owner() : target;
	}

	/** A hit at a screecher in place of one at a part of it. Any other is left as it is. */
	public static EntityHitResult wholeOf(EntityHitResult hit) {
		Entity whole = wholeOf(hit.getEntity());
		return whole == hit.getEntity() ? hit : new EntityHitResult(whole, hit.getLocation());
	}

	/** These hits in their order, with no more than one at each screecher, whichever of its parts were hit. */
	public static Collection<EntityHitResult> wholesOf(Collection<EntityHitResult> hits) {
		Map<Entity, EntityHitResult> wholes = new LinkedHashMap<>();
		for (EntityHitResult hit : hits) {
			EntityHitResult whole = wholeOf(hit);
			wholes.putIfAbsent(whole.getEntity(), whole);
		}
		return wholes.values();
	}

	/** As above, without those at parts that are behind a block for this attacker. */
	public static Collection<EntityHitResult> wholesOf(Collection<EntityHitResult> hits, LivingEntity attacker) {
		return wholesOf(hits.stream()
				.filter(hit -> !(hit.getEntity() instanceof ScreecherPart part) || part.isOpenTo(attacker)).toList());
	}

	private boolean isOpenTo(LivingEntity attacker) {
		Vec3 eyes = attacker.getEyePosition();
		return isOpenTo(eyes, eyes.add(attacker.getHeadLookAngle().scale(LOOK)));
	}

	/**
	 * Whether no block is between the body and where what comes this way meets this. If it would pass it by, as a look that the
	 * server knows late may, then where it would meet it on the way to its middle.
	 */
	public boolean isOpenTo(Vec3 from, Vec3 to) {
		ScreecherEntity owner = owner();
		if (owner == null) {
			return false;
		}
		AABB box = getBoundingBox();
		Vec3 middle = box.getCenter();
		Vec3 met = box.contains(from) ? from
				: box.clip(from, to).or(() -> box.clip(from, middle)).orElse(middle);
		return level().clip(new ClipContext(new Vec3(owner.getX(), middle.y, owner.getZ()), met, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, CollisionContext.of(owner))).getType() == HitResult.Type.MISS;
	}

	/** The screecher that it belongs to. Null once that is gone, and on a client that does not know of it yet. */
	public @Nullable ScreecherEntity owner() {
		return level().getEntity(entityData.get(OWNER_ID)) instanceof ScreecherEntity owner && !owner.isRemoved() ? owner : null;
	}

	/** Which part it is: its place in the list that {@link ScreecherBody} gives. */
	public int index() {
		return entityData.get(INDEX);
	}

	@Override
	public void box(double x, double y, double z, double width, double height) {
		if (size.width() != (float) width || size.height() != (float) height) {
			size = EntityDimensions.fixed((float) width, (float) height);
			refreshDimensions();
		}
		setPos(x, y, z);
	}

	/** The screecher places its parts on the server. On a client each follows by itself, as the server sends no moves. */
	@Override
	public void tick() {
		ScreecherEntity owner = owner();
		if (owner == null) {
			if (!level().isClientSide()) {
				discard();
			}
			return;
		}
		if (level().isClientSide()) {
			owner.motion().place(Math.clamp(index(), 0, ScreecherBody.PARTS - 1), this);
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		// The game asks for it before any field here is set.
		return size == null ? super.getDimensions(pose) : size;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(OWNER_ID, 0);
		data.define(INDEX, 0);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		// Never saved.
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		// Never saved.
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	/** Blows and what is shot at it are turned to the body before they get here. Blasts, fire and the like hit that by themselves. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public void thunderHit(ServerLevel level, LightningBolt bolt) {
		// The body is struck if it is near enough.
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public void kill(ServerLevel level) {
		// It goes when its screecher does.
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		return InteractionResult.PASS;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public void push(Entity other) {
		// It is in nobody's way.
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE_ENTITY;
	}

	/** Keeps it from pressing plates and pulling tripwires. */
	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}
}
