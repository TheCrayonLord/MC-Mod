package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import java.util.List;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws the kraken's body. Its beak is at its own place, in the middle of its crown, and stays there however that is
 * turned: behind it while it swims, and up to its prey, or down, once it has come for them.
 *
 * <p>Next to no light gets down to where it swims, and the water there is as black as it is. So whoever looks down
 * from above the water would not see it if it were drawn in its own place. For them it takes the light from the
 * surface instead: a flat shade is laid on the water right above it, as large as the kraken is. Seen as small as it
 * would look from so far below, it would be all but hidden by the boat.
 */
public class KrakenShadowRenderer extends GeoEntityRenderer<KrakenShadowEntity, EntityRenderState> {
	/** How far it can be from its hitbox, in blocks: it is far longer than that is. */
	private static final double REACH_OUTSIDE_HITBOX = 17;
	/** How far above it the surface is looked for, in blocks: farther than it ever swims below a boat. */
	private static final int DEEPEST = 40;
	/** How far above the water the shade lies, in blocks. */
	private static final double CLEAR_OF_WATER = 0.01;

	/** What of it can be made out where no light comes down to. */
	private static final int LEAST_LIGHT = 5;

	/* How the model is made, in model units and degrees. */
	/** How far the middle of its head is behind its beak. */
	static final double HEAD = 2 * 16;
	/** How far its mantle hangs down, or goes up, when its crown is turned up or down. */
	static final double MANTLE_SLOPES = 12;
	/** How far each half of its beak opens. */
	static final double UPPER_OPENS = 32;
	static final double LOWER_OPENS = 36;

	/** How its head starts back from a blow: how far in sixteenths of a block, how far round, and how far its beak shuts. */
	private static final float FLINCH_BACK = 4;
	private static final float FLINCH_TURNS = 12;
	private static final float FLINCH_SHUTS = 0.75F;

	private static final DataTicket<Looks> LOOKS = DataTickets.create("eldritchhorror_kraken_looks", Looks.class);
	private static final DataTicket<Boats> BOATS = DataTickets.create("eldritchhorror_kraken_boats", Boats.class);

	/**
	 * @param turned which way its crown is turned: 0 is back, 1 up and -1 down
	 * @param opened how far its beak is open, from 0 to 1
	 * @param flinches how far it starts back from a blow, from 0 to 1
	 */
	private record Looks(float turned, float opened, float flinches) {
	}

	/** The boats that its shade must not lie in. */
	private record Boats(List<ShadeCutter.Boat> all) {
	}

	public KrakenShadowRenderer(EntityRendererProvider.Context context) {
		super(context, new KrakenShadowModel());
	}

	/** Keeps it from vanishing while only its arms, or only its shade on the water, are on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(KrakenShadowEntity shadow, float partialTicks) {
		return super.getBoundingBoxForCulling(shadow, partialTicks).inflate(REACH_OUTSIDE_HITBOX)
				.expandTowards(0, DEEPEST, 0);
	}

	@Override
	public void addRenderData(KrakenShadowEntity shadow, @Nullable Void related, EntityRenderState state, float partialTick) {
		state.addGeckolibData(LOOKS, new Looks(shadow.turned(partialTick), shadow.opened(partialTick),
				shadow.flinches(partialTick)));
		Double surface = surfaceOver(shadow);
		if (surface != null && entityRenderDispatcher.camera.position().y > surface) {
			state.addGeckolibData(KrakenShadowModel.SURFACE, surface);
			state.addGeckolibData(BOATS, boatsOver(shadow, surface, partialTick));
		}
	}

	@Override
	protected int getBlockLightLevel(KrakenShadowEntity shadow, BlockPos pos) {
		return Math.max(LEAST_LIGHT, super.getBlockLightLevel(shadow, pos));
	}

	/** The model has its crown up. This turns that, and moves the rest so that the beak stays where it is. */
	@Override
	public void adjustModelBonesForRender(RenderPassInfo<EntityRenderState> pass, BoneSnapshots bones) {
		Looks looks = pass.getGeckolibData(LOOKS);
		if (looks == null) {
			return;
		}
		double up = looks.turned * Math.PI / 2;
		bones.ifPresent("body", body -> body.setTranslateY((float) (HEAD * (1 - Math.sin(up))))
				.setTranslateZ((float) (-HEAD * Math.cos(up))));
		bones.ifPresent("head", head -> head.setRotX((float) (Math.PI / 2 - up))
				.setRotY((float) Math.toRadians(FLINCH_TURNS) * looks.flinches)
				.setTranslateY(-FLINCH_BACK * looks.flinches));
		float opened = looks.opened * (1 - FLINCH_SHUTS * looks.flinches);
		bones.ifPresent("mantle_1", mantle -> mantle.setRotX((float) (mantle.getRotX()
				- Math.toRadians(MANTLE_SLOPES) * looks.turned)));
		bones.ifPresent("beak_upper", half -> half.setRotX((float) -Math.toRadians(UPPER_OPENS * opened)));
		bones.ifPresent("beak_lower", half -> half.setRotX((float) Math.toRadians(LOWER_OPENS * opened)));
	}

	/** It comes out of the dark and goes back into it, and is not suddenly there or gone. */
	@Override
	public int getRenderColor(KrakenShadowEntity shadow, @Nullable Void related, float partialTick) {
		int color = super.getRenderColor(shadow, related, partialTick);
		return ARGB.color(Math.round(ARGB.alpha(color) * shadow.clearness(partialTick)), color);
	}

	private static Boats boatsOver(KrakenShadowEntity shadow, double surface, float partialTick) {
		AABB around = new AABB(shadow.getX(), surface, shadow.getZ(), shadow.getX(), surface, shadow.getZ())
				.inflate(REACH_OUTSIDE_HITBOX + 4, 1, REACH_OUTSIDE_HITBOX + 4);
		return new Boats(shadow.level().getEntitiesOfClass(AbstractBoat.class, around).stream().map(boat -> {
			Vec3 place = boat.getPosition(partialTick);
			return new ShadeCutter.Boat(place.x, place.z, boat.getYRot(partialTick));
		}).toList());
	}

	private static @Nullable Double surfaceOver(KrakenShadowEntity shadow) {
		Level level = shadow.level();
		BlockPos.MutableBlockPos pos = shadow.blockPosition().mutable();
		Double surface = null;
		for (int i = 0; i < DEEPEST; i++, pos.move(0, 1, 0)) {
			FluidState fluid = level.getFluidState(pos);
			if (!fluid.is(FluidTags.WATER)) {
				break;
			}
			surface = pos.getY() + (double) fluid.getHeight(level, pos) + CLEAR_OF_WATER;
		}
		return surface;
	}

	@Override
	public void preRenderPass(RenderPassInfo<EntityRenderState> pass, SubmitNodeCollector tasks) {
		Double surface = pass.getGeckolibData(KrakenShadowModel.SURFACE);
		if (surface != null) {
			pass.poseStack().last().pose().translateLocal(0, (float) (surface - pass.renderState().y), 0);
		}
	}

	@Override
	public @Nullable RenderType getRenderType(EntityRenderState state, Identifier texture) {
		return state.hasGeckolibData(KrakenShadowModel.SURFACE) ? RenderTypes.entityShadow(texture)
				: super.getRenderType(state, texture);
	}

	/** The game draws what can be seen through before the water, which would then cover the shade. This is for after. */
	@Override
	public void submitRenderTasks(RenderPassInfo<EntityRenderState> pass, OrderedSubmitNodeCollector tasks,
			@Nullable RenderType type) {
		boolean isShade = pass.getGeckolibData(KrakenShadowModel.SURFACE) != null;
		if (type != null && !isShade && FadingBody.isFading(pass)) {
			FadingBody.submit(pass, tasks, 2, getTextureLocation(pass.renderState()));
			return;
		}
		SubmitNodeCollection all = FadingBody.collection(tasks, 0);
		if (all == null || type == null || !isShade) {
			super.submitRenderTasks(pass, tasks, type);
			return;
		}
		Vec3 eye = pass.cameraState().pos;
		List<ShadeCutter.Boat> boats = pass.getOrDefaultGeckolibData(BOATS, new Boats(List.of())).all.stream()
				.map(boat -> new ShadeCutter.Boat(boat.x() - eye.x, boat.z() - eye.z, boat.yaw())).toList();
		Looks looks = pass.getGeckolibData(LOOKS);
		float spread = looks == null ? 0 : Math.abs(looks.turned);
		lay(pass, all, type, boats, 1 - spread);
		lay(pass, all, RenderTypes.entityShadow(((KrakenShadowModel) getGeoModel()).spreadTexture()), boats, spread);
	}

	private static void lay(RenderPassInfo<EntityRenderState> pass, SubmitNodeCollection all, RenderType type,
			List<ShadeCutter.Boat> boats, float share) {
		int color = pass.renderColor();
		int alpha = Math.round(ARGB.alpha(color) * share);
		if (alpha > 0) {
			all.afterTerrain.submit(new CustomFeatureRenderer.Submit(pass.poseStack().last().copy(), type, (pose, vertices) ->
					FadingBody.draw(pass, pose, new ShadeCutter(vertices, boats), ARGB.color(alpha, color))));
		}
	}
}
