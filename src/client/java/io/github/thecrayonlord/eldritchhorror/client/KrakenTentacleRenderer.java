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
import java.util.Comparator;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
	/**
	 * Where it lies on the boat: on the side nearest to it, this far from the boat's middle and this high above the
	 * boat's own place. Any nearer, and its tip would be in the rider.
	 */
	static final double BOAT_SIDE = 0.95;
	static final double BOAT_RIM = 0.8;
	/**
	 * Where it lies on a swimmer: this far to one side of them, and this high above their feet. It would be all that
	 * they saw if it came down in front of them, and would go through their head if it came down behind.
	 */
	private static final double BESIDE_SWIMMER = 0.6;
	private static final double SWIMMER_WAIST = 0.8;

	private static final DataTicket<Grip> GRIP = DataTickets.create("eldritchhorror_kraken_grip", Grip.class);
	/** How far its own place is below the surface that it is seen to reach, in blocks. */
	private static final DataTicket<Double> DRAWN_OUT = DataTickets.create("eldritchhorror_kraken_drawn_out", Double.class);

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
		if (entity instanceof KrakenTentacleEntity tentacle) {
			Vec3 toSwimmer = toSwimmer(tentacle, partialTick);
			if (toSwimmer != null) {
				state.bodyRot += tentacle.closing(partialTick)
						* (float) Math.toDegrees(Math.atan2(BESIDE_SWIMMER, toSwimmer.horizontalDistance()));
			}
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
		state.addGeckolibData(GRIP, grip(tentacle, partialTick));
		state.addGeckolibData(DRAWN_OUT, tentacle.drawnOut(partialTick));
	}

	private static Grip grip(KrakenTentacleEntity tentacle, float partialTick) {
		double closing = tentacle.closing(partialTick);
		Vec3 toSwimmer = toSwimmer(tentacle, partialTick);
		if (toSwimmer != null) {
			return new Grip(closing, Math.hypot(toSwimmer.horizontalDistance(), BESIDE_SWIMMER),
					toSwimmer.y + SWIMMER_WAIST);
		}
		Vec3 toBoat = tentacle.boatPosition().subtract(tentacle.position());
		return new Grip(closing, toBoat.horizontalDistance() - BOAT_SIDE, toBoat.y + BOAT_RIM);
	}

	/**
	 * Where the swimmer is that it holds, from where it stands, as this client sees them both: what it hears of where
	 * the tentacle goes comes late. Null if it holds no swimmer.
	 */
	private static @Nullable Vec3 toSwimmer(KrakenTentacleEntity tentacle, float partialTick) {
		if (tentacle.closing(partialTick) == 0) {
			return null;
		}
		Vec3 held = tentacle.boatPosition();
		AABB there = new AABB(held, held);
		if (!tentacle.level().getEntitiesOfClass(AbstractBoat.class, there.inflate(1)).isEmpty()) {
			return null;
		}
		return tentacle.level().getEntitiesOfClass(Player.class, there.inflate(1.5, 3, 1.5), player -> !player.isPassenger())
				.stream().min(Comparator.comparingDouble(player -> player.distanceToSqr(held)))
				.map(player -> player.getPosition(partialTick).subtract(tentacle.getPosition(partialTick))).orElse(null);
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
		double drawnOut = pass.getOrDefaultGeckolibData(DRAWN_OUT, 0.0);
		if (grip.share > 0) {
			reach(segments, bones, grip);
		}
		if (drawnOut > 0) {
			drawOut(segments, bones, drawnOut * UNITS_PER_BLOCK);
		}
	}

	private static void reach(GeoBone[] segments, BoneSnapshots bones, Grip grip) {
		double[] joints = joints(segments);
		TentacleReach reach = TentacleReach.towards(turns(segments, bones), joints, grip.forward * UNITS_PER_BLOCK,
				grip.height * UNITS_PER_BLOCK);
		for (int i = 0; i < segments.length; i++) {
			turn(bones.get(segments[i]), grip.share * reach.turns()[i]);
		}
		bones.ifPresent("arm", arm -> arm.setTranslateY((float) (arm.getTranslateY()
				+ grip.share * (reach.lift() - arm.getTranslateY()))));
	}

	private static void drawOut(GeoBone[] segments, BoneSnapshots bones, double deep) {
		double[] joints = joints(segments);
		TentacleStretch stretch = TentacleStretch.raising(turns(segments, bones), joints, deep);
		for (int i = 0; i < segments.length; i++) {
			float length = (float) stretch.lengths()[i];
			turn(bones.get(segments[i]), stretch.turns()[i]);
			bones.ifPresent("skin_" + (i + 1), skin -> skin.setScaleY(length));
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
