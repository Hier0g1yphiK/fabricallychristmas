package com.fabricallychristmas.command;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.advent.AdventCalendar;
import com.fabricallychristmas.data.ChristmasState;
import com.fabricallychristmas.santa.Santa;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * /advent                         - open the calendar (everyone)
 * /advent reset &lt;player&gt; [day]     - let a player open windows again (op)
 * /santa place                    - put a Santa where you stand (op)
 * /santa remove [radius]          - remove the nearest Santa (op)
 * /santa reset &lt;player&gt;           - clear a player's Santa cooldown (op)
 * /christmas reload               - reload config/fabricallychristmas.json (op)
 */
public final class ChristmasCommands {
	private ChristmasCommands() {
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(literal("advent")
				.executes(ctx -> {
					AdventCalendar.open(ctx.getSource().getPlayerOrThrow());
					return 1;
				})
				.then(literal("reset").requires(s -> s.hasPermissionLevel(2))
						.then(argument("player", EntityArgumentType.player())
								.executes(ctx -> resetAdvent(ctx, null))
								.then(argument("day", IntegerArgumentType.integer(1, 31))
										.executes(ctx -> resetAdvent(ctx, IntegerArgumentType.getInteger(ctx, "day")))))));

		dispatcher.register(literal("santa").requires(s -> s.hasPermissionLevel(2))
				.then(literal("place").executes(ChristmasCommands::placeSanta))
				.then(literal("remove")
						.executes(ctx -> removeSanta(ctx, 5))
						.then(argument("radius", DoubleArgumentType.doubleArg(0.5, 64))
								.executes(ctx -> removeSanta(ctx, DoubleArgumentType.getDouble(ctx, "radius")))))
				.then(literal("reset")
						.then(argument("player", EntityArgumentType.player())
								.executes(ChristmasCommands::resetSanta))));

		dispatcher.register(literal("christmas").requires(s -> s.hasPermissionLevel(2))
				.then(literal("reload").executes(ctx -> {
					FabricallyChristmas.reloadConfig();
					ctx.getSource().sendFeedback(() -> Text.literal("§aFabrically Christmas config reloaded."), true);
					return 1;
				})));
	}

	private static int resetAdvent(CommandContext<ServerCommandSource> ctx, Integer day) throws CommandSyntaxException {
		ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
		ChristmasState.get(ctx.getSource().getServer())
				.resetAdvent(target.getUuid(), day == null ? null : AdventCalendar.windowKey(day));
		String what = day == null ? "all advent windows" : "advent day " + day;
		ctx.getSource().sendFeedback(() -> Text.literal("Reset " + what + " for " + target.getGameProfile().getName()), true);
		return 1;
	}

	private static int placeSanta(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
		try {
			Santa.place(player);
		} catch (Exception e) {
			FabricallyChristmas.LOGGER.error("Failed to place Santa", e);
			ctx.getSource().sendError(Text.literal("Couldn't place Santa: " + e.getMessage() + " (check santa.entityNbt in the config)"));
			return 0;
		}
		ctx.getSource().sendFeedback(() -> Text.literal("§aHo ho ho! Santa has arrived."), true);
		return 1;
	}

	private static int removeSanta(CommandContext<ServerCommandSource> ctx, double radius) throws CommandSyntaxException {
		ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
		if (Santa.removeNearest(player, radius)) {
			ctx.getSource().sendFeedback(() -> Text.literal("Santa has gone back to the North Pole."), true);
			return 1;
		}
		ctx.getSource().sendError(Text.literal("No Santa within " + radius + " blocks."));
		return 0;
	}

	private static int resetSanta(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
		ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
		ChristmasState.get(ctx.getSource().getServer()).resetSanta(target.getUuid());
		ctx.getSource().sendFeedback(() -> Text.literal("Reset Santa cooldown for " + target.getGameProfile().getName()), true);
		return 1;
	}
}
