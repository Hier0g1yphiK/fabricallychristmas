package com.fabricallychristmas.hunt;

import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.config.GiftEntry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.math.random.Random;

/**
 * Picks hunt gifts so each player gets every configured gift once (in a random, weighted order)
 * before any gift repeats. Once a player has had them all, picks fall back to plain weighted
 * random.
 */
public final class HuntGifts {
  private HuntGifts() {}

  /** A gift together with the stable key used to remember that a player received it. */
  public record Pick(GiftEntry gift, String key) {}

  /**
   * Stable keys for each gift, in list order. Keys describe the gift's contents rather than its
   * position, so reordering the config doesn't change them; identical entries get a "#n" suffix so
   * they still count separately.
   */
  public static List<String> keysOf(List<GiftEntry> gifts) {
    List<String> keys = new ArrayList<>(gifts.size());
    Map<String, Integer> seen = new HashMap<>();
    for (GiftEntry g : gifts) {
      String base =
          g.item + "|" + g.count + "|" + g.name + "|" + g.nbt + "|" + String.join("\n", g.commands);
      int n = seen.merge(base, 1, Integer::sum);
      keys.add(n == 1 ? base : base + "#" + n);
    }
    return keys;
  }

  /**
   * Picks the next gift: weighted among the gifts this player hasn't received yet, or weighted
   * among all gifts once they have received every one. Returns null if there are no gifts.
   */
  public static Pick pick(List<GiftEntry> gifts, Set<String> received, Random random) {
    if (gifts.isEmpty()) return null;
    List<String> keys = keysOf(gifts);
    List<GiftEntry> remaining = new ArrayList<>();
    for (int i = 0; i < gifts.size(); i++) {
      if (!received.contains(keys.get(i))) remaining.add(gifts.get(i));
    }
    GiftEntry gift = Gifts.pickWeighted(remaining.isEmpty() ? gifts : remaining, random);
    if (gift == null) return null;
    // Identity lookup, so identical entries map to their own key.
    for (int i = 0; i < gifts.size(); i++) {
      if (gifts.get(i) == gift) return new Pick(gift, keys.get(i));
    }
    return null;
  }
}
