package com.fabricallychristmas.wrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class WrapRulesTest {
  private static final LocalDate XMAS = LocalDate.of(2026, 12, 25);

  @Test
  void wrappedInDecemberBeforeChristmasWaitsForChristmas() {
    assertEquals(XMAS, WrapRules.openDateFor(LocalDate.of(2026, 12, 1), 12, 25));
    assertEquals(XMAS, WrapRules.openDateFor(LocalDate.of(2026, 12, 24), 12, 25));
  }

  @Test
  void wrappedOnOrAfterChristmasOpensImmediately() {
    assertEquals(XMAS, WrapRules.openDateFor(XMAS, 12, 25));
    LocalDate boxingDay = LocalDate.of(2026, 12, 26);
    assertEquals(boxingDay, WrapRules.openDateFor(boxingDay, 12, 25));
  }

  @Test
  void wrappedOutsideTheMonthOpensImmediately() {
    LocalDate july = LocalDate.of(2026, 7, 4);
    assertEquals(july, WrapRules.openDateFor(july, 12, 25));
    LocalDate nov30 = LocalDate.of(2026, 11, 30);
    assertEquals(nov30, WrapRules.openDateFor(nov30, 12, 25));
  }

  @Test
  void openDayPastTheEndOfTheMonthIsClamped() {
    // "31 November" doesn't exist: presents wrapped in November wait until the 30th.
    assertEquals(
        LocalDate.of(2026, 11, 30), WrapRules.openDateFor(LocalDate.of(2026, 11, 10), 11, 31));
  }

  @Test
  void canOpenFromTheOpenDateOnwards() {
    assertFalse(WrapRules.canOpen(XMAS, LocalDate.of(2026, 12, 24)));
    assertTrue(WrapRules.canOpen(XMAS, XMAS));
    assertTrue(WrapRules.canOpen(XMAS, LocalDate.of(2027, 3, 1)));
  }
}
