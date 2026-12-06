package com.fabricallychristmas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fabricallychristmas.config.GiftEntry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.random.Random;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GiftsTest {

  @BeforeAll
  static void bootstrap() {
    SharedConstants.createGameVersion();
    Bootstrap.initialize();
  }

  // ---------------------------------------------------------------- createStack

  @Test
  void createsPlainItem() {
    ItemStack stack = Gifts.createStack(GiftEntry.of("minecraft:diamond", 3));
    assertTrue(stack.isOf(Items.DIAMOND));
    assertEquals(3, stack.getCount());
    assertFalse(stack.hasCustomName());
  }

  @Test
  void namespaceIsOptional() {
    assertTrue(Gifts.createStack(GiftEntry.of("emerald", 1)).isOf(Items.EMERALD));
  }

  @Test
  void appliesCustomNameWithColourCodes() {
    ItemStack stack = Gifts.createStack(GiftEntry.of("minecraft:cookie", 1).named("&6Gingerbread"));
    assertTrue(stack.hasCustomName());
    assertEquals("§6Gingerbread", stack.getName().getString());
  }

  @Test
  void appliesNbt() {
    ItemStack stack =
        Gifts.createStack(
            GiftEntry.of("minecraft:leather_chestplate", 1).nbt("{display:{color:11546150}}"));
    assertEquals(11546150, stack.getSubNbt("display").getInt("color"));
  }

  @Test
  void invalidNbtStillGivesTheItem() {
    ItemStack stack =
        Gifts.createStack(GiftEntry.of("minecraft:diamond", 1).nbt("{this is not nbt"));
    assertTrue(stack.isOf(Items.DIAMOND));
  }

  @Test
  void unknownOrBlankItemsGiveNothing() {
    assertTrue(Gifts.createStack(GiftEntry.of("minecraft:not_a_real_item", 1)).isEmpty());
    assertTrue(Gifts.createStack(GiftEntry.of("Not A Valid Id!", 1)).isEmpty());
    assertTrue(Gifts.createStack(GiftEntry.of("", 1)).isEmpty());
    assertTrue(Gifts.createStack(GiftEntry.of("minecraft:air", 1)).isEmpty());
    assertTrue(Gifts.createStack(GiftEntry.of("minecraft:diamond", 0)).isEmpty());
  }

  // ---------------------------------------------------------------- colour codes

  @Test
  void colourCodesAreConverted() {
    assertEquals("§c§lSanta", Gifts.color("&c&lSanta").getString());
  }

  @Test
  void plainAmpersandsAreLeftAlone() {
    assertEquals("Fish & Chips", Gifts.color("Fish & Chips").getString());
    assertEquals("", Gifts.color(null).getString());
  }

  // ---------------------------------------------------------------- weighted pick

  @Test
  void emptyListPicksNothing() {
    assertNull(Gifts.pickWeighted(List.of(), Random.create(1)));
  }

  @Test
  void zeroWeightNeverPicked() {
    GiftEntry never = GiftEntry.of("minecraft:coal", 1).weight(0);
    GiftEntry always = GiftEntry.of("minecraft:diamond", 1).weight(1);
    Random random = Random.create(42);
    for (int i = 0; i < 1000; i++) {
      assertSame(always, Gifts.pickWeighted(List.of(never, always), random));
    }
  }

  @Test
  void allZeroWeightsFallBackToUniform() {
    GiftEntry a = GiftEntry.of("minecraft:coal", 1).weight(0);
    GiftEntry b = GiftEntry.of("minecraft:diamond", 1).weight(-3);
    Random random = Random.create(7);
    Map<GiftEntry, Integer> counts = new HashMap<>();
    for (int i = 0; i < 1000; i++)
      counts.merge(Gifts.pickWeighted(List.of(a, b), random), 1, Integer::sum);
    assertTrue(counts.getOrDefault(a, 0) > 300, "a picked " + counts.get(a));
    assertTrue(counts.getOrDefault(b, 0) > 300, "b picked " + counts.get(b));
  }

  @Test
  void weightsRoughlyMatchDistribution() {
    GiftEntry common = GiftEntry.of("minecraft:cookie", 1).weight(9);
    GiftEntry rare = GiftEntry.of("minecraft:diamond", 1).weight(1);
    Random random = Random.create(1234);
    int rareCount = 0;
    int n = 20_000;
    for (int i = 0; i < n; i++) {
      if (Gifts.pickWeighted(List.of(common, rare), random) == rare) rareCount++;
    }
    double ratio = rareCount / (double) n;
    assertTrue(ratio > 0.08 && ratio < 0.12, "rare ratio was " + ratio);
    assertNotEquals(0, rareCount);
  }
}
