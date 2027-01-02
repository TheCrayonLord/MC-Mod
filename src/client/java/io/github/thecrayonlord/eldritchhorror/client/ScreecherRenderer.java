package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.state.AnimationPoint;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherGait;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherMotion;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Draws the screecher, and turns its head to where it looks on top of its animations. */
public class ScreecherRenderer extends GeoEntityRenderer<ScreecherEntity, LivingEntityRenderState> {
	/** How far its arms and jaws can be from its hitbox, in blocks. */
	private static final double REACH_OUTSIDE_HITBOX = 4;
	/** How the one that is drawn moves and where it looks. */
	private static final DataTicket<ScreecherMotion> MOTION = DataTickets.create("eldritchhorror_screecher_motion",
			ScreecherMotion.class);
	private static final ControllerState[] NONE = {};
	private static final Set<String> GAITS = Arrays.stream(ScreecherGait.values()).map(ScreecherGait::animation)
			.collect(Collectors.toUnmodifiableSet());

	private static final String SCREECH = "screech";
	/** How long its head takes to go from looking at someone to screeching, and back, in seconds. */
	private static final double SCREECH_BLEND = 0.2;
	/* Bending its neck far would take its head from where it is hit. */
	private static final double NECK_PITCH_SHARE = 0.15;
	private static final double HEAD_PITCH_SHARE = 1 - 2 * NECK_PITCH_SHARE;

	/* A strike and a screech are made for one that stands up. Bent low, all of it would go through the ceiling. */
	private static final Set<String> ACTING_BENT_LOW = Set.of("jaw_l", "jaw_r");
	private static final Set<String> ACTING_ON_A_WALL = Set.of("jaw_l", "jaw_r", "arm_r_upper", "arm_r_lower", "hand_r",
			"fingers_r");

	/* Used again for each that is drawn and each frame. */
	private final HeadTurn headTurn = new HeadTurn();
	private final Quaternionf body = new Quaternionf();
	private final Quaternionf rotation = new Quaternionf();
	private final Vector3f turn = new Vector3f();
	private final OnlySome onlySome = new OnlySome();

	/** Hides all bones but some from an animation. */
	private static final class OnlySome implements BoneSnapshots {
		private BoneSnapshots all;
		private Set<String> shown;

		private BoneSnapshots of(BoneSnapshots all, Set<String> shown) {
			this.all = all;
			this.shown = shown;
			return this;
		}

		@Override
		public Optional<BoneSnapshot> get(String name) {
			return shown.contains(name) ? all.get(name) : Optional.empty();
		}
	}

	public ScreecherRenderer(EntityRendererProvider.Context context) {
		super(context, new ScreecherModel());
		this.shadowRadius = 0.8F;
	}

	/** Keeps it from vanishing while only an arm of it is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(ScreecherEntity screecher, float partialTicks) {
		return super.getBoundingBoxForCulling(screecher, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}

	@Override
	public void addRenderData(ScreecherEntity screecher, @Nullable Void relatedObject, LivingEntityRenderState state,
			float partialTick) {
		state.addGeckolibData(MOTION, screecher.motion());
	}

	@Override
	public void applyAnimationControllers(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		ScreecherMotion motion = pass.getOrDefaultGeckolibData(MOTION, null);
		Set<String> acting = motion == null ? null : switch (motion.gait()) {
			case STOOP, CRAWL -> ACTING_BENT_LOW;
			case CLIMB -> ACTING_ON_A_WALL;
			default -> null;
		};
		if (acting == null) {
			super.applyAnimationControllers(pass, bones);
			return;
		}
		for (ControllerState state : states(pass)) {
			AnimationProcessor.createBoneSnapshots(state, isAction(state) ? onlySome.of(bones, acting) : bones);
		}
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		ScreecherMotion motion = pass.getOrDefaultGeckolibData(MOTION, null);
		double share = 1 - screeching(pass);
		BoneSnapshot neck = bones.get("neck").orElse(null);
		if (motion == null || neck == null || share <= 0) {
			return;
		}
		float partialTick = pass.renderState().getPartialTick();
		body.identity();
		for (GeoBone bone = neck.getBone().parent(); bone != null; bone = bone.parent()) {
			body.premul(HeadTurn.rotation(turnOf(bones.get(bone)), rotation));
		}
		headTurn.start(body, motion.headYaw(partialTick) * share, motion.headPitch(partialTick) * share);
		bend(neck, ScreecherBody.NECK_SHARE, NECK_PITCH_SHARE);
		bend(bones.get("neck_upper").orElse(null), ScreecherBody.NECK_UPPER_SHARE, NECK_PITCH_SHARE);
		bend(bones.get("head").orElse(null), ScreecherBody.HEAD_SHARE, HEAD_PITCH_SHARE);
	}

	private static ControllerState[] states(RenderPassInfo<LivingEntityRenderState> pass) {
		return pass.getOrDefaultGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, NONE);
	}

	private static boolean isAction(ControllerState state) {
		return !GAITS.contains(state.animationPoint().animation().name());
	}

	/** How far its head is taken up with screeching, from 0 to 1. */
	private static double screeching(RenderPassInfo<LivingEntityRenderState> pass) {
		for (ControllerState state : states(pass)) {
			AnimationPoint point = state.animationPoint();
			if (point.animation().name().equals(SCREECH)) {
				double time = Math.min(point.animTime(), point.animation().length() - point.animTime());
				return Math.clamp(time / SCREECH_BLEND, 0, 1);
			}
		}
		return 0;
	}

	/** Around X, Y and Z, in radians, with how the bone rests. */
	private Vector3f turnOf(BoneSnapshot bone) {
		GeoBone rest = bone.getBone();
		return turn.set(rest.baseRotX() + bone.getRotX(), rest.baseRotY() + bone.getRotY(), rest.baseRotZ() + bone.getRotZ());
	}

	private void bend(@Nullable BoneSnapshot bone, double yawShare, double pitchShare) {
		if (bone != null) {
			headTurn.bend(turnOf(bone), yawShare, pitchShare);
			GeoBone rest = bone.getBone();
			bone.setRotation(turn.x - rest.baseRotX(), turn.y - rest.baseRotY(), turn.z - rest.baseRotZ());
		}
	}
}
