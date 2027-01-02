package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import java.util.List;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The head or a claw of a screecher, as a target that is not seen by itself and is in nobody's way. A blow at it, and what
 * is shot at it, counts as if it had hit the body. All else that could hurt it reaches the body without it.
 */
public class ScreecherPart extends Entity {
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
			if (owner != null) {
				player.attack(owner);
				if (level.isClientSide()) {
					// The game does this after each blow, but not after one that this takes the place of.
					player.resetAttackStrengthTicker();
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** What a blow at this is really at: the screecher, if this is a part of one. */
	public static Entity wholeOf(Entity target) {
		return target instanceof ScreecherPart part && part.owner() != null ? part.owner() : target;
	}

	/** The screecher that it belongs to. Null once that is gone, and on a client that does not know of it yet. */
	public @Nullable ScreecherEntity owner() {
		return level().getEntity(entityData.get(OWNER_ID)) instanceof ScreecherEntity owner && !owner.isRemoved() ? owner : null;
	}

	/** Which part it is: its place in the list that {@link ScreecherBody} gives. */
	public int index() {
		return entityData.get(INDEX);
	}

	void place(ScreecherBody.Box box) {
		if (size.width() != (float) box.width() || size.height() != (float) box.height()) {
			size = EntityDimensions.fixed((float) box.width(), (float) box.height());
			refreshDimensions();
		}
		setPos(box.x(), box.y(), box.z());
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
			List<ScreecherBody.Box> boxes = owner.motion().parts();
			place(boxes.get(Math.clamp(index(), 0, boxes.size() - 1)));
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

	/** Blows come by way of {@link #register}, and blasts, fire and the like hit the body by themselves. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		ScreecherEntity owner = owner();
		return owner != null && source.is(DamageTypeTags.IS_PROJECTILE) && owner.hurtServer(level, source, damage);
	}

	/** Only what is shot at it sets it alight, as it is never in a fire as far as the game knows. */
	@Override
	public void igniteForTicks(int ticks) {
		ScreecherEntity owner = owner();
		if (owner != null) {
			owner.igniteForTicks(ticks);
		}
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
