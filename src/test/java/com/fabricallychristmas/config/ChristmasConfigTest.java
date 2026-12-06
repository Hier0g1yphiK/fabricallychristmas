package com.fabricallychristmas.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fabricallychristmas.Gifts;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.StringNbtReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ChristmasConfigTest {

  @BeforeAll
  static void bootstrap() {
    SharedConstants.createGameVersion();
    Bootstrap.initialize();
  }

  // ---------------------------------------------------------------- defaults

  @Test
  void defaultsCoverEveryAdventDay() {
    ChristmasConfig config = new ChristmasConfig();
    for (int day = config.advent.firstDay; day <= config.advent.lastDay; day++) {
      List<GiftEntry> gifts = config.advent.gifts.get(String.valueOf(day));
      assertNotNull(gifts, "no gifts for day " + day);
      assertFalse(gifts.isEmpty(), "empty gifts for day " + day);
    }
  }

  @Test
  void everyDefaultGiftIsARealItemWithValidNbt() {
    ChristmasConfig config = new ChristmasConfig();
    for (Map.Entry<String, List<GiftEntry>> day : config.advent.gifts.entrySet()) {
      for (GiftEntry gift : day.getValue()) checkGift(gift, "advent day " + day.getKey());
    }
    for (GiftEntry gift : config.santa.gifts) checkGift(gift, "santa");
    for (GiftEntry gift : config.hunt.gifts) checkGift(gift, "hunt");
    for (GiftEntry gift : config.hunt.completionGifts) checkGift(gift, "hunt completion");
    assertFalse(config.hunt.gifts.isEmpty(), "hunt needs at least one gift");
    assertTrue(
        config.hunt.gifts.stream().allMatch(g -> g.weight > 0), "hunt weights must be positive");
    assertTrue(
        config.santa.gifts.stream().allMatch(g -> g.weight > 0), "santa weights must be positive");
  }

  private static void checkGift(GiftEntry gift, String where) {
    if (gift.item == null || gift.item.isBlank()) {
      assertFalse(gift.commands.isEmpty(), where + ": gift with no item and no commands");
      return;
    }
    assertFalse(Gifts.createStack(gift).isEmpty(), where + ": unknown item " + gift.item);
    if (gift.nbt != null && !gift.nbt.isBlank()) {
      assertDoesNotThrow(
          () -> StringNbtReader.parse(gift.nbt), where + ": bad nbt on " + gift.item);
    }
  }

  @Test
  void defaultSantaEntityNbtParsesAndTypeExists() {
    ChristmasConfig config = new ChristmasConfig();
    assertDoesNotThrow(() -> StringNbtReader.parse(config.santa.entityNbt));
    assertTrue(EntityType.get(config.santa.entityType).isPresent());
  }

  @Test
  void survivesAJsonRoundTrip() {
    Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    ChristmasConfig original = new ChristmasConfig();
    ChristmasConfig copy = gson.fromJson(gson.toJson(original), ChristmasConfig.class);
    assertEquals(original.santa.entityNbt, copy.santa.entityNbt);
    assertEquals(original.advent.gifts.keySet(), copy.advent.gifts.keySet());
    assertEquals(original.santa.cooldownMode, copy.santa.cooldownMode);
    assertEquals(original.santa.gifts.size(), copy.santa.gifts.size());
  }

  @Test
  void partialJsonGetsDefaultsFilledIn() {
    ChristmasConfig config =
        new Gson().fromJson("{\"advent\":{\"firstDay\":1}}", ChristmasConfig.class);
    config.sanitize();
    assertNotNull(config.santa);
    assertEquals(1, config.advent.firstDay);
    assertEquals(24, config.advent.lastDay);
    assertNotNull(config.santa.gifts);
  }

  // ---------------------------------------------------------------- sanitize

  @Test
  void sanitizeClampsBadRanges() {
    ChristmasConfig config = new ChristmasConfig();
    config.advent.month = 13;
    config.advent.firstDay = 0;
    config.advent.lastDay = 99;
    config.sanitize();
    assertEquals(12, config.advent.month);
    assertEquals(1, config.advent.firstDay);
    assertEquals(28, config.advent.lastDay); // at most 28 windows
  }

  @Test
  void sanitizeClampsWrap() {
    ChristmasConfig config = new ChristmasConfig();
    config.wrap.openMonth = 0;
    config.wrap.openDay = 40;
    config.sanitize();
    assertEquals(1, config.wrap.openMonth);
    assertEquals(31, config.wrap.openDay);
  }

  @Test
  void fallbackPresentItemIsReal() {
    ChristmasConfig config = new ChristmasConfig();
    assertFalse(Gifts.createStack(GiftEntry.of(config.presentFallbackItem, 1)).isEmpty());
  }

  @Test
  void sanitizeFixesLastDayBeforeFirstDay() {
    ChristmasConfig config = new ChristmasConfig();
    config.advent.firstDay = 20;
    config.advent.lastDay = 10;
    config.sanitize();
    assertEquals(20, config.advent.lastDay);
  }

  @Test
  void sanitizeFillsNulls() {
    ChristmasConfig config = new ChristmasConfig();
    config.advent = null;
    config.santa = null;
    config.hunt = null;
    config.wrap = null;
    config.presentFallbackItem = null;
    config.sanitize();
    assertNotNull(config.hunt.gifts);
    assertNotNull(config.hunt.completionGifts);
    assertNotNull(config.wrap);
    assertEquals("minecraft:red_shulker_box", config.presentFallbackItem);
    assertNotNull(config.advent.gifts);
    assertNotNull(config.santa.gifts);
    assertNotNull(config.santa.cooldownMode);
  }

  // ---------------------------------------------------------------- dates

  @Test
  void debugDateOverridesToday() {
    ChristmasConfig config = new ChristmasConfig();
    config.debugDateOverride = "2026-12-20";
    assertEquals(LocalDate.of(2026, 12, 20), config.today());
  }

  @Test
  void nowMillisFollowsTheDebugDate() {
    ChristmasConfig config = new ChristmasConfig();
    config.timezone = "UTC";
    config.debugDateOverride = "2030-12-20";
    LocalDate fromNow =
        java.time.Instant.ofEpochMilli(config.nowMillis()).atZone(ZoneId.of("UTC")).toLocalDate();
    assertEquals(LocalDate.of(2030, 12, 20), fromNow);
  }

  @Test
  void invalidDebugDateIsIgnored() {
    ChristmasConfig config = new ChristmasConfig();
    config.debugDateOverride = "next tuesday";
    assertEquals(LocalDate.now(config.zone()), config.today());
  }

  @Test
  void timezoneFallsBackToServerDefault() {
    ChristmasConfig config = new ChristmasConfig();
    config.timezone = "Not/AZone";
    assertEquals(ZoneId.systemDefault(), config.zone());
    config.timezone = "Europe/London";
    assertEquals(ZoneId.of("Europe/London"), config.zone());
  }
}
