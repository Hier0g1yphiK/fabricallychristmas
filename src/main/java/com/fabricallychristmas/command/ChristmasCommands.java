package com.fabricallychristmas.command;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.advent.AdventCalendar;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.data.ChristmasState;
import com.fabricallychristmas.hunt.PresentHunt;
import com.fabricallychristmas.santa.Santa;
import com.fabricallychristmas.wrap.WrappedPresents;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.GameProfileArgumentType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.UserCache;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * /advent - open the calendar (everyone) /advent reset &lt;player&gt; [day] - let a player open
 * windows again (op) /santa place - put a Santa where you stand (op) /santa remove [radius] -
 * remove the nearest Santa (op) /santa reset &lt;player&gt; - clear a player's Santa cooldown (op)
 * /christmas reload - reload config/fabricallychristmas.json (op) /presents - your present hunt
 * progress (everyone) /presents top - present hunt leaderboard (everyone) /presents place - place a
 * new hidden present where you're looking (op) /presents add | remove - turn the block you're
 * looking at into a present, or back (op) /presents list - every hidden present and where it is
 * (op) /presents reset &lt;player&gt; - clear a player's hunt progress (op) /wrap &lt;player&gt;
 * [message] - gift-wrap the item in your hand for someone (everyone)
 */
public final class ChristmasCommands {
  private ChristmasCommands() {}

  public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
    dispatcher.register(
        literal("advent")
            .executes(
                ctx -> {
                  AdventCalendar.open(ctx.getSource().getPlayerOrThrow());
                  return 1;
                })
            .then(
                literal("reset")
                    .requires(s -> s.hasPermissionLevel(2))
                    .then(
                        argument("player", EntityArgumentType.player())
                            .executes(ctx -> resetAdvent(ctx, null))
                            .then(
                                argument("day", IntegerArgumentType.integer(1, 31))
                                    .executes(
                                        ctx ->
                                            resetAdvent(
                                                ctx,
                                                IntegerArgumentType.getInteger(ctx, "day")))))));

    dispatcher.register(
        literal("santa")
            .requires(s -> s.hasPermissionLevel(2))
            .then(literal("place").executes(ChristmasCommands::placeSanta))
            .then(
                literal("remove")
                    .executes(ctx -> removeSanta(ctx, 5))
                    .then(
                        argument("radius", DoubleArgumentType.doubleArg(0.5, 64))
                            .executes(
                                ctx ->
                                    removeSanta(ctx, DoubleArgumentType.getDouble(ctx, "radius")))))
            .then(
                literal("reset")
                    .then(
                        argument("player", EntityArgumentType.player())
                            .executes(ChristmasCommands::resetSanta))));

    dispatcher.register(
        literal("presents")
            .executes(ChristmasCommands::huntProgress)
            .then(literal("top").executes(ChristmasCommands::huntTop))
            .then(
                literal("place")
                    .requires(s -> s.hasPermissionLevel(2))
                    .executes(ChristmasCommands::huntPlace))
            .then(
                literal("add")
                    .requires(s -> s.hasPermissionLevel(2))
                    .executes(ctx -> huntAddRemove(ctx, true)))
            .then(
                literal("remove")
                    .requires(s -> s.hasPermissionLevel(2))
                    .executes(ctx -> huntAddRemove(ctx, false)))
            .then(
                literal("list")
                    .requires(s -> s.hasPermissionLevel(2))
                    .executes(ChristmasCommands::huntList))
            .then(
                literal("reset")
                    .requires(s -> s.hasPermissionLevel(2))
                    .then(
                        argument("player", EntityArgumentType.player())
                            .executes(ChristmasCommands::huntReset))));

    dispatcher.register(
        literal("wrap")
            .then(
                argument("player", GameProfileArgumentType.gameProfile())
                    .executes(ctx -> wrap(ctx, ""))
                    .then(
                        argument("message", StringArgumentType.greedyString())
                            .executes(
                                ctx -> wrap(ctx, StringArgumentType.getString(ctx, "message"))))));

    dispatcher.register(
        literal("christmas")
            .requires(s -> s.hasPermissionLevel(2))
            .then(
                literal("reload")
                    .executes(
                        ctx -> {
                          FabricallyChristmas.reloadConfig();
                          ctx.getSource()
                              .sendFeedback(
                                  () -> Text.literal("§aFabrically Christmas config reloaded."),
                                  true);
                          return 1;
                        })));
  }

  private static int resetAdvent(CommandContext<ServerCommandSource> ctx, Integer day)
      throws CommandSyntaxException {
    ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
    ChristmasState.get(ctx.getSource().getServer())
        .resetAdvent(target.getUuid(), day == null ? null : AdventCalendar.windowKey(day));
    String what = day == null ? "all advent windows" : "advent day " + day;
    ctx.getSource()
        .sendFeedback(
            () -> Text.literal("Reset " + what + " for " + target.getGameProfile().getName()),
            true);
    return 1;
  }

  private static int placeSanta(CommandContext<ServerCommandSource> ctx)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    try {
      Santa.place(player);
    } catch (Exception e) {
      FabricallyChristmas.LOGGER.error("Failed to place Santa", e);
      ctx.getSource()
          .sendError(
              Text.literal(
                  "Couldn't place Santa: "
                      + e.getMessage()
                      + " (check santa.entityNbt in the config)"));
      return 0;
    }
    ctx.getSource().sendFeedback(() -> Text.literal("§aHo ho ho! Santa has arrived."), true);
    return 1;
  }

  private static int removeSanta(CommandContext<ServerCommandSource> ctx, double radius)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    if (Santa.removeNearest(player, radius)) {
      ctx.getSource()
          .sendFeedback(() -> Text.literal("Santa has gone back to the North Pole."), true);
      return 1;
    }
    ctx.getSource().sendError(Text.literal("No Santa within " + radius + " blocks."));
    return 0;
  }

  private static int resetSanta(CommandContext<ServerCommandSource> ctx)
      throws CommandSyntaxException {
    ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
    ChristmasState.get(ctx.getSource().getServer()).resetSanta(target.getUuid());
    ctx.getSource()
        .sendFeedback(
            () -> Text.literal("Reset Santa cooldown for " + target.getGameProfile().getName()),
            true);
    return 1;
  }

  // ---------------------------------------------------------------- present hunt

  private static int huntProgress(CommandContext<ServerCommandSource> ctx)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    ChristmasState state = ChristmasState.get(ctx.getSource().getServer());
    int total = state.getHuntPresents().size();
    if (total == 0) {
      ctx.getSource()
          .sendFeedback(
              () -> Text.literal("No presents have been hidden yet.").formatted(Formatting.GRAY),
              false);
      return 0;
    }
    int found = state.foundCount(player.getUuid());
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal("\u2744 You've found " + found + " of " + total + " hidden presents.")
                    .formatted(found >= total ? Formatting.GOLD : Formatting.GREEN),
            false);
    return found;
  }

  private static int huntTop(CommandContext<ServerCommandSource> ctx) {
    ChristmasState state = ChristmasState.get(ctx.getSource().getServer());
    int total = state.getHuntPresents().size();
    List<Map.Entry<UUID, Integer>> top =
        state.huntScores().entrySet().stream()
            .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
            .limit(10)
            .toList();
    if (top.isEmpty()) {
      ctx.getSource()
          .sendFeedback(
              () -> Text.literal("Nobody has found a present yet.").formatted(Formatting.GRAY),
              false);
      return 0;
    }
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal("\u2744 Present hunt leaderboard (" + total + " hidden)")
                    .formatted(Formatting.GOLD),
            false);
    int rank = 1;
    for (Map.Entry<UUID, Integer> entry : top) {
      String name = nameOf(ctx.getSource().getServer(), entry.getKey());
      int place = rank++;
      ctx.getSource()
          .sendFeedback(
              () -> Text.literal(" " + place + ". " + name + " - " + entry.getValue()), false);
    }
    return top.size();
  }

  private static String nameOf(MinecraftServer server, UUID uuid) {
    ServerPlayerEntity online = server.getPlayerManager().getPlayer(uuid);
    if (online != null) return online.getGameProfile().getName();
    UserCache cache = server.getUserCache();
    return cache == null
        ? uuid.toString()
        : cache.getByUuid(uuid).map(GameProfile::getName).orElse(uuid.toString());
  }

  private static BlockHitResult lookedAtBlock(ServerPlayerEntity player) {
    HitResult hit = player.raycast(6.0, 0f, false);
    return hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
        ? blockHit
        : null;
  }

  private static int huntPlace(CommandContext<ServerCommandSource> ctx)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    BlockHitResult hit = lookedAtBlock(player);
    if (hit == null) {
      ctx.getSource()
          .sendError(Text.literal("Look at a block within 6 blocks to place a present on it."));
      return 0;
    }
    BlockPos pos = hit.getBlockPos().offset(hit.getSide());
    if (!player.getServerWorld().getBlockState(pos).isReplaceable()) {
      ctx.getSource().sendError(Text.literal("There's no room for a present there."));
      return 0;
    }
    if (!PresentHunt.place(player.getServerWorld(), pos, player.getYaw())) {
      ctx.getSource().sendError(Text.literal("Couldn't place a present there."));
      return 0;
    }
    int total = ChristmasState.get(ctx.getSource().getServer()).getHuntPresents().size();
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal(
                        "Hid a present at " + pos.toShortString() + " (" + total + " in total).")
                    .formatted(Formatting.GREEN),
            true);
    return 1;
  }

  private static int huntAddRemove(CommandContext<ServerCommandSource> ctx, boolean add)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    BlockHitResult hit = lookedAtBlock(player);
    if (hit == null) {
      ctx.getSource().sendError(Text.literal("Look at a block within 6 blocks."));
      return 0;
    }
    BlockPos pos = hit.getBlockPos();
    boolean changed =
        add
            ? PresentHunt.add(player.getServerWorld(), pos)
            : PresentHunt.remove(player.getServerWorld(), pos);
    if (!changed) {
      ctx.getSource()
          .sendError(
              Text.literal(
                  add ? "That block is already a present." : "That block isn't a present."));
      return 0;
    }
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal(
                        (add
                                ? "That block is now a hidden present: "
                                : "That block is no longer a present: ")
                            + pos.toShortString())
                    .formatted(Formatting.GREEN),
            true);
    return 1;
  }

  private static int huntList(CommandContext<ServerCommandSource> ctx) {
    Set<String> presents = ChristmasState.get(ctx.getSource().getServer()).getHuntPresents();
    ctx.getSource()
        .sendFeedback(
            () -> Text.literal(presents.size() + " hidden presents:").formatted(Formatting.GOLD),
            false);
    for (String key : presents) {
      ctx.getSource().sendFeedback(() -> Text.literal(" - " + key), false);
    }
    return presents.size();
  }

  private static int huntReset(CommandContext<ServerCommandSource> ctx)
      throws CommandSyntaxException {
    ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
    ChristmasState.get(ctx.getSource().getServer()).resetHunt(target.getUuid());
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal(
                    "Reset present hunt progress for " + target.getGameProfile().getName()),
            true);
    return 1;
  }

  // ---------------------------------------------------------------- wrapping

  private static int wrap(CommandContext<ServerCommandSource> ctx, String message)
      throws CommandSyntaxException {
    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
    ChristmasConfig config = FabricallyChristmas.config();
    if (!config.wrap.enabled) {
      ctx.getSource().sendError(Text.literal("Gift wrapping is turned off."));
      return 0;
    }
    Collection<GameProfile> profiles = GameProfileArgumentType.getProfileArgument(ctx, "player");
    if (profiles.size() != 1) {
      ctx.getSource().sendError(Text.literal("Pick exactly one player to give the present to."));
      return 0;
    }
    GameProfile to = profiles.iterator().next();
    ItemStack held = player.getMainHandStack();
    if (held.isEmpty()) {
      ctx.getSource().sendError(Text.literal("Hold the item you want to wrap in your main hand."));
      return 0;
    }
    if (WrappedPresents.isPresent(held)) {
      ctx.getSource().sendError(Text.literal("That's already wrapped!"));
      return 0;
    }
    if (message.length() > config.wrap.maxMessageLength) {
      ctx.getSource()
          .sendError(
              Text.literal(
                  "Your message is too long (max "
                      + config.wrap.maxMessageLength
                      + " characters)."));
      return 0;
    }
    ItemStack present =
        WrappedPresents.wrap(held, player.getGameProfile(), to, message, config.today());
    player.setStackInHand(Hand.MAIN_HAND, present);
    player.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1.0f, 1.4f);
    ctx.getSource()
        .sendFeedback(
            () ->
                Text.literal(
                        "\u2744 Wrapped a present for "
                            + to.getName()
                            + ". Give it to them however you like!")
                    .formatted(Formatting.GREEN),
            false);
    return 1;
  }
}
