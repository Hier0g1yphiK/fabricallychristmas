package com.fabricallychristmas.advent;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.advent.AdventRules.WindowState;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.config.GiftEntry;
import com.fabricallychristmas.data.ChristmasState;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Date rules for the advent calendar and the action of opening a window. */
public final class AdventCalendar {
  private AdventCalendar() {}

  public static void open(ServerPlayerEntity player) {
    ChristmasConfig config = FabricallyChristmas.config();
    if (!config.advent.enabled) {
      player.sendMessage(
          Text.literal("The advent calendar is currently disabled.").formatted(Formatting.RED));
      return;
    }
    Text title = Gifts.color(config.advent.title + " &8" + config.today().getYear());
    player.openHandledScreen(
        new SimpleNamedScreenHandlerFactory(
            (syncId, inv, p) -> new AdventScreenHandler(syncId, inv, player), title));
  }

  public static LocalDate dateOf(int day) {
    ChristmasConfig config = FabricallyChristmas.config();
    return AdventRules.dateOf(config.today().getYear(), config.advent.month, day);
  }

  /** Key stored in the save data, so the calendar is fresh again next year. */
  public static String windowKey(int day) {
    ChristmasConfig config = FabricallyChristmas.config();
    return config.today().getYear() + "-" + config.advent.month + "-" + day;
  }

  public static WindowState stateOf(ServerPlayerEntity player, int day) {
    ChristmasConfig config = FabricallyChristmas.config();
    boolean opened =
        ChristmasState.get(player.getServer()).hasOpened(player.getUuid(), windowKey(day));
    return AdventRules.stateOf(dateOf(day), config.today(), opened, config.advent.allowLateOpening);
  }

  public static long daysUntil(int day) {
    LocalDate date = dateOf(day);
    return date == null ? 0 : ChronoUnit.DAYS.between(FabricallyChristmas.config().today(), date);
  }

  public static List<GiftEntry> giftsFor(int day) {
    List<GiftEntry> gifts = FabricallyChristmas.config().advent.gifts.get(String.valueOf(day));
    return gifts == null ? List.of() : gifts;
  }

  /** Tries to open a window. Returns true if a gift was given. */
  public static boolean claim(ServerPlayerEntity player, int day) {
    WindowState state = stateOf(player, day);
    switch (state) {
      case OPENED -> {
        player.sendMessage(
            Text.literal("You've already opened day " + day + "!").formatted(Formatting.YELLOW),
            true);
        return false;
      }
      case LOCKED -> {
        long days = daysUntil(day);
        player.sendMessage(
            Text.literal(
                    "No peeking! Day "
                        + day
                        + " opens in "
                        + days
                        + (days == 1 ? " day." : " days."))
                .formatted(Formatting.RED),
            true);
        player.playSound(SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.PLAYERS, 0.6f, 1.0f);
        return false;
      }
      case MISSED -> {
        player.sendMessage(
            Text.literal("Day " + day + " has passed.").formatted(Formatting.GRAY), true);
        return false;
      }
      default -> {}
    }

    // Mark first so a fast double-click can never give the gift twice.
    ChristmasState.get(player.getServer()).markOpened(player.getUuid(), windowKey(day));
    List<GiftEntry> gifts = giftsFor(day);
    if (gifts.isEmpty()) {
      FabricallyChristmas.LOGGER.warn("Advent day {} has no gifts configured", day);
    }
    Text received = Gifts.give(player, gifts);
    player.sendMessage(
        Text.literal("❄ Day " + day + ": ").formatted(Formatting.GREEN).append(received), false);
    player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.7f, 1.4f);
    player.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.2f);
    return true;
  }
}
