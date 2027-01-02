package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.WardingFloatRules;
import io.github.thecrayonlord.eldritchhorror.item.ModItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

/**
 * The warding floats that hang on boats. While there is one on a boat, the kraken does not come for anyone in it or
 * close by. It is used up by that, and by nothing else. What is left of it is saved with the boat.
 */
public final class WardingFloats {
	/** For how many ticks the float on a boat has kept someone safe. Absent if the boat has none. */
	private static final AttachmentType<Integer> USED = AttachmentRegistry.create(EldritchHorror.id("warding_float"),
			builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT));

	/** How brightly it shines, which is all that clients hear of it. Saved as well, or it would be dark at first. */
	private static final AttachmentType<Integer> SHINE = AttachmentRegistry.create(
			EldritchHorror.id("warding_float_shine"), builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT)
					.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));

	private WardingFloats() {
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(WardingFloats::tick);
		// Before the boat itself is asked, as it would take the player aboard.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
				entity instanceof AbstractBoat boat && !player.isSpectator()
						&& player.getItemInHand(hand).is(ModItems.WARDING_FLOAT)
								? use(player, boat, player.getItemInHand(hand)) : InteractionResult.PASS);
	}

	/** Hangs the float on the boat. One that is as good as new already is left alone, and so is this one then. */
	public static InteractionResult use(Player player, AbstractBoat boat, ItemStack stack) {
		if (boat.level() instanceof ServerLevel && boat.isAlive() && hang(boat)) {
			stack.consume(1, player);
			play(boat, SoundEvents.LEAD_TIED);
		}
		return InteractionResult.SUCCESS;
	}

	/** Hangs a new float on the boat, in the place of what is left of any other. False if it has a new one. */
	public static boolean hang(AbstractBoat boat) {
		if (boat.getAttachedOrElse(USED, -1) == 0) {
			return false;
		}
		setUsed(boat, 0, EldritchHorror.config());
		return true;
	}

	public static boolean hasOne(AbstractBoat boat) {
		return boat.hasAttached(USED);
	}

	/** For how many ticks the float on this boat has been of use. */
	public static int used(AbstractBoat boat) {
		return boat.getAttachedOrElse(USED, 0);
	}

	/** How brightly the float on this boat shines, from 1 to {@link WardingFloatRules#STEPS}, or 0 if there is none. */
	public static int shine(AbstractBoat boat) {
		return boat.getAttachedOrElse(SHINE, 0);
	}

	public static void setUsed(AbstractBoat boat, int ticks, HorrorConfig c) {
		if (WardingFloatRules.isSpent(ticks, c)) {
			boat.removeAttached(USED);
			boat.removeAttached(SHINE);
			play(boat, SoundEvents.CANDLE_EXTINGUISH);
			return;
		}
		boat.setAttached(USED, ticks);
		int shine = WardingFloatRules.shine(ticks, c);
		if (shine(boat) != shine) {
			boat.setAttached(SHINE, shine);
		}
	}

	private static void play(AbstractBoat boat, SoundEvent sound) {
		boat.level().playSound(null, boat.getX(), boat.getY(), boat.getZ(), sound, SoundSource.NEUTRAL, 0.6F, 0.8F);
	}

	/** To be called as a boat is broken that drops itself as an item. One that was never of use goes with it. */
	public static void onBroken(ServerLevel level, VehicleEntity vehicle) {
		if (vehicle instanceof AbstractBoat boat && hasOne(boat) && used(boat) == 0
				&& level.getGameRules().get(GameRules.ENTITY_DROPS)) {
			boat.spawnAtLocation(level, ModItems.WARDING_FLOAT);
		}
	}

	/* What it does */

	/** Whether a float keeps the kraken away from this player. */
	public static boolean isGuarded(ServerPlayer p, HorrorConfig c) {
		return !guarding(p, c).isEmpty();
	}

	/** The boats with a float that this player is in, or near to, in the water or in another boat. */
	private static List<AbstractBoat> guarding(ServerPlayer p, HorrorConfig c) {
		if (!(p.getVehicle() instanceof AbstractBoat) && !KrakenDirector.isInWater(p)) {
			return List.of();
		}
		double radius = c.wardingFloat().radius();
		return p.level().getEntitiesOfClass(AbstractBoat.class, AABB.ofSize(p.position(), 2 * radius + 4, 2 * radius + 4,
				2 * radius + 4), boat -> boat.isAlive() && hasOne(boat)
						&& (p.getVehicle() == boat || boat.position().closerThan(p.position(), radius)));
	}

	/** Uses up the floats that keep somebody safe in this dimension. To be called every tick. */
	public static void tick(ServerLevel level) {
		tick(level, EldritchHorror.config());
	}

	public static void tick(ServerLevel level, HorrorConfig c) {
		if (!level.tickRateManager().runsNormally()) {
			return;
		}
		Set<AbstractBoat> inUse = new HashSet<>();
		for (ServerPlayer p : level.players()) {
			// Those for whom none would come just now need no float, and do not wear it out.
			if (p.isAlive() && !p.isCreative() && !p.isSpectator() && !KrakenDirector.isSpared(p)) {
				inUse.addAll(guarding(p, c));
			}
		}
		inUse.stream().filter(boat -> KrakenDirector.isOnItsWaters(boat, c))
				.forEach(boat -> setUsed(boat, used(boat) + 1, c));
	}
}
