package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedBlockGeoModel;
import com.geckolib.renderer.GeoObjectRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.util.GeckoLibUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.jspecify.annotations.Nullable;

/** Draws the warding float at the stern of a boat that has one. The less is left of it, the less it shines. */
public final class WardingFloatRenderer extends GeoObjectRenderer<WardingFloatRenderer.Hung, Integer, GeoRenderState> {
	/** How brightly the float of a boat shines. Absent if it has none. */
	private static final RenderStateDataKey<Integer> OF_BOAT = RenderStateDataKey.create(() -> "warding float");
	private static final DataTicket<Integer> SHINE = DataTickets.create("eldritchhorror_warding_float", Integer.class);
	/** The light that it gives itself, when it does not shine and at each step from there. */
	private static final int[] LIGHT = {0, 4, 9, 15};
	/** How far above its place the game draws a boat. */
	private static final float BOAT_RAISED = 0.375F;
	/** How far it swings to each side, in radians, and how long that takes to and fro, in ticks. */
	private static final float SWINGS = 0.1F;
	private static final float SWING_TICKS = 50;

	private static final WardingFloatRenderer ALL = new WardingFloatRenderer();

	/** There is nothing about a float that would need one of these each. */
	static final class Hung implements GeoAnimatable {
		private static final Hung ANY = new Hung();
		private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return animations;
		}
	}

	private static final class Model extends DefaultedBlockGeoModel<Hung> {
		private static final String NAME = "warding_float";

		private Model() {
			super(EldritchHorror.id(NAME));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return buildFormattedTexturePath(EldritchHorror.id(NAME + "_" + state.getOrDefaultGeckolibData(SHINE, 1)));
		}
	}

	private WardingFloatRenderer() {
		super(new Model());
	}

	@Override
	public void addRenderData(Hung hung, @Nullable Integer shine, GeoRenderState state, float partialTick) {
		state.addGeckolibData(SHINE, shine);
	}

	/** An ordinary one of these stands in the middle of a block. This one is where the boat is. */
	@Override
	public void adjustRenderPose(RenderPassInfo<GeoRenderState> pass) {
	}

	public static void extract(AbstractBoat boat, BoatRenderState state) {
		int shine = WardingFloats.shine(boat);
		state.setData(OF_BOAT, shine > 0 ? shine : null);
	}

	/** Draws it, if the boat has one. The pose is that in which the game draws the model of the boat. */
	public static void submit(BoatRenderState state, PoseStack pose, SubmitNodeCollector tasks, CameraRenderState camera) {
		Integer shine = state.getData(OF_BOAT);
		if (shine == null) {
			return;
		}
		pose.pushPose();
		// That model is upside down, and looks along another axis.
		pose.rotateDegrees(Axis.YP, -90);
		pose.scale(-1, -1, 1);
		pose.translate(0, -BOAT_RAISED, 0);
		float swing = SWINGS * Mth.sin(state.ageInTicks * Mth.TWO_PI / SWING_TICKS);
		int light = LightCoordsUtil.withBlock(state.lightCoords, Math.max(LightCoordsUtil.block(state.lightCoords), LIGHT[shine]));
		ALL.performRenderPass(Hung.ANY, shine, pose, tasks, camera, light, 0, (pass, bones) ->
				bones.ifPresent("lantern", lantern -> lantern.setRotZ(swing).setRotX(swing / 2)));
		pose.popPose();
	}
}
