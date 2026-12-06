package com.fabricallychristmas.advent;

import java.util.Arrays;

/**
 * Where each window sits in the chest grid, with snowy gaps between them.
 *
 * @param rows chest rows (1-6)
 * @param slotToDay container slot index -> day of month, or -1 for decoration
 */
public record AdventLayout(int rows, int[] slotToDay) {

  public static AdventLayout compute(int firstDay, int lastDay) {
    int count = Math.max(0, lastDay - firstDay + 1);
    int[] columns = count <= 24 ? new int[] {1, 3, 5, 7} : new int[] {1, 2, 3, 4, 5, 6, 7};
    int rows = Math.max(1, Math.min(6, (count + columns.length - 1) / columns.length));
    int[] slotToDay = new int[rows * 9];
    Arrays.fill(slotToDay, -1);
    for (int i = 0; i < count && i / columns.length < rows; i++) {
      int row = i / columns.length;
      int col = columns[i % columns.length];
      slotToDay[row * 9 + col] = firstDay + i;
    }
    return new AdventLayout(rows, slotToDay);
  }

  /** Slot index showing the given day, or -1 if it isn't on the calendar. */
  public int slotForDay(int day) {
    for (int i = 0; i < slotToDay.length; i++) {
      if (slotToDay[i] == day) return i;
    }
    return -1;
  }
}
