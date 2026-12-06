package com.fabricallychristmas.advent;

import java.time.LocalDate;

/** Pure date rules for advent windows. No Minecraft classes, so it is easy to unit test. */
public final class AdventRules {
  private AdventRules() {}

  public enum WindowState {
    OPENED,
    AVAILABLE,
    LOCKED,
    MISSED
  }

  /**
   * Decides whether an advent window is opened, can be opened now, is still locked, or was missed.
   *
   * @param windowDate the window's date, or null if the day doesn't exist in that month
   * @param today the current date
   * @param opened whether the player has already opened this window
   * @param allowLateOpening whether past windows can still be opened later in the same month
   */
  public static WindowState stateOf(
      LocalDate windowDate, LocalDate today, boolean opened, boolean allowLateOpening) {
    if (windowDate == null) return WindowState.MISSED;
    if (opened) return WindowState.OPENED;
    if (today.isBefore(windowDate)) return WindowState.LOCKED;
    if (today.isEqual(windowDate)) return WindowState.AVAILABLE;
    boolean sameMonth =
        today.getYear() == windowDate.getYear()
            && today.getMonthValue() == windowDate.getMonthValue();
    return allowLateOpening && sameMonth ? WindowState.AVAILABLE : WindowState.MISSED;
  }

  /** The window's date in the given year, or null for impossible dates like 31 November. */
  public static LocalDate dateOf(int year, int month, int day) {
    try {
      return LocalDate.of(year, month, day);
    } catch (Exception e) {
      return null;
    }
  }
}
