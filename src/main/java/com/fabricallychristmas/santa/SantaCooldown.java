package com.fabricallychristmas.santa;

import com.fabricallychristmas.config.ChristmasConfig.CooldownMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Pure cooldown maths for Santa. No Minecraft classes, so it is easy to unit test. */
public final class SantaCooldown {
  private SantaCooldown() {}

  /**
   * Works out whether a player is still waiting for their next Santa gift.
   *
   * @param lastGiftMillis when the player last got a gift, or null if never
   * @param nowMillis the current time
   * @return null if the player may get a gift now, otherwise a description such as "tomorrow" or
   *     "in 5 minutes"
   */
  public static String remaining(
      CooldownMode mode, int cooldownMinutes, Long lastGiftMillis, long nowMillis, ZoneId zone) {
    if (lastGiftMillis == null) return null;
    LocalDate lastDate = Instant.ofEpochMilli(lastGiftMillis).atZone(zone).toLocalDate();
    LocalDate today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate();
    switch (mode) {
      case ONCE_PER_YEAR:
        return lastDate.getYear() == today.getYear() ? "next Christmas" : null;
      case DAILY:
        return lastDate.isBefore(today) ? null : "tomorrow";
      case INTERVAL:
      default:
        long remaining = lastGiftMillis + Math.max(0, cooldownMinutes) * 60_000L - nowMillis;
        if (remaining <= 0) return null;
        long minutes = (remaining + 59_999) / 60_000;
        if (minutes >= 120) return "in " + (minutes / 60) + " hours";
        return "in " + minutes + (minutes == 1 ? " minute" : " minutes");
    }
  }
}
