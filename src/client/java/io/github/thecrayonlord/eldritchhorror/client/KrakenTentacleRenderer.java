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
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws a tentacle from the files that {@code tools/make_kraken_assets.py} writes. While it grips, it is bent on from
 * its animation, which is made for a boat at the usual distance, to where the boat really is.
 */
public class KrakenTentacleRenderer extends GeoEntityRenderer<KrakenTentacleEntity, LivingEntityRenderState> {
	/** How far it can be from its hitbox, in blocks: over the boat, and below the water. */
	private static final double REACH_OUTSIDE_HITBOX = 9;
	private static final double UNITS_PER_BLOCK = 16;
	/**
	 * Where it lies on the boat: on the side nearest to it, this far from the boat's middle and this high above the
	 * boat's own place. Any nearer, and its tip would be in the rider.
	 */
	static final double BOAT_SIDE = 0.95;
	static final double BOAT_RIM = 0.8;

	private static final DataTicket<Grip> GRIP = DataTickets.create("eldritchhorror_kraken_grip", Grip.class);

	/**
	 * Where it has to lie on the boat.
	 *
	 * @param share how much it has closed on it, from 0 to 1
	 */
	private record Grip(double share, double forward, double height) {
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
		Vec3 toBoat = tentacle.boatPosition().subtract(tentacle.position());
		state.addGeckolibData(GRIP, new Grip(tentacle.closing(partialTick), toBoat.horizontalDistance() - BOAT_SIDE,
				toBoat.y + BOAT_RIM));
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<LivingEntityRenderState> pass, BoneSnapshots bones) {
		Grip grip = pass.getGeckolibData(GRIP);
		GeoBone[] segments = segments(pass);
		if (grip == null || grip.share == 0 || segments.length == 0) {
			return;
		}
		double[] turns = new double[segments.length];
		double[] joints = new double[segments.length];
		for (int i = 0; i < segments.length; i++) {
			// The files' turns are the other way about from those that the game makes of them.
			turns[i] = -Math.toDegrees(bones.get(segments[i]).getRotX());
			joints[i] = segments[i].pivotY();
		}
		TentacleReach reach = TentacleReach.towards(turns, joints, grip.forward * UNITS_PER_BLOCK,
				grip.height * UNITS_PER_BLOCK);
		for (int i = 0; i < segments.length; i++) {
			BoneSnapshot segment = bones.get(segments[i]);
			segment.setRotX(segment.getRotX() - (float) Math.toRadians(grip.share * reach.turns()[i]));
		}
		bones.ifPresent("arm", arm -> arm.setTranslateY((float) (arm.getTranslateY()
				+ grip.share * (reach.lift() - arm.getTranslateY()))));
	}

	/** From the foot to the tip. */
	private static GeoBone[] segments(RenderPassInfo<?> pass) {
		return IntStream.iterate(1, number -> number + 1)
				.mapToObj(number -> pass.model().getBone("segment_" + number))
				.takeWhile(Optional::isPresent).map(Optional::get).toArray(GeoBone[]::new);
	}
}
