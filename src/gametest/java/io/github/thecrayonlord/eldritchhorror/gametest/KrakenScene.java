package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.net.BoatHoldPayload;
import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenExposed;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A stretch of deep ocean, for tests of the kraken: a {@link GauntScene} on land that no other test uses, with a
 * pool dug in it and the biome of an ocean round its middle. Time passes in it for boats, for whatever floats
 * about, and for the kraken. Places are given in blocks from the one that the player stands in at first, which is
 * above the middle of the pool.
 */
final class KrakenScene {
	private static final int LAND = 22;
	private static final double EVERYWHERE = 100;
	private static final int OCEAN_REACH = 16;
	private static final int OCEAN_HEIGHT = 4;
	/** The topmost block of the water. */
	static final int SURFACE = -1;
	/** Where the feet of one who treads water are. */
	static final double TREADING = SURFACE - 0.5;

	final GauntScene scene;
	final GameTestHelper helper;
	final ServerLevel level;
	/** The one whom it comes for. Another once they were eaten and the test goes on. */
	ServerPlayer player;
	/** How many ticks have passed. */
	long ticks;
	private final List<Rower> rowers = new ArrayList<>();
	private final List<Swimmer> swimmers = new ArrayList<>();
	private final Map<UUID, List<BoatHoldPayload>> holds = new HashMap<>();
	private final Map<UUID, List<SoundEvent>> sounds = new HashMap<>();
	private final Map<UUID, Component> deaths = new HashMap<>();
	/** The client of the player whom {@link #pull} had taken. */
	Swimmer client;
	/** Whether the kraken is there to see to its tentacles. */
	boolean krakenTicks = true;

	private KrakenScene(GauntScene scene) {
		this.scene = scene;
		this.helper = scene.helper;
		this.level = scene.level;
		this.player = scene.player;
	}

	/** A pool of 8 blocks of water to each side of the middle, this deep, in an ocean. */
	static void run(GameTestHelper helper, int depth, Consumer<KrakenScene> body) {
		run(helper, 8, 8, depth, body);
	}

	/** As {@link #run(GameTestHelper, int, Consumer)}, with this much water to the east of the middle. */
	static void run(GameTestHelper helper, int east, int depth, Consumer<KrakenScene> body) {
		run(helper, 8, east, depth, body);
	}

	/** As {@link #run(GameTestHelper, int, int, Consumer)}, with this much water to the other three sides. */
	static void run(GameTestHelper helper, int reach, int east, int depth, Consumer<KrakenScene> body) {
		GauntScene.run(helper, LAND, start -> { }, start -> true, scene -> {
			KrakenScene sea = new KrakenScene(scene);
			Holder<Biome> land = scene.level.getBiome(BlockPos.containing(scene.start));
			try {
				sea.pool(-reach, -reach, east, reach, depth);
				sea.setBiome(Biomes.DEEP_OCEAN);
				body.accept(sea);
			} finally {
				KrakenDirector.visits(sea.level).forEach(KrakenDirector::end);
				sea.entities(Entity.class).stream().filter(entity -> !(entity instanceof Player)).forEach(Entity::discard);
				sea.setBiome(land);
			}
		});
	}

	/* The sea */

	BlockPos at(int x, int y, int z) {
		return BlockPos.containing(scene.start).offset(x, y, z);
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		BlockPos.betweenClosed(at(x0, y0, z0), at(x1, y1, z1)).forEach(pos -> scene.set(pos, block));
	}

	/** Digs a pool with its surface level with the ground, in a basin of stone. */
	void pool(int x0, int z0, int x1, int z1, int depth) {
		fill(x0 - 1, SURFACE - depth, z0 - 1, x1 + 1, SURFACE, z1 + 1, Blocks.STONE);
		fill(x0, SURFACE - depth + 1, z0, x1, SURFACE, z1, Blocks.WATER);
	}

	void setBiome(ResourceKey<Biome> biome) {
		setBiome(level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
	}

	private void setBiome(Holder<Biome> biome) {
		FillBiomeCommand.fill(level, at(-OCEAN_REACH, -OCEAN_HEIGHT, -OCEAN_REACH),
				at(OCEAN_REACH, OCEAN_HEIGHT, OCEAN_REACH), biome).ifRight(e -> {
					throw new IllegalStateException(e);
				});
	}

	/* What floats on it */

	/** A boat at rest on the water. */
	<T extends AbstractBoat> T boat(EntityType<T> type, double x, double z) {
		T boat = type.create(level, EntitySpawnReason.EVENT);
		boat.snapTo(scene.start.add(x, SURFACE + 0.55, z));
		level.addFreshEntity(boat);
		for (int i = 0; i < 40; i++) {
			level.tickNonPassenger(boat);
		}
		return boat;
	}

	/** A boat in the middle with the player in it. */
	AbstractBoat boatWithPlayer() {
		AbstractBoat boat = boat(EntityTypes.OAK_BOAT, 0, 0);
		board(player, boat);
		return boat;
	}

	void board(LivingEntity rider, AbstractBoat boat) {
		helper.assertTrue(rider.startRiding(boat, true, true), "they should board the boat");
		if (rider instanceof ServerPlayer seated) {
			// The game heeds only who was in the boat at the last tick of their connection.
			seated.connection.tick();
			read(seated);
		}
	}

	<T extends Entity> List<T> entities(Class<T> type) {
		return level.getEntitiesOfClass(type, new AABB(scene.start, scene.start).inflate(EVERYWHERE),
				entity -> !entity.isRemoved());
	}

	List<KrakenTentacleEntity> tentacles() {
		return entities(KrakenTentacleEntity.class);
	}

	List<KrakenShadowEntity> shadows() {
		return entities(KrakenShadowEntity.class);
	}

	/** Has the player tread water here, in blocks from the middle, with their head out of it. */
	void swim(ServerPlayer swimmer, double x, double z) {
		dive(swimmer, x, TREADING, z);
	}

	/** Has the player swim with their feet here. */
	void dive(ServerPlayer swimmer, double x, double y, double z) {
		TestPlayers.moveTo(swimmer, scene.start.add(x, y, z));
		swimmer.connection.resetPosition();
		swimmer.connection.tick();
		read(swimmer);
		helper.assertTrue(swimmer.isInWater(), "they should be in the water");
	}

	/** As {@link #rise}, for the player as a swimmer in the middle. */
	SwimmerAttack riseForSwimmer(HorrorConfig c) {
		swim(player, 0, 0);
		helper.assertTrue(KrakenDirector.rise(player, c), "the kraken should come");
		return grab();
	}

	/** As {@link #riseForSwimmer}, and lets time pass until it pulls, with a client that does as it is told. */
	SwimmerAttack pull(HorrorConfig c) {
		SwimmerAttack grab = riseForSwimmer(c);
		client = swimBy(player, Vec3.ZERO, true, 0);
		helper.assertTrue(passUntil(c.kraken().stirSeconds() + c.kraken().riseSeconds() + 1,
				() -> grab.state().phase() == Phase.GRIPPING), "it should pull");
		return grab;
	}

	SwimmerAttack grab() {
		helper.assertValueEqual(KrakenDirector.visits(level).size(), 1, "encounters");
		return (SwimmerAttack) KrakenDirector.visits(level).getFirst();
	}

	/* The kraken */

	KrakenAttack rise(HorrorConfig c) {
		helper.assertTrue(KrakenDirector.rise(player, c), "the kraken should come");
		return attack();
	}

	/** As {@link #rise}, and lets time pass until the tentacles start to rise. */
	KrakenAttack riseToTheSurface(HorrorConfig c) {
		KrakenAttack attack = rise(c);
		helper.assertTrue(passUntil(c.kraken().stirSeconds() + 1, () -> !tentacles().isEmpty()), "tentacles should rise");
		return attack;
	}

	/**
	 * Has the player look straight at the nearest part of the tentacle, or of the beak, and strike what the game finds
	 * there, as their client does, if their weapon is ready. False if that is not what they aim at.
	 */
	boolean aimAndStrike(ServerPlayer striker, Entity tentacle) {
		return aimAndStrike(striker, tentacle, striker.getAttackStrengthScale(0) >= 1);
	}

	/** As the other, but says itself whether they strike, however little their weapon is ready. */
	boolean aimAndStrike(ServerPlayer striker, Entity tentacle, boolean strikes) {
		AABB box = tentacle.getBoundingBox();
		Vec3 eye = striker.getEyePosition();
		Vec3 way = new Vec3(tentacle.getX(), Math.clamp(eye.y, box.minY, box.maxY), tentacle.getZ()).subtract(eye);
		if (tentacle instanceof KrakenShadowEntity && box.contains(eye)) {
			// In its mouth they can look anywhere but at a tentacle.
			way = tentacles().stream().map(other -> eye.subtract(other.position()).multiply(1, 0, 1)).findFirst().orElse(way);
		}
		striker.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		striker.setYHeadRot(striker.getYRot());
		striker.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		EntityHitResult hit = pick(striker);
		if (hit == null || hit.getEntity() != tentacle) {
			return false;
		}
		if (strikes) {
			striker.connection.handleAttack(new ServerboundAttackPacket(hit.getEntity().getId()));
		}
		return true;
	}

	/** What the game's client does in its LocalPlayer.pick, which is not there on a server. */
	private static @Nullable EntityHitResult pick(ServerPlayer striker) {
		double range = Math.max(striker.blockInteractionRange(), striker.entityInteractionRange());
		Vec3 from = striker.getEyePosition();
		HitResult block = striker.pick(range, 1, false);
		if (block.getType() != HitResult.Type.MISS) {
			range = block.getLocation().distanceTo(from);
		}
		Vec3 way = striker.getViewVector(1).scale(range);
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(striker, from, from.add(way),
				striker.getBoundingBox().expandTowards(way).inflate(1), EntitySelector.CAN_BE_PICKED, range * range);
		return hit != null && hit.getLocation().closerThan(from, striker.entityInteractionRange()) ? hit : null;
	}

	KrakenAttack attack() {
		helper.assertValueEqual(KrakenDirector.attacks(level).size(), 1, "encounters");
		return KrakenDirector.attacks(level).getFirst();
	}

	/** Whether no encounter goes on. The body may still lie there with its beak exposed. */
	boolean isOver() {
		return KrakenDirector.visits(level).stream().allMatch(KrakenExposed.class::isInstance);
	}

	/** Lets time pass until the kraken no longer lies there with its beak exposed. */
	void sitOut() {
		helper.assertTrue(passUntil(EldritchHorror.config().krakenFight().exposedSeconds() + 1,
				() -> KrakenDirector.visits(level).isEmpty()), "it should go away in the end");
	}

	/** That the encounter is over, and that within three seconds after that, and the time it lies there, nothing is left. */
	void assertNothingLeft(String when) {
		helper.assertTrue(isOver(), "it should be over " + when);
		sitOut();
		pass(3 * GauntScene.TICKS_PER_SECOND);
		helper.assertTrue(isOver(), "no other should begin " + when);
		helper.assertValueEqual(tentacles().size(), 0, "tentacles left " + when);
		helper.assertValueEqual(shadows().size(), 0, "shadows left " + when);
	}

	/** What this player's client was told of its boat, from first to last. */
	List<Float> factorsSentTo(ServerPlayer present) {
		return holds.getOrDefault(present.getUUID(), List.of()).stream().map(BoatHoldPayload::factor).toList();
	}

	/** What everyone is told of how this player died, or null if they have not. */
	@Nullable Component toldOfDeath(ServerPlayer present) {
		return deaths.get(present.getUUID());
	}

	/** What this player's client was told to play, from first to last. */
	List<SoundEvent> soundsSentTo(ServerPlayer present) {
		return sounds.getOrDefault(present.getUUID(), List.of());
	}

	/* Time */

	void tick() {
		ticks++;
		rowers.forEach(Rower::row);
		swimmers.forEach(Swimmer::swim);
		for (Entity entity : entities(Entity.class)) {
			if (!entity.isRemoved() && !entity.isPassenger() && !(entity instanceof ItemEntity)
					&& !(entity instanceof Player)) {
				level.tickNonPassenger(entity);
			}
		}
		if (krakenTicks) {
			KrakenDirector.tickAttacks(level);
		}
		WardingFloats.tick(level);
		for (ServerPlayer present : level.getServer().getPlayerList().getPlayers()) {
			if (holds.containsKey(present.getUUID()) || present.position().closerThan(scene.start, EVERYWHERE)) {
				present.connection.tick();
				read(present);
				KrakenDirector.tick(present);
			}
		}
	}

	void pass(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tick();
		}
	}

	/** Lets time pass until something is so. False if it is still not after this many seconds. */
	boolean passUntil(int seconds, BooleanSupplier condition) {
		for (int i = 0; i < seconds * GauntScene.TICKS_PER_SECOND; i++) {
			if (condition.getAsBoolean()) {
				return true;
			}
			tick();
		}
		return condition.getAsBoolean();
	}

	/** Reads all that was sent to this player's client, and answers as it would. */
	private void read(ServerPlayer present) {
		List<BoatHoldPayload> told = new ArrayList<>();
		List<Object> forRower = new ArrayList<>();
		List<Object> packets = TestPlayers.takePacketsSentTo(present, Object.class);
		Optional<Swimmer> swimmer = swimmers.stream().filter(one -> one.player == present).findFirst();
		swimmer.ifPresent(one -> one.receive(packets));
		for (Object packet : packets) {
			if (packet instanceof ClientboundPlayerPositionPacket teleport) {
				if (swimmer.isPresent()) {
					continue;
				}
				present.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.id(),
						present.getX(), present.getY(), present.getZ(), present.getYRot(), present.getXRot()));
			} else if (packet instanceof ClientboundMoveVehiclePacket) {
				forRower.add(packet);
			} else if (packet instanceof ClientboundCustomPayloadPacket custom
					&& custom.payload() instanceof BoatHoldPayload hold) {
				told.add(hold);
				forRower.add(hold);
			} else if (packet instanceof ClientboundPlayerCombatKillPacket death) {
				deaths.put(present.getUUID(), death.message());
			} else if (packet instanceof ClientboundSoundPacket sound) {
				sounds.computeIfAbsent(present.getUUID(), id -> new ArrayList<>()).add(sound.getSound().value());
			}
		}
		holds.computeIfAbsent(present.getUUID(), id -> new ArrayList<>()).addAll(told);
		rowers.stream().filter(rower -> rower.player == present).forEach(rower -> rower.receive(forRower));
	}

	Rower row(ServerPlayer rider, Vec3 step, boolean heedsTheServer, int latency) {
		Rower rower = new Rower(rider, step, heedsTheServer, latency);
		rowers.add(rower);
		return rower;
	}

	/** Has the client of the one at the oars, which was changed for it, jump this far and back again, a jump a tick. */
	void jumpToAndFro(ServerPlayer rider, Vec3 jump) {
		row(rider, jump, false, 0).turns = true;
	}

	void stop(Rower rower) {
		rowers.remove(rower);
	}

	void command(String command) {
		level.getServer().getCommands().performPrefixedCommand(
				level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
	}

	/** Has a client move its player this far a tick, or as the kraken does if it heeds what it is told. */
	Swimmer swimBy(ServerPlayer player, Vec3 step, boolean heedsTheServer, int latency) {
		Swimmer swimmer = new Swimmer(player, step, heedsTheServer, latency);
		swimmers.add(swimmer);
		return swimmer;
	}

	void stop(Swimmer swimmer) {
		swimmers.remove(swimmer);
	}

	/** The client of a player in the water. */
	final class Swimmer {
		final ServerPlayer player;
		Vec3 step;
		/** Whether each step goes the other way from the one before. */
		boolean turns;
		private final boolean heedsTheServer;
		/** After how many ticks it hears of what the server sent, and the server of what it does. */
		private final int latency;
		private final Deque<List<Object>> underWay = new ArrayDeque<>();
		private final Deque<List<Runnable>> answers = new ArrayDeque<>();
		private List<Runnable> now = new ArrayList<>();
		private Vec3 at;
		SwimmerHoldPayload hold = SwimmerHoldPayload.FREE;
		/** How often the server put the player back. */
		int corrections;

		private Swimmer(ServerPlayer player, Vec3 step, boolean heedsTheServer, int latency) {
			this.player = player;
			this.step = step;
			this.heedsTheServer = heedsTheServer;
			this.latency = latency;
			this.at = player.position();
		}

		private void receive(List<Object> packets) {
			underWay.add(packets);
			if (underWay.size() <= latency) {
				return;
			}
			for (Object packet : underWay.remove()) {
				if (packet instanceof ClientboundPlayerPositionPacket teleport) {
					corrections++;
					at = teleport.change().position();
					Vec3 there = at;
					now.add(() -> player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(
							teleport.id(), there.x, there.y, there.z, player.getYRot(), player.getXRot())));
				} else if (packet instanceof ClientboundCustomPayloadPacket custom
						&& custom.payload() instanceof SwimmerHoldPayload told) {
					hold = told;
				}
			}
		}

		/** As the game moves a player, whom blocks stop. */
		private Vec3 asFarAsThereIsRoom(Vec3 step) {
			return Entity.collideBoundingBox(player, step, player.getDimensions(player.getPose()).makeBoundingBox(at), level,
					List.of());
		}

		private void swim() {
			at = at.add(heedsTheServer && hold.holds() ? asFarAsThereIsRoom(hold.step(at)) : step);
			if (turns) {
				step = step.scale(-1);
			}
			Vec3 there = at;
			now.add(() -> player.connection.handleMovePlayer(
					new ServerboundMovePlayerPacket.Pos(there.x, there.y, there.z, false, false)));
			now.add(() -> player.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE));
			answers.add(now);
			now = new ArrayList<>();
			if (answers.size() > latency && player.isAlive() && !player.isRemoved()) {
				answers.remove().forEach(Runnable::run);
			}
		}
	}

	/** The client of a player at the oars, who rows steadily one way. */
	final class Rower {
		final ServerPlayer player;
		private Vec3 step;
		/** Whether the next step goes the other way. */
		private boolean turns;
		/** Whether it slows its boat as told. A modified one does not. */
		private final boolean heedsTheServer;
		/** After how many ticks it hears of what the server sent, and the server of where it is. */
		private final int latency;
		private final Deque<List<Object>> underWay = new ArrayDeque<>();
		private final Deque<Vec3> positions = new ArrayDeque<>();
		private Vec3 at;
		private float factor = 1;
		/** How often the server put its boat back. */
		int corrections;

		private Rower(ServerPlayer player, Vec3 step, boolean heedsTheServer, int latency) {
			this.player = player;
			this.step = step;
			this.heedsTheServer = heedsTheServer;
			this.latency = latency;
			this.at = player.getRootVehicle().position();
		}

		private void receive(List<Object> packets) {
			underWay.add(packets);
			if (underWay.size() <= latency) {
				return;
			}
			for (Object packet : underWay.remove()) {
				if (packet instanceof BoatHoldPayload hold) {
					factor = hold.factor();
				} else if (packet instanceof ClientboundMoveVehiclePacket move) {
					corrections++;
					at = move.movingTo().position();
				}
			}
		}

		private void row() {
			Entity boat = player.getVehicle();
			if (!(boat instanceof AbstractBoat)) {
				return;
			}
			at = at.add(step.scale(heedsTheServer ? factor : 1));
			if (turns) {
				step = step.scale(-1);
			}
			positions.add(at);
			if (positions.size() > latency) {
				player.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(
						PositionAndRotation.of(positions.remove(), boat.getYRot(), boat.getXRot()), false));
			}
		}
	}
}
