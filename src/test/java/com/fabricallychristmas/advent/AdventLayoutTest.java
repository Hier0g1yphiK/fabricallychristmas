package com.fabricallychristmas.advent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AdventLayoutTest {

  @Test
  void twelveDaysFitInThreeRowsOfFour() {
    AdventLayout layout = AdventLayout.compute(13, 24);
    assertEquals(3, layout.rows());
    assertEquals(27, layout.slotToDay().length);
    // Row 1: slots 1,3,5,7 -> days 13..16
    assertEquals(13, layout.slotToDay()[1]);
    assertEquals(16, layout.slotToDay()[7]);
    // Row 3 ends with Christmas Eve
    assertEquals(24, layout.slotToDay()[25]);
  }

  @Test
  void everyDayAppearsExactlyOnce() {
    assertEachDayOnce(AdventLayout.compute(13, 24), 13, 24);
    assertEachDayOnce(AdventLayout.compute(1, 24), 1, 24);
    assertEachDayOnce(AdventLayout.compute(1, 28), 1, 28);
    assertEachDayOnce(AdventLayout.compute(24, 24), 24, 24);
  }

  @Test
  void twentyFourDaysUseSixRows() {
    assertEquals(6, AdventLayout.compute(1, 24).rows());
  }

  @Test
  void moreThanTwentyFourDaysSwitchToSevenPerRow() {
    AdventLayout layout = AdventLayout.compute(1, 28);
    assertEquals(4, layout.rows());
    assertEquals(1, layout.slotToDay()[1]);
    assertEquals(7, layout.slotToDay()[7]);
    assertEquals(8, layout.slotToDay()[10]);
  }

  @Test
  void edgeColumnsAreAlwaysDecoration() {
    AdventLayout layout = AdventLayout.compute(1, 28);
    for (int row = 0; row < layout.rows(); row++) {
      assertEquals(-1, layout.slotToDay()[row * 9], "left edge, row " + row);
      assertEquals(-1, layout.slotToDay()[row * 9 + 8], "right edge, row " + row);
    }
  }

  @Test
  void slotForDayFindsTheRightSlot() {
    AdventLayout layout = AdventLayout.compute(13, 24);
    for (int day = 13; day <= 24; day++) {
      int slot = layout.slotForDay(day);
      assertEquals(day, layout.slotToDay()[slot]);
    }
    assertEquals(-1, layout.slotForDay(25));
  }

  private static void assertEachDayOnce(AdventLayout layout, int first, int last) {
    Set<Integer> seen = new HashSet<>();
    Arrays.stream(layout.slotToDay())
        .filter(d -> d >= 0)
        .forEach(d -> assertTrue(seen.add(d), "duplicate day " + d));
    assertEquals(last - first + 1, seen.size());
    for (int d = first; d <= last; d++) assertTrue(seen.contains(d), "missing day " + d);
  }
}
