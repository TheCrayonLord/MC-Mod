package io.github.thecrayonlord.eldritchhorror.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The stranger as a player sees it. It is for display only: a client adds it to its own world when told
 * to, and no server world ever has one. Nothing collides with it, and nothing can hit, push or aim at it.
 */
public class StrangerEntity extends Entity implements GeoEntity {
	/** How long it takes to go over from standing to slipping away. */
	private static final int BLEND_TICKS = 4;
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	/* Both lean it the way it goes, and hold it there until it is gone. */
	private static final RawAnimation SLIP_LEFT = RawAnimation.begin().thenPlayAndHold("slip");
	private static final RawAnimation SLIP_RIGHT = RawAnimation.begin().thenPlayAndHold("slip_right");

	private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
	private StrangerForm form = StrangerForm.HAT_AND_COAT;
	private RawAnimation animation = IDLE;

	public StrangerEntity(EntityType<? extends StrangerEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public StrangerForm form() {
		return form;
	}

	public void setForm(StrangerForm form) {
		this.form = form;
	}

	/** Has it lean to one of its own sides, as it slips away to there. Whoever shows it has to move it. */
	public void slip(boolean toItsRight) {
		animation = toItsRight ? SLIP_RIGHT : SLIP_LEFT;
	}

	/** At any distance, as the server has seen to that, and counts it as seen. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	/* It has nothing to send or to save, as it is never on a server. */

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<StrangerEntity>("movement", BLEND_TICKS,
				test -> test.setAndContinue(test.animatable().animation)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animations;
	}
}
