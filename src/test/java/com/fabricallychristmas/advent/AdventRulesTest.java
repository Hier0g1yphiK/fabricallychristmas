package com.fabricallychristmas.advent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fabricallychristmas.advent.AdventRules.WindowState;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AdventRulesTest {
  private static final LocalDate DEC_15 = LocalDate.of(2026, 12, 15);

  @Test
  void todaysWindowIsAvailable() {
    assertEquals(WindowState.AVAILABLE, AdventRules.stateOf(DEC_15, DEC_15, false, false));
  }

  @Test
  void futureWindowIsLocked() {
    assertEquals(
        WindowState.LOCKED, AdventRules.stateOf(LocalDate.of(2026, 12, 16), DEC_15, false, true));
  }

  @Test
  void openedWindowStaysOpenedRegardlessOfDate() {
    assertEquals(WindowState.OPENED, AdventRules.stateOf(DEC_15, DEC_15, true, false));
    assertEquals(
        WindowState.OPENED, AdventRules.stateOf(LocalDate.of(2026, 12, 13), DEC_15, true, false));
  }

  @Test
  void pastWindowWithLateOpeningIsAvailable() {
    assertEquals(
        WindowState.AVAILABLE,
        AdventRules.stateOf(LocalDate.of(2026, 12, 13), DEC_15, false, true));
  }

  @Test
  void pastWindowWithoutLateOpeningIsMissed() {
    assertEquals(
        WindowState.MISSED, AdventRules.stateOf(LocalDate.of(2026, 12, 13), DEC_15, false, false));
  }

  @Test
  void lateOpeningStillWorksAfterTheLastDayButWithinTheMonth() {
    LocalDate dec24 = LocalDate.of(2026, 12, 24);
    assertEquals(
        WindowState.AVAILABLE, AdventRules.stateOf(dec24, LocalDate.of(2026, 12, 31), false, true));
  }

  @Test
  void lateOpeningEndsWhenTheMonthEnds() {
    LocalDate dec24 = LocalDate.of(2026, 12, 24);
    assertEquals(
        WindowState.MISSED, AdventRules.stateOf(dec24, LocalDate.of(2027, 1, 1), false, true));
  }

  @Test
  void beforeTheSeasonEverythingIsLocked() {
    LocalDate nov30 = LocalDate.of(2026, 11, 30);
    for (int day = 13; day <= 24; day++) {
      assertEquals(
          WindowState.LOCKED,
          AdventRules.stateOf(LocalDate.of(2026, 12, day), nov30, false, true),
          "day " + day);
    }
  }

  @Test
  void nonexistentDateIsMissed() {
    assertNull(AdventRules.dateOf(2026, 11, 31));
    assertEquals(WindowState.MISSED, AdventRules.stateOf(null, DEC_15, false, true));
  }

  @Test
  void dateOfBuildsRealDates() {
    assertNotNull(AdventRules.dateOf(2026, 12, 24));
    assertEquals(LocalDate.of(2028, 2, 29), AdventRules.dateOf(2028, 2, 29)); // leap year
    assertNull(AdventRules.dateOf(2027, 2, 29));
  }
}
