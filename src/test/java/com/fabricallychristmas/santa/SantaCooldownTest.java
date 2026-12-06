package com.fabricallychristmas.santa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fabricallychristmas.config.ChristmasConfig.CooldownMode;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class SantaCooldownTest {
  private static final ZoneId UTC = ZoneId.of("UTC");
  private static final long MINUTE = 60_000L;

  private static long at(int year, int month, int day, int hour, int minute) {
    return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, UTC).toInstant().toEpochMilli();
  }

  @Test
  void neverHadAGiftMeansNoCooldown() {
    for (CooldownMode mode : CooldownMode.values()) {
      assertNull(
          SantaCooldown.remaining(mode, 60, null, at(2026, 12, 15, 12, 0), UTC), mode.name());
    }
  }

  @Test
  void dailyBlocksForTheRestOfTheDay() {
    long last = at(2026, 12, 15, 0, 5);
    assertEquals(
        "tomorrow",
        SantaCooldown.remaining(CooldownMode.DAILY, 0, last, at(2026, 12, 15, 23, 59), UTC));
  }

  @Test
  void dailyResetsAtMidnight() {
    long last = at(2026, 12, 15, 23, 59);
    assertNull(SantaCooldown.remaining(CooldownMode.DAILY, 0, last, at(2026, 12, 16, 0, 0), UTC));
  }

  @Test
  void dailyUsesTheConfiguredTimezone() {
    // 23:30 UTC on the 15th is already the 16th in Tokyo, so a gift at 01:00 UTC on the 15th
    // (10:00 Tokyo on the 15th) is from "yesterday" in Tokyo.
    ZoneId tokyo = ZoneId.of("Asia/Tokyo");
    long last = at(2026, 12, 15, 1, 0);
    long now = at(2026, 12, 15, 23, 30);
    assertEquals("tomorrow", SantaCooldown.remaining(CooldownMode.DAILY, 0, last, now, UTC));
    assertNull(SantaCooldown.remaining(CooldownMode.DAILY, 0, last, now, tokyo));
  }

  @Test
  void oncePerYearBlocksUntilNextYear() {
    long last = at(2026, 12, 1, 12, 0);
    assertEquals(
        "next Christmas",
        SantaCooldown.remaining(CooldownMode.ONCE_PER_YEAR, 0, last, at(2026, 12, 31, 23, 0), UTC));
    assertNull(
        SantaCooldown.remaining(CooldownMode.ONCE_PER_YEAR, 0, last, at(2027, 12, 1, 12, 0), UTC));
  }

  @Test
  void intervalCountsDownInMinutes() {
    long last = at(2026, 12, 15, 12, 0);
    assertEquals(
        "in 60 minutes", SantaCooldown.remaining(CooldownMode.INTERVAL, 60, last, last, UTC));
    assertEquals(
        "in 1 minute",
        SantaCooldown.remaining(CooldownMode.INTERVAL, 60, last, last + 59 * MINUTE + 30_000, UTC));
    assertNull(SantaCooldown.remaining(CooldownMode.INTERVAL, 60, last, last + 60 * MINUTE, UTC));
  }

  @Test
  void intervalRoundsUpPartialMinutes() {
    long last = at(2026, 12, 15, 12, 0);
    assertEquals(
        "in 2 minutes", SantaCooldown.remaining(CooldownMode.INTERVAL, 2, last, last + 1, UTC));
  }

  @Test
  void longIntervalsAreShownInHours() {
    long last = at(2026, 12, 15, 12, 0);
    assertEquals(
        "in 24 hours", SantaCooldown.remaining(CooldownMode.INTERVAL, 24 * 60, last, last, UTC));
  }

  @Test
  void zeroOrNegativeIntervalMeansNoCooldown() {
    long last = at(2026, 12, 15, 12, 0);
    assertNull(SantaCooldown.remaining(CooldownMode.INTERVAL, 0, last, last, UTC));
    assertNull(SantaCooldown.remaining(CooldownMode.INTERVAL, -5, last, last, UTC));
  }
}
