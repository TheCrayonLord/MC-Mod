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
import io.github.thecrayonlord.eldritchhorror.entity.TentaclePlace;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/**
 * Draws a tentacle from the files that {@code tools/make_kraken_assets.py} writes, from the crown of the body that it
 * grows from to what it holds. Its animations are made for a boat at the usual distance, and say how the part of it above
 * the water moves. {@link TentacleReach} bends that on to where the boat really is, and {@link TentacleShape} lays the
 * rest of it, and all of one that holds a swimmer.
 */
public class KrakenTentacleRenderer extends GeoEntityRenderer<KrakenTentacleEntity, LivingEntityRenderState> {
	/** How far it can be from a straight line between what it is drawn from and to, in blocks. */
	private static final double REACH_ASIDE = 5;
	private static final double UNITS_PER_BLOCK = 16;
	/** How long the last segment is, in model units. */
	static final double TIP = 4;
	/** It can be made out where no light comes down to. */
	private static final int LEAST_LIGHT = 4;

	private static final DataTicket<Scene> SCENE = DataTickets.create("eldritchhorror_kraken_scene", Scene.class);

	/**
	 * @param at where it is drawn
	 * @param rim where on the crown it grows
	 * @param stands where it stands in the surface for a boat, turned to that by so many degrees
	 * @param toBoat where the boat is from there
	 * @param closing how much it has closed on the boat, from 0 to 1
	 * @param swimmer where the swimmer has their feet, or null if it is there for a boat
	 * @param towardsSwimmer how much of the way it has come from the boat to them, from 0 to 1
	 * @param grown how much of its way from the crown to them it has come
	 * @param pain how much it thrashes
	 */
	private record Scene(Vec3 at, Vec3 rim, Vec3 stands, double yaw, Vec3 toBoat, double closing, @Nullable Vec3 swimmer,
			double towardsSwimmer, double grown, double pain, double seconds) {
	}

	public KrakenTentacleRenderer(EntityRendererProvider.Context context) {
		super(context, ModEntities.KRAKEN_TENTACLE);
	}

	/** Keeps it from vanishing while only its root, or only the part of it over the boat, is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(KrakenTentacleEntity tentacle, float partialTicks) {
		AABB all = super.getBoundingBoxForCulling(tentacle, partialTicks)
				.minmax(new AABB(tentacle.crown(partialTicks), tentacle.standsForBoat(partialTicks)));
		Vec3 swimmer = tentacle.swimmer(partialTicks);
		return (swimmer == null ? all : all.minmax(new AABB(swimmer, swimmer))).inflate(REACH_ASIDE);
	}

	@Override
	protected void extractLivingEntityRenderState(LivingEntity entity, LivingEntityRenderState state, float partialTick,
			ItemModelResolver items) {
		super.extractLivingEntityRenderState(entity, state, partialTick, items);
		// The bones alone say how it is turned. This is where a model is drawn as it is in its file.
		state.bodyRot = 180;
		state.yRot = 0;
	}

	@Override
	protected int getBlockLightLevel(KrakenTentacleEntity tentacle, BlockPos pos) {
		return Math.max(LEAST_LIGHT, super.getBlockLightLevel(tentacle, pos));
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
		Vec3 crown = tentacle.crown(partialTick);
		Vec3 stands = tentacle.standsForBoat(partialTick);
		Vec3 swimmer = tentacle.swimmer(partialTick);
		Vec3 out = stands.subtract(crown);
		double side = swimmer == null || tentacle.towardsSwimmer(partialTick) < 1 ? Math.atan2(out.z, out.x) : tentacle.side();
		state.addGeckolibData(SCENE, new Scene(tentacle.getPosition(partialTick), TentaclePlace.rim(crown, side), stands,
				tentacle.turnedToBoat(partialTick), tentacle.toBoat(), tentacle.closing(partialTick), swimmer,
				tentacle.towardsSwimmer(partialTick), tentacle.grown(partialTick),
				Math.min(1, tentacle.deathTime / 4.0), (tentacle.tickCount + partialTick) / 20.0));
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
		Scene scene = pass.getGeckolibData(SCENE);
		GeoBone[] segments = segments(pass);
		if (scene == null || segments.length == 0) {
			return;
		}
		double[] joints = DoubleStream.concat(Arrays.stream(segments).mapToDouble(GeoBone::pivotY),
				DoubleStream.of(segments[segments.length - 1].pivotY() + TIP)).toArray();
		TentacleShape shape = scene.swimmer == null ? null : TentacleShape.forSwimmer(joints, scene.rim, scene.swimmer,
				scene.grown, scene.pain, scene.seconds);
		if (shape == null || scene.towardsSwimmer < 1) {
			TentacleShape boat = forBoat(segments, joints, bones, scene);
			shape = shape == null ? boat : TentacleShape.between(boat, shape, scene.towardsSwimmer);
		}
		lay(segments, bones, shape.bones(joints, scene.at));
	}

	private static TentacleShape forBoat(GeoBone[] segments, double[] joints, BoneSnapshots bones, Scene scene) {
		double[] feet = Arrays.copyOf(joints, segments.length);
		// The files' turns are the other way about from the game's.
		double[] leans = Arrays.stream(segments).mapToDouble(segment -> -Math.toDegrees(bones.get(segment).getRotX())).toArray();
		TentacleReach reach = TentacleReach.towards(leans, feet,
				(scene.toBoat.horizontalDistance() - TentacleReach.BOAT_SIDE) * UNITS_PER_BLOCK,
				(scene.toBoat.y + TentacleReach.BOAT_RIM) * UNITS_PER_BLOCK);
		double lift = bones.get("arm").map(BoneSnapshot::getTranslateY).orElse(0F);
		Quaterniond[] turns = new Quaterniond[segments.length];
		Arrays.setAll(turns, i -> {
			BoneSnapshot segment = bones.get(segments[i]);
			return new Quaterniond().rotationZYX(segment.getRotZ(), segment.getRotY(),
					segment.getRotX() - Math.toRadians(scene.closing * reach.turns()[i]));
		});
		return TentacleShape.forBoat(turns, joints, Mth.lerp(scene.closing, lift, reach.lift()), scene.rim, scene.stands,
				scene.yaw);
	}

	private static void lay(GeoBone[] segments, BoneSnapshots bones, TentacleShape.Bone[] laid) {
		bones.ifPresent("arm", arm -> arm.setTranslation(0, 0, 0));
		for (int i = 0; i < segments.length; i++) {
			TentacleShape.Bone bone = laid[i];
			Vector3d angles = bone.turn().getEulerAnglesZYX(new Vector3d());
			// GeckoLib moves a bone to the other side than it is told to.
			bones.get(segments[i]).setRotation((float) angles.x, (float) angles.y, (float) angles.z)
					.setTranslation((float) -bone.move().x, (float) bone.move().y, (float) bone.move().z);
			float length = (float) bone.length();
			// What is drawn in at the crown is not to stick out of that.
			float width = length > 0 ? 1 : 0;
			bones.ifPresent("skin_" + (i + 1), skin -> skin.setScale(width, length, width));
		}
	}

	/** From the foot to the tip. */
	private static GeoBone[] segments(RenderPassInfo<?> pass) {
		return IntStream.iterate(1, number -> number + 1)
				.mapToObj(number -> pass.model().getBone("segment_" + number))
				.takeWhile(Optional::isPresent).map(Optional::get).toArray(GeoBone[]::new);
	}
}
