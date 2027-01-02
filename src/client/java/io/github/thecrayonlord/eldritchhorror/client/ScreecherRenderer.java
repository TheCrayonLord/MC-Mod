package io.github.thecrayonlord.eldritchhorror.client;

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
import java.util.Optional;
import java.util.Set;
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
	private static final DataTicket<Look> LOOK = DataTickets.create("eldritchhorror_screecher_look", Look.class);
	private static final ControllerState[] NONE = {};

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

	/** How it moves and where it looks: to the right of its body, and down, in degrees. */
	private record Look(ScreecherGait gait, float yaw, float pitch) {
		private static final Look AHEAD = new Look(ScreecherGait.IDLE, 0, 0);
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
		state.addGeckolibData(LOOK, new Look(screecher.motion().gait(), screecher.motion().headYaw(partialTick),
				screecher.motion().headPitch(partialTick)));
	}

	@Override
	public void applyAnimationControllers(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		ScreecherGait gait = look(pass).gait();
		Set<String> acting = switch (gait) {
			case STOOP, CRAWL -> ACTING_BENT_LOW;
			case CLIMB -> ACTING_ON_A_WALL;
			default -> null;
		};
		if (acting == null) {
			super.applyAnimationControllers(pass, bones);
			return;
		}
		ControllerState[] states = states(pass);
		for (ControllerState state : states) {
			pass.renderState().addGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, new ControllerState[] {state});
			super.applyAnimationControllers(pass, isAction(state)
					? name -> acting.contains(name) ? bones.get(name) : Optional.empty() : bones);
		}
		pass.renderState().addGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, states);
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		Look look = look(pass);
		double share = 1 - screeching(pass);
		BoneSnapshot neck = bones.get("neck").orElse(null);
		if (neck == null || share <= 0) {
			return;
		}
		HeadTurn turn = new HeadTurn(turnInModel(neck.getBone().parent(), bones), look.yaw() * share, look.pitch() * share);
		bend(turn, neck, ScreecherBody.NECK_SHARE, NECK_PITCH_SHARE);
		bones.ifPresent("neck_upper", bone -> bend(turn, bone, ScreecherBody.NECK_UPPER_SHARE, NECK_PITCH_SHARE));
		bones.ifPresent("head", bone -> bend(turn, bone, ScreecherBody.HEAD_SHARE, HEAD_PITCH_SHARE));
	}

	private static Look look(RenderPassInfo<LivingEntityRenderState> pass) {
		return pass.getOrDefaultGeckolibData(LOOK, Look.AHEAD);
	}

	private static ControllerState[] states(RenderPassInfo<LivingEntityRenderState> pass) {
		return pass.getOrDefaultGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, NONE);
	}

	private static boolean isAction(ControllerState state) {
		String name = state.animationPoint().animation().name();
		for (ScreecherGait gait : ScreecherGait.values()) {
			if (gait.animation().equals(name)) {
				return false;
			}
		}
		return true;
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

	private static Quaternionf turnInModel(@Nullable GeoBone bone, BoneSnapshots bones) {
		return bone == null ? new Quaternionf()
				: turnInModel(bone.parent(), bones).mul(HeadTurn.rotation(turnOf(bones.get(bone))));
	}

	/** Around X, Y and Z, in radians, with how the bone rests. */
	private static Vector3f turnOf(BoneSnapshot bone) {
		GeoBone rest = bone.getBone();
		return new Vector3f(rest.baseRotX() + bone.getRotX(), rest.baseRotY() + bone.getRotY(),
				rest.baseRotZ() + bone.getRotZ());
	}

	private static void bend(HeadTurn turn, BoneSnapshot bone, double yawShare, double pitchShare) {
		Vector3f bent = turn.bend(turnOf(bone), yawShare, pitchShare);
		GeoBone rest = bone.getBone();
		bone.setRotation(bent.x - rest.baseRotX(), bent.y - rest.baseRotY(), bent.z - rest.baseRotZ());
	}
}
