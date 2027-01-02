package io.github.thecrayonlord.eldritchhorror.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenKill;
import io.github.thecrayonlord.eldritchhorror.core.StageRules;
import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.Omens;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /eldritch}: lets operators see and change what the mod remembers about a player.
 * Replies go only to whoever ran the command, and are not passed on to other operators.
 */
public final class EldritchCommand {
	private static final int TICKS_PER_SECOND = 20;
	private static final String PLAYER = "player";
	private static final String VALUE = "value";
	private static final String KEY = "commands." + EldritchHorror.MOD_ID + ".";

	private EldritchCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(tree()));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> tree() {
		HorrorConfig config = EldritchHorror.config();
		return Commands.literal("eldritch")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("status")
						.executes(c -> status(c.getSource(), c.getSource().getPlayerOrException()))
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> status(c.getSource(), player(c)))))
				.then(Commands.literal("count").then(Commands.literal("set")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								// The upper bound keeps out numbers so long that they read as infinity.
								.then(Commands.argument(VALUE, DoubleArgument.doubleArg(0, Double.MAX_VALUE))
										.executes(c -> setCount(c.getSource(), player(c),
												DoubleArgument.getDouble(c, VALUE)))))))
				.then(Commands.literal("stage").then(Commands.literal("set")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.then(Commands.argument(VALUE, IntegerArgument.integer(1, config.lastStage()))
										.executes(c -> setStage(c.getSource(), player(c),
												IntegerArgument.getInteger(c, VALUE)))))))
				.then(Commands.literal("sanity").then(Commands.literal("set")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.then(Commands.argument(VALUE, DoubleArgument.doubleArg(0, config.sanity().sanityMax()))
										.executes(c -> setSanity(c.getSource(), player(c),
												DoubleArgument.getDouble(c, VALUE)))))))
				.then(Commands.literal("omen")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> omen(c.getSource(), player(c)))))
				.then(screecher())
				.then(stranger())
				.then(gaunt())
				.then(deepOne(config))
				.then(kraken());
	}

	private static LiteralArgumentBuilder<CommandSourceStack> screecher() {
		return Commands.literal("screecher")
				.then(Commands.literal("summon")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> summonScreecher(c.getSource(), player(c)))))
				.then(Commands.literal("visit")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> startScreecherVisit(c.getSource(), player(c)))))
				.then(Commands.literal("dismiss")
						.executes(c -> dismissScreecher(c.getSource())));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> stranger() {
		return Commands.literal("stranger")
				.then(Commands.literal("appear")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> showStranger(c.getSource(), player(c)))))
				.then(Commands.literal("window")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> showStrangerAtWindow(c.getSource(), player(c)))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> gaunt() {
		return Commands.literal("gaunt")
				.then(Commands.literal("summon")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> summonGaunt(c.getSource(), player(c)))));
	}

	private static int summonGaunt(CommandSourceStack source, ServerPlayer p) {
		return GauntDirector.summon(p) != null
				? reply(source, Component.translatable(KEY + "gaunt.summoned", p.getDisplayName()))
				: fail(source, Component.translatable(KEY + "gaunt.not_now", p.getDisplayName()));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> deepOne(HorrorConfig config) {
		return Commands.literal("deepone")
				.then(Commands.literal("raid")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> raid(c.getSource(), player(c)))))
				.then(Commands.literal("grudge")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.then(Commands.argument(VALUE, IntegerArgument.integer(0, config.deepOne().grudgeMax()))
										.executes(c -> setGrudge(c.getSource(), player(c),
												IntegerArgument.getInteger(c, VALUE))))));
	}

	private static int raid(CommandSourceStack source, ServerPlayer p) {
		if (!DeepOneDirector.canCome(p)) {
			return fail(source, Component.translatable(KEY + "deepone.not_now", p.getDisplayName()));
		}
		int came = DeepOneDirector.raid(p);
		return came > 0
				? reply(source, Component.translatable(KEY + "deepone.raid", came, p.getDisplayName()))
				: fail(source, Component.translatable(KEY + "deepone.no_shore", p.getDisplayName()));
	}

	private static int setGrudge(CommandSourceStack source, ServerPlayer p, int grudge) {
		DeepOneDirector.setGrudge(p, grudge);
		return reply(source, Component.translatable(KEY + "deepone.grudge", p.getDisplayName(), grudge));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> kraken() {
		return Commands.literal("kraken")
				.then(Commands.literal("rise")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> raiseKraken(c.getSource(), player(c)))))
				.then(Commands.literal("end")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> endKraken(c.getSource(), player(c)))))
				.then(Commands.literal("health")
						.then(Commands.argument(PLAYER, EntityArgument.player())
								.executes(c -> krakenHealth(c.getSource(), player(c)))));
	}

	private static int raiseKraken(CommandSourceStack source, ServerPlayer p) {
		if (KrakenDirector.rise(p)) {
			return reply(source, Component.translatable(KEY + "kraken.rise", p.getDisplayName()));
		}
		String reason = !KrakenDirector.isOnItsWaters(p) ? "no_deep_water"
				: WardingFloats.isGuarded(p, EldritchHorror.config()) ? "warded" : "not_now";
		return fail(source, Component.translatable(KEY + "kraken." + reason, p.getDisplayName()));
	}

	private static int krakenHealth(CommandSourceStack source, ServerPlayer p) {
		return KrakenDirector.health(p)
				.map(health -> reply(source, Component.translatable(KEY + "kraken.health", p.getDisplayName(),
						health.left(), health.full())))
				.orElseGet(() -> fail(source, Component.translatable(KEY + "kraken.none", p.getDisplayName())));
	}

	private static int endKraken(CommandSourceStack source, ServerPlayer p) {
		return KrakenDirector.end(p)
				? reply(source, Component.translatable(KEY + "kraken.end"))
				: fail(source, Component.translatable(KEY + "kraken.none", p.getDisplayName()));
	}

	private static int showStranger(CommandSourceStack source, ServerPlayer p) {
		return strangerReply(source, p, StrangerDirector.appear(p), "watching", "no_cover");
	}

	private static int showStrangerAtWindow(CommandSourceStack source, ServerPlayer p) {
		return strangerReply(source, p, StrangerDirector.appearAtWindow(p), "at_window", "no_window");
	}

	private static int strangerReply(CommandSourceStack source, ServerPlayer p, boolean appeared, String success,
			String noPlace) {
		if (appeared) {
			return reply(source, Component.translatable(KEY + "stranger." + success, p.getDisplayName()));
		}
		String reason = StrangerDirector.hasSighting(p) ? "already_watching"
				: StrangerDirector.canCome(p) ? noPlace : "not_now";
		return fail(source, Component.translatable(KEY + "stranger." + reason, p.getDisplayName()));
	}

	private static int summonScreecher(CommandSourceStack source, ServerPlayer p) {
		return screecherReply(source, p, ScreecherDirector.summon(source.getServer(), p), "summoned");
	}

	private static int startScreecherVisit(CommandSourceStack source, ServerPlayer p) {
		return screecherReply(source, p, ScreecherDirector.startVisit(source.getServer(), p), "visit");
	}

	private static int dismissScreecher(CommandSourceStack source) {
		return ScreecherDirector.dismiss(source.getServer())
				? reply(source, Component.translatable(KEY + "screecher.dismissed"))
				: fail(source, Component.translatable(KEY + "screecher.no_visit"));
	}

	private static int screecherReply(CommandSourceStack source, ServerPlayer p, ScreecherDirector.Start start,
			String success) {
		if (start == ScreecherDirector.Start.STARTED) {
			return reply(source, Component.translatable(KEY + "screecher." + success, p.getDisplayName()));
		}
		return fail(source, Component.translatable(KEY + "screecher." + start.name().toLowerCase(Locale.ROOT),
				p.getDisplayName()));
	}

	private static ServerPlayer player(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		return EntityArgument.getPlayer(context, PLAYER);
	}

	private static int status(CommandSourceStack source, ServerPlayer p) {
		PlayerHorror state = PlayerHorror.get(p);
		reply(source, Component.translatable(KEY + "status", p.getDisplayName(), number(state.nightCount()),
				state.stage(), Component.translatable(state.omenPending() ? "gui.yes" : "gui.no"),
				number(state.sanity())));
		reply(source, Component.translatable(KEY + "status.stranger", p.getDisplayName(),
				Math.ceilDiv(StrangerDirector.ticksUntilNext(p), TICKS_PER_SECOND)));
		reply(source, Component.translatable(KEY + "status.gaunt", p.getDisplayName(),
				Math.ceilDiv(GauntDirector.ticksUntilNext(p), TICKS_PER_SECOND)));
		reply(source, Component.translatable(KEY + "status.deepone", p.getDisplayName(),
				DeepOneDirector.grudge(p), Math.ceilDiv(DeepOneDirector.ticksUntilNext(p), TICKS_PER_SECOND)));
		KrakenDirector.Health next = KrakenDirector.healthOfNext(p);
		reply(source, Component.translatable(KEY + "status.kraken", p.getDisplayName(),
				Math.ceilDiv(KrakenDirector.ticksUntilNext(p), TICKS_PER_SECOND),
				Math.ceilDiv(KrakenDirector.ticksUntilTaken(p), TICKS_PER_SECOND),
				Math.ceilDiv(KrakenDirector.graceLeft(p), TICKS_PER_SECOND),
				KrakenKill.quietDays(KrakenDirector.quietLeft(p)), next.left(), next.full()));
		Adaptations adaptations = WorldHorror.get(source.getServer()).adaptations().limited(EldritchHorror.config());
		return reply(source, Component.translatable(KEY + "status.screecher", adaptations.returns(),
				resisted(adaptations)));
	}

	private static Component resisted(Adaptations a) {
		if (a.resisted().isEmpty()) {
			return Component.translatable(KEY + "status.screecher.nothing");
		}
		return Component.translatable(KEY + "status.screecher.oldest_first", ComponentUtils.formatList(a.resisted(),
				kind -> Component.translatable(KEY + "status.screecher." + kind.name().toLowerCase(Locale.ROOT))));
	}

	/** Also drops any pending omen, which would otherwise move them up a stage at the next dusk. */
	private static int setCount(CommandSourceStack source, ServerPlayer p, double count) {
		PlayerHorror state = PlayerHorror.get(p);
		PlayerHorror.set(p, state.withNightCount(count)
				.withAdvance(new StageRules.Advance(state.stage(), false)));
		return reply(source, Component.translatable(KEY + "count.set", p.getDisplayName(), number(count)));
	}

	private static int setStage(CommandSourceStack source, ServerPlayer p, int stage) {
		PlayerHorror.set(p, PlayerHorror.get(p).withAdvance(new StageRules.Advance(stage, false)));
		return reply(source, Component.translatable(KEY + "stage.set", p.getDisplayName(), stage));
	}

	private static int setSanity(CommandSourceStack source, ServerPlayer p, double sanity) {
		PlayerHorror.set(p, PlayerHorror.get(p).withSanity(sanity));
		return reply(source, Component.translatable(KEY + "sanity.set", p.getDisplayName(), number(sanity)));
	}

	/**
	 * Gives the player tonight the omen of their next stage. Only at night: an omen raised by day
	 * would not be seen, yet the stage would still follow at dusk.
	 */
	private static int omen(CommandSourceStack source, ServerPlayer p) {
		if (!NightTracker.isNight(p.level())) {
			return fail(source, Component.translatable(KEY + "omen.day"));
		}
		// A dusk they have not had yet would take the omen below as already seen.
		NightTracker.tick(p);
		NightTracker.forgoDusk(p);
		PlayerHorror state = PlayerHorror.get(p);
		if (state.stage() >= EldritchHorror.config().lastStage()) {
			return fail(source, Component.translatable(KEY + "omen.last_stage", p.getDisplayName()));
		}
		PlayerHorror.set(p, state.withAdvance(new StageRules.Advance(state.stage(), true)));
		Omens.begin(p, state.stage() + 1);
		return reply(source, Component.translatable(KEY + "omen.begun", p.getDisplayName(), state.stage() + 1));
	}

	private static String number(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}

	private static int reply(CommandSourceStack source, Component message) {
		source.sendSuccess(() -> message, false);
		return 1;
	}

	private static int fail(CommandSourceStack source, Component message) {
		source.sendFailure(message);
		return 0;
	}
}
