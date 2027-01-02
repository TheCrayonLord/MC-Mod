package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Draws a tentacle from the files that {@code tools/make_kraken_assets.py} writes. While it grips, it is bent on from
 * its animation, which is made for a boat at the usual distance, to where the boat really is. One that holds a swimmer
 * far below the surface is drawn out as well, so that it is seen all the way up to there.
 */
public class KrakenTentacleRenderer extends GeoEntityRenderer<KrakenTentacleEntity, LivingEntityRenderState> {
	/** How far it can be from its hitbox, in blocks: over the boat, and below the water. */
	private static final double REACH_OUTSIDE_HITBOX = 9;
	private static final double UNITS_PER_BLOCK = 16;

	private static final DataTicket<Grip> GRIP = DataTickets.create("eldritchhorror_kraken_grip", Grip.class);
	private static final DataTicket<DrawnOut> DRAWN_OUT = DataTickets.create("eldritchhorror_kraken_drawn_out",
			DrawnOut.class);

	/** @param share how much it has closed on what it holds, from 0 to 1 */
	private record Grip(double share, TentacleGrip at) {
	}

	/**
	 * @param deep how far its own place is below the surface that it is seen to reach, in blocks
	 * @param rootless how much of its root is drawn in, from 0 to 1
	 */
	private record DrawnOut(double deep, double rootless) {
	}

	public KrakenTentacleRenderer(EntityRendererProvider.Context context) {
		super(context, ModEntities.KRAKEN_TENTACLE);
	}

	/** Keeps it from vanishing while only the part of it over the boat is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(KrakenTentacleEntity tentacle, float partialTicks) {
		return super.getBoundingBoxForCulling(tentacle, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}

	@Override
	protected void extractLivingEntityRenderState(LivingEntity entity, LivingEntityRenderState state, float partialTick,
			ItemModelResolver items) {
		super.extractLivingEntityRenderState(entity, state, partialTick, items);
		// The game lets a body lag behind the way it is turned. This always faces the boat.
		state.bodyRot = entity.getYRot(partialTick);
		if (entity instanceof KrakenTentacleEntity tentacle) {
			state.bodyRot += tentacle.closing(partialTick) * (float) grip(tentacle, partialTick).aside();
		}
		state.yRot = 0;
	}

	/** Red when struck, as anything is, but not for as long as it goes on dying: it is to be seen to thrash. */
	@Override
	public int getPackedOverlay(KrakenTentacleEntity tentacle, @Nullable Void related, float u, float partialTick) {
		return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(tentacle.hurtTime > 0));
	}

	/** It does not fall on its side as mobs do. */
	@Override
	protected float getDeathMaxRotation(GeoRenderState state) {
		return 0;
	}

	@Override
	public void addRenderData(KrakenTentacleEntity tentacle, @Nullable Void related, LivingEntityRenderState state,
			float partialTick) {
		state.addGeckolibData(GRIP, new Grip(tentacle.closing(partialTick), grip(tentacle, partialTick)));
		state.addGeckolibData(DRAWN_OUT, new DrawnOut(tentacle.drawnOut(partialTick), tentacle.rootless(partialTick)));
	}

	private static TentacleGrip grip(KrakenTentacleEntity tentacle, float partialTick) {
		return TentacleGrip.on(tentacle.toBoat(), tentacle.toSwimmer(partialTick), tentacle.towardsSwimmer(partialTick));
	}

	/** Whoever is under water sees it before it breaks the surface, and after it has gone down. */
	@Override
	public int getRenderColor(KrakenTentacleEntity tentacle, @Nullable Void related, float partialTick) {
		int color = super.getRenderColor(tentacle, related, partialTick);
		return ARGB.color(Math.round(ARGB.alpha(color) * tentacle.clearness(partialTick)), color);
	}

	@Override
	public void submitRenderTasks(RenderPassInfo<LivingEntityRenderState> pass, OrderedSubmitNodeCollector tasks,
			@Nullable RenderType type) {
		if (type != null && FadingBody.isFading(pass)) {
			FadingBody.submit(pass, tasks, 1, getTextureLocation(pass.renderState()));
		} else {
			super.submitRenderTasks(pass, tasks, type);
		}
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		Grip grip = pass.getGeckolibData(GRIP);
		GeoBone[] segments = segments(pass);
		if (grip == null || segments.length == 0) {
			return;
		}
		DrawnOut drawnOut = pass.getGeckolibData(DRAWN_OUT);
		if (grip.share > 0) {
			reach(segments, bones, grip);
		}
		if (drawnOut != null && (drawnOut.deep > 0 || drawnOut.rootless > 0)) {
			drawOut(segments, bones, drawnOut);
		}
	}

	private static void reach(GeoBone[] segments, BoneSnapshots bones, Grip grip) {
		double[] joints = joints(segments);
		TentacleReach reach = TentacleReach.towards(turns(segments, bones), joints, grip.at.forward() * UNITS_PER_BLOCK,
				grip.at.height() * UNITS_PER_BLOCK);
		for (int i = 0; i < segments.length; i++) {
			turn(bones.get(segments[i]), grip.share * reach.turns()[i]);
		}
		bones.ifPresent("arm", arm -> arm.setTranslateY((float) (arm.getTranslateY()
				+ grip.share * (reach.lift() - arm.getTranslateY()))));
	}

	private static void drawOut(GeoBone[] segments, BoneSnapshots bones, DrawnOut drawnOut) {
		double[] joints = joints(segments);
		double foot = joints[0] + bones.get("arm").map(BoneSnapshot::getTranslateY).orElse(0F);
		TentacleStretch stretch = TentacleStretch.raising(turns(segments, bones), joints, foot,
				drawnOut.deep * UNITS_PER_BLOCK, drawnOut.rootless);
		// The front of a model is where its last axis goes down.
		bones.ifPresent("arm", arm -> arm.setTranslateY((float) (arm.getTranslateY() + stretch.up()))
				.setTranslateZ((float) (arm.getTranslateZ() - stretch.forward())));
		for (int i = 0; i < segments.length; i++) {
			float length = (float) stretch.lengths()[i];
			float width = (float) stretch.widths()[i];
			turn(bones.get(segments[i]), stretch.turns()[i]);
			bones.ifPresent("skin_" + (i + 1), skin -> skin.setScale(width, length, width));
			if (i + 1 < segments.length) {
				BoneSnapshot next = bones.get(segments[i + 1]);
				next.setTranslateY(next.getTranslateY() + (float) ((length - 1) * (joints[i + 1] - joints[i])));
			}
		}
	}

	/** The lean of each segment from the one before it. The files' turns are the other way about from the game's. */
	private static double[] turns(GeoBone[] segments, BoneSnapshots bones) {
		return Arrays.stream(segments).mapToDouble(segment -> -Math.toDegrees(bones.get(segment).getRotX())).toArray();
	}

	private static double[] joints(GeoBone[] segments) {
		return Arrays.stream(segments).mapToDouble(GeoBone::pivotY).toArray();
	}

	private static void turn(BoneSnapshot segment, double degrees) {
		segment.setRotX(segment.getRotX() - (float) Math.toRadians(degrees));
	}

	/** From the foot to the tip. */
	private static GeoBone[] segments(RenderPassInfo<?> pass) {
		return IntStream.iterate(1, number -> number + 1)
				.mapToObj(number -> pass.model().getBone("segment_" + number))
				.takeWhile(Optional::isPresent).map(Optional::get).toArray(GeoBone[]::new);
	}
}
