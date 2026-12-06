package com.fabricallychristmas.wrap;

import java.time.LocalDate;

/** Pure date rules for wrapped presents. No Minecraft classes, so it is easy to unit test. */
public final class WrapRules {
  private WrapRules() {}

  /**
   * When a present wrapped on {@code wrappedOn} may be opened. Presents wrapped in the opening
   * month before the opening day (e.g. 1-24 December) wait until that day. Anything wrapped at any
   * other time is a "just because" present and opens right away.
   */
  public static LocalDate openDateFor(LocalDate wrappedOn, int openMonth, int openDay) {
    if (wrappedOn.getMonthValue() != openMonth) return wrappedOn;
    int day = Math.min(openDay, wrappedOn.lengthOfMonth());
    return wrappedOn.getDayOfMonth() < day ? wrappedOn.withDayOfMonth(day) : wrappedOn;
  }

  public static boolean canOpen(LocalDate openOn, LocalDate today) {
    return !today.isBefore(openOn);
  }
}
