package com.fabricallychristmas.config;

import java.util.ArrayList;
import java.util.List;

/**
 * One configurable gift. Gives an item stack and/or runs server commands.
 *
 * <pre>
 * { "item": "minecraft:diamond", "count": 3, "name": "Shiny!", "nbt": "{Enchantments:[...]}",
 *   "commands": ["xp add %player% 5 levels"], "weight": 1 }
 * </pre>
 */
public class GiftEntry {
  /** Item id, e.g. "minecraft:diamond". Leave empty to give no item (commands only). */
  public String item = "";

  public int count = 1;

  /** Optional custom display name (plain text, colour codes with &amp; are supported). */
  public String name = "";

  /** Optional item NBT in SNBT form, exactly as you would use in /give. */
  public String nbt = "";

  /**
   * Optional commands run by the server when the gift is given. %player% is replaced with the
   * player's name.
   */
  public List<String> commands = new ArrayList<>();

  /** Used by weighted random picks (Santa, present hunt). Higher = more likely. */
  public int weight = 1;

  public GiftEntry() {}

  public static GiftEntry of(String item, int count) {
    GiftEntry e = new GiftEntry();
    e.item = item;
    e.count = count;
    return e;
  }

  public GiftEntry named(String name) {
    this.name = name;
    return this;
  }

  public GiftEntry nbt(String nbt) {
    this.nbt = nbt;
    return this;
  }

  public GiftEntry weight(int weight) {
    this.weight = weight;
    return this;
  }

  public GiftEntry command(String command) {
    this.commands.add(command);
    return this;
  }
}
