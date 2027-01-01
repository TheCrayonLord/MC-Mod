package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import java.util.List;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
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
 * Draws the kraken's body as a darkness in the water.
 *
 * <p>Next to no light gets down to where it swims, and the water there is as black as it is. So whoever looks down
 * from above the water would not see it if it were drawn in its own place. For them it takes the light from the
 * surface instead: a flat shade is laid on the water right above it, as large as the kraken is. Seen as small as it
 * would look from so far below, it would be all but hidden by the boat.
 */
public class KrakenShadowRenderer extends GeoEntityRenderer<KrakenShadowEntity, EntityRenderState> {
	/** How far it can be from its hitbox, in blocks: it is far longer than that is. */
	private static final double REACH_OUTSIDE_HITBOX = 12;
	/** How far above it the surface is looked for, in blocks: farther than it ever swims below a boat. */
	private static final int DEEPEST = 40;
	/** How far above the water the shade lies, in blocks. */
	private static final double CLEAR_OF_WATER = 0.01;

	private static final DataTicket<Boats> BOATS = DataTickets.create("eldritchhorror_kraken_boats", Boats.class);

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
		Double surface = surfaceOver(shadow);
		if (surface != null && entityRenderDispatcher.camera.position().y > surface) {
			state.addGeckolibData(KrakenShadowModel.SURFACE, surface);
			state.addGeckolibData(BOATS, boatsOver(shadow, surface, partialTick));
		}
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
		SubmitNodeCollection all = tasks instanceof SubmitNodeStorage storage ? storage.order(0)
				: tasks instanceof SubmitNodeCollection collection ? collection : null;
		if (all == null || type == null || pass.getGeckolibData(KrakenShadowModel.SURFACE) == null) {
			super.submitRenderTasks(pass, tasks, type);
			return;
		}
		Vec3 eye = pass.cameraState().pos;
		List<ShadeCutter.Boat> boats = pass.getOrDefaultGeckolibData(BOATS, new Boats(List.of())).all.stream()
				.map(boat -> new ShadeCutter.Boat(boat.x() - eye.x, boat.z() - eye.z, boat.yaw())).toList();
		all.afterTerrain.submit(new CustomFeatureRenderer.Submit(pass.poseStack().last().copy(), type, (pose, vertices) -> {
			PoseStack poses = pass.poseStack();
			poses.pushPose();
			poses.last().set(pose);
			pass.renderPosed(() -> pass.model().render(pass, new ShadeCutter(vertices, boats), pass.packedLight(),
					pass.packedOverlay(), pass.renderColor()));
			poses.popPose();
		}));
	}
}
