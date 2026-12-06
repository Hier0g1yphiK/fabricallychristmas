package com.fabricallychristmas.advent;

import java.util.Arrays;

/** Where each window sits in the chest grid, with snowy gaps between them. */
public final class AdventLayout {
  private final int rows;
  private final int[] slotToDay;

  private AdventLayout(int rows, int[] slotToDay) {
    this.rows = rows;
    this.slotToDay = slotToDay;
  }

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

  /** Chest rows (1-6). */
  public int rows() {
    return rows;
  }

  /** Container slot index to day of month, or -1 for decoration. Returns a copy. */
  public int[] slotToDay() {
    return slotToDay.clone();
  }

  /** Slot index showing the given day, or -1 if it isn't on the calendar. */
  public int slotForDay(int day) {
    for (int i = 0; i < slotToDay.length; i++) {
      if (slotToDay[i] == day) return i;
    }
    return -1;
  }
}
