package com.fabricallychristmas.config;

import com.fabricallychristmas.FabricallyChristmas;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Lives at config/fabricallychristmas.json. Created with defaults on first launch, reload with
 * /christmas reload.
 */
public class ChristmasConfig {
  private static final Gson GSON =
      new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
  private static final Path PATH =
      FabricLoader.getInstance().getConfigDir().resolve("fabricallychristmas.json");

  /**
   * Time zone used to decide what "today" is, e.g. "Europe/London". Empty = the server's own time
   * zone.
   */
  public String timezone = "";

  /** For testing: pretend today is this date (yyyy-MM-dd). Leave empty in production. */
  public String debugDateOverride = "";

  /**
   * Optional custom head skin for presents (hidden hunt presents and wrapped presents). Paste the
   * base64 "Value" of a gift-box head from a head database site. Leave empty to use {@link
   * #presentFallbackItem} instead.
   */
  public String presentHeadTexture = "";

  /**
   * What presents look like when no head texture is set. A red shulker box looks like a gift box.
   */
  public String presentFallbackItem = "minecraft:red_shulker_box";

  public Advent advent = new Advent();
  public Santa santa = new Santa();
  public Hunt hunt = new Hunt();
  public Wrap wrap = new Wrap();

  public static class Hunt {
    public boolean enabled = true;

    /** Show sparkles (only to players who haven't found that present yet). */
    public boolean sparkle = true;

    public String foundMessage = "&a❄ You found a present! &7(%found%/%total%)";
    public String alreadyFoundMessage = "&7You've already found this present. &7(%found%/%total%)";

    /** Sent to everyone. Leave empty to turn off. */
    public String completeBroadcast = "&6&l%player% found all %total% hidden presents!";

    /**
     * One gift per present found. Each player gets every gift in this list once (in a random,
     * weighted order) before any repeats; after that, gifts are picked at random (weighted).
     */
    public List<GiftEntry> gifts = defaultHuntGifts();

    /** Every gift in this list is given once a player has found all presents. */
    public List<GiftEntry> completionGifts =
        new ArrayList<>(
            List.of(GiftEntry.of("minecraft:diamond", 3).named("&bMaster Present Hunter")));
  }

  public static class Wrap {
    public boolean enabled = true;

    /** Presents wrapped during this month, before this day, stay shut until the day itself. */
    public int openMonth = 12;

    public int openDay = 25;

    /** If true, only the named recipient can open a present. */
    public boolean recipientOnly = true;

    public int maxMessageLength = 100;
  }

  public static class Advent {
    public boolean enabled = true;
    public int month = 12;
    public int firstDay = 13;
    public int lastDay = 24;

    /** If true, players who miss a day can still open that window later in the same month. */
    public boolean allowLateOpening = true;

    public String title = "&2&lAdvent Calendar";

    /** Gifts per day of the month. Each window gives every gift in its list. */
    public Map<String, List<GiftEntry>> gifts = defaultAdventGifts();
  }

  public enum CooldownMode {
    /** One gift per player, ever (well, per year). */
    ONCE_PER_YEAR,
    /** One gift per player per calendar day. */
    DAILY,
    /** One gift per player every {@code cooldownMinutes} minutes. */
    INTERVAL
  }

  public static class Santa {
    public boolean enabled = true;
    public String name = "&c&lSanta Claus";
    public CooldownMode cooldownMode = CooldownMode.DAILY;
    public int cooldownMinutes = 60;

    /** If true, Santa only gives gifts during the advent month (see advent.month). */
    public boolean onlyDuringAdventMonth = false;

    public String giftMessage =
        "&c%santa%&f: Ho ho ho, %player%! Here's a little something for you.";
    public String cooldownMessage =
        "&c%santa%&f: You've already had a present, %player%! Come back %when%.";
    public String closedMessage = "&c%santa%&f: I'm busy at the North Pole! Come back in December.";

    /**
     * The entity Santa is made from, as /summon-style SNBT. The default is an armour stand dressed
     * in red. Change "SkullOwner" to a player name, or paste a texture-based head from a head
     * database, to give Santa a proper face. Any entity type works: change entityType too.
     */
    public String entityType = "minecraft:armor_stand";

    public String entityNbt =
        "{ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,DisabledSlots:4144959,"
            + "CustomNameVisible:1b,CustomName:'{\"text\":\"Santa Claus\",\"color\":\"red\",\"bold\":true}',"
            + "ArmorItems:[{id:\"minecraft:leather_boots\",Count:1b,tag:{display:{color:1908001}}},"
            + "{id:\"minecraft:leather_leggings\",Count:1b,tag:{display:{color:11546150}}},"
            + "{id:\"minecraft:leather_chestplate\",Count:1b,tag:{display:{color:11546150}}},"
            + "{id:\"minecraft:player_head\",Count:1b,tag:{SkullOwner:\"Santa\"}}],"
            + "HandItems:[{id:\"minecraft:chest\",Count:1b},{}],"
            + "Pose:{RightArm:[-70f,-10f,0f],LeftArm:[-10f,0f,-10f]}}";

    /** Santa's weighted random gift list. */
    public List<GiftEntry> gifts = defaultSantaGifts();
  }

  // ---------------------------------------------------------------- dates

  public ZoneId zone() {
    if (timezone == null || timezone.isBlank()) return ZoneId.systemDefault();
    try {
      return ZoneId.of(timezone);
    } catch (Exception e) {
      FabricallyChristmas.LOGGER.warn("Invalid timezone '{}', using server default", timezone);
      return ZoneId.systemDefault();
    }
  }

  public LocalDate today() {
    if (debugDateOverride != null && !debugDateOverride.isBlank()) {
      try {
        return LocalDate.parse(debugDateOverride.trim());
      } catch (Exception e) {
        FabricallyChristmas.LOGGER.warn(
            "Invalid debugDateOverride '{}', ignoring", debugDateOverride);
      }
    }
    return LocalDate.now(zone());
  }

  /** Current time in epoch millis, shifted onto {@link #debugDateOverride} if one is set. */
  public long nowMillis() {
    ZoneId zone = zone();
    LocalDate today = today();
    if (today.equals(LocalDate.now(zone))) return System.currentTimeMillis();
    return today.atTime(LocalTime.now(zone)).atZone(zone).toInstant().toEpochMilli();
  }

  // ---------------------------------------------------------------- load / save

  public static ChristmasConfig load() {
    ChristmasConfig config;
    if (Files.exists(PATH)) {
      try (Reader reader = Files.newBufferedReader(PATH, StandardCharsets.UTF_8)) {
        config = GSON.fromJson(reader, ChristmasConfig.class);
        if (config == null) config = new ChristmasConfig();
      } catch (Exception e) {
        FabricallyChristmas.LOGGER.error(
            "Could not read {}, using defaults (your file was NOT overwritten)", PATH, e);
        return new ChristmasConfig();
      }
    } else {
      config = new ChristmasConfig();
    }
    config.sanitize();
    config.save();
    return config;
  }

  public void save() {
    try {
      Files.createDirectories(PATH.getParent());
      try (Writer writer = Files.newBufferedWriter(PATH, StandardCharsets.UTF_8)) {
        GSON.toJson(this, writer);
      }
    } catch (IOException e) {
      FabricallyChristmas.LOGGER.error("Could not write {}", PATH, e);
    }
  }

  /** Clamps out-of-range values and fills missing sections. Package-private for tests. */
  void sanitize() {
    if (advent == null) advent = new Advent();
    if (santa == null) santa = new Santa();
    if (advent.gifts == null) advent.gifts = new LinkedHashMap<>();
    if (santa.gifts == null) santa.gifts = new ArrayList<>();
    if (santa.cooldownMode == null) santa.cooldownMode = CooldownMode.DAILY;
    if (hunt == null) hunt = new Hunt();
    if (hunt.gifts == null) hunt.gifts = new ArrayList<>();
    if (hunt.completionGifts == null) hunt.completionGifts = new ArrayList<>();
    if (wrap == null) wrap = new Wrap();
    wrap.openMonth = Math.max(1, Math.min(12, wrap.openMonth));
    wrap.openDay = Math.max(1, Math.min(31, wrap.openDay));
    wrap.maxMessageLength = Math.max(0, wrap.maxMessageLength);
    if (presentFallbackItem == null || presentFallbackItem.isBlank())
      presentFallbackItem = "minecraft:red_shulker_box";
    advent.month = Math.max(1, Math.min(12, advent.month));
    advent.firstDay = Math.max(1, Math.min(31, advent.firstDay));
    advent.lastDay = Math.max(advent.firstDay, Math.min(31, advent.lastDay));
    if (advent.lastDay - advent.firstDay + 1 > 28) {
      FabricallyChristmas.LOGGER.warn(
          "Advent calendar can show at most 28 windows; trimming lastDay");
      advent.lastDay = advent.firstDay + 27;
    }
  }

  // ---------------------------------------------------------------- defaults

  private static Map<String, List<GiftEntry>> defaultAdventGifts() {
    Map<String, List<GiftEntry>> m = new LinkedHashMap<>();
    m.put("13", List.of(GiftEntry.of("minecraft:snowball", 16).named("&fFresh Snowballs")));
    m.put("14", List.of(GiftEntry.of("minecraft:cookie", 12).named("&6Gingerbread Cookies")));
    m.put("15", List.of(GiftEntry.of("minecraft:glow_berries", 16).named("&eFairy Lights")));
    m.put(
        "16",
        List.of(
            GiftEntry.of("minecraft:leather_chestplate", 1)
                .named("&cChristmas Jumper")
                .nbt(
                    "{display:{color:11546150},Enchantments:[{id:\"minecraft:protection\",lvl:2s}]}")));
    m.put("17", List.of(GiftEntry.of("minecraft:spruce_sapling", 4).named("&2Christmas Tree Kit")));
    m.put("18", List.of(GiftEntry.of("minecraft:pumpkin_pie", 6).named("&6Mince Pies")));
    m.put(
        "19",
        List.of(GiftEntry.of("minecraft:firework_rocket", 16).nbt("{Fireworks:{Flight:2b}}")));
    m.put("20", List.of(GiftEntry.of("minecraft:gold_ingot", 8).named("&eChocolate Coins")));
    m.put("21", List.of(GiftEntry.of("minecraft:emerald", 10)));
    m.put("22", List.of(GiftEntry.of("minecraft:golden_apple", 3)));
    m.put(
        "23",
        List.of(
            GiftEntry.of("minecraft:cake", 1).named("&dChristmas Cake"),
            GiftEntry.of("", 0).command("xp add %player% 5 levels")));
    m.put("24", List.of(GiftEntry.of("minecraft:diamond", 5).named("&bChristmas Eve Diamonds")));
    return m;
  }

  private static List<GiftEntry> defaultHuntGifts() {
    List<GiftEntry> l = new ArrayList<>();
    l.add(GiftEntry.of("minecraft:cookie", 4).named("&6Gingerbread Cookies").weight(10));
    l.add(GiftEntry.of("minecraft:snowball", 8).weight(8));
    l.add(GiftEntry.of("minecraft:emerald", 2).weight(6));
    l.add(GiftEntry.of("minecraft:gold_ingot", 2).named("&eChocolate Coins").weight(6));
    l.add(GiftEntry.of("minecraft:firework_rocket", 4).nbt("{Fireworks:{Flight:1b}}").weight(6));
    l.add(GiftEntry.of("minecraft:diamond", 1).weight(1));
    return l;
  }

  private static List<GiftEntry> defaultSantaGifts() {
    List<GiftEntry> l = new ArrayList<>();
    l.add(GiftEntry.of("minecraft:coal", 1).named("&8Naughty List Coal").weight(5));
    l.add(GiftEntry.of("minecraft:cookie", 8).named("&6Santa's Cookies").weight(12));
    l.add(GiftEntry.of("minecraft:firework_rocket", 8).nbt("{Fireworks:{Flight:1b}}").weight(10));
    l.add(GiftEntry.of("minecraft:gold_ingot", 4).named("&eChocolate Coins").weight(8));
    l.add(GiftEntry.of("minecraft:emerald", 4).weight(8));
    l.add(GiftEntry.of("minecraft:golden_apple", 1).weight(4));
    l.add(GiftEntry.of("minecraft:music_disc_cat", 1).weight(2));
    l.add(GiftEntry.of("minecraft:diamond", 1).named("&bA Sparkly Present").weight(2));
    return l;
  }
}
