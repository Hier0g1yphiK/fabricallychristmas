package com.fabricallychristmas.hunt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fabricallychristmas.config.GiftEntry;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.util.math.random.Random;
import org.junit.jupiter.api.Test;

class HuntGiftsTest {

  private static List<GiftEntry> elevenGifts() {
    return IntStream.range(0, 11)
        .mapToObj(i -> GiftEntry.of("minecraft:item_" + i, 1).weight(i == 0 ? 100 : 1))
        .toList();
  }

  @Test
  void givesEachGiftOnceBeforeRepeating() {
    for (long seed = 0; seed < 50; seed++) {
      Random random = Random.create(seed);
      List<GiftEntry> gifts = elevenGifts();
      Set<String> received = new HashSet<>();
      Set<GiftEntry> given = new HashSet<>();
      for (int i = 0; i < gifts.size(); i++) {
        HuntGifts.Pick pick = HuntGifts.pick(gifts, received, random);
        assertNotNull(pick);
        received.add(pick.key());
        given.add(pick.gift());
      }
      assertEquals(gifts.size(), given.size(), "seed " + seed);
    }
  }

  @Test
  void fallsBackToRandomOnceAllReceived() {
    List<GiftEntry> gifts = elevenGifts();
    Set<String> received = new HashSet<>(HuntGifts.keysOf(gifts));
    assertNotNull(HuntGifts.pick(gifts, received, Random.create(1)));
  }

  @Test
  void identicalEntriesCountSeparately() {
    List<GiftEntry> gifts =
        List.of(GiftEntry.of("minecraft:cookie", 4), GiftEntry.of("minecraft:cookie", 4));
    List<String> keys = HuntGifts.keysOf(gifts);
    assertNotEquals(keys.get(0), keys.get(1));

    Random random = Random.create(7);
    Set<String> received = new HashSet<>();
    received.add(HuntGifts.pick(gifts, received, random).key());
    received.add(HuntGifts.pick(gifts, received, random).key());
    assertEquals(2, received.size());
  }

  @Test
  void keysIgnoreListOrder() {
    GiftEntry a = GiftEntry.of("minecraft:diamond", 1);
    GiftEntry b = GiftEntry.of("minecraft:emerald", 2);
    assertEquals(
        Set.copyOf(HuntGifts.keysOf(List.of(a, b))), Set.copyOf(HuntGifts.keysOf(List.of(b, a))));
  }

  @Test
  void emptyListGivesNothing() {
    assertNull(HuntGifts.pick(List.of(), Set.of(), Random.create(0)));
  }
}
