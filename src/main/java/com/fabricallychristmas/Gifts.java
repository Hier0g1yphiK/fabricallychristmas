package com.fabricallychristmas;

import com.fabricallychristmas.config.GiftEntry;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

/** Turns {@link GiftEntry} config into real items and hands them to players. */
public final class Gifts {
  private static final Pattern COLOR_CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");

  private Gifts() {}

  /** "&cHello" -> red "Hello". Vanilla clients understand § codes natively. */
  public static MutableText color(String s) {
    if (s == null) s = "";
    return Text.literal(COLOR_CODE.matcher(s).replaceAll("§$1"));
  }

  /** Same as {@link #color} but without the italics vanilla adds to renamed items. */
  public static MutableText itemText(String s) {
    return Text.empty().setStyle(Style.EMPTY.withItalic(false)).append(color(s));
  }

  /** Builds the item stack for an entry, or empty if the entry gives no item / is invalid. */
  public static ItemStack createStack(GiftEntry entry) {
    if (entry.item == null || entry.item.isBlank() || entry.count <= 0) return ItemStack.EMPTY;
    Identifier id = Identifier.tryParse(entry.item.trim());
    Optional<Item> item = id == null ? Optional.empty() : Registries.ITEM.getOrEmpty(id);
    if (item.isEmpty() || item.get() == Items.AIR) {
      FabricallyChristmas.LOGGER.warn("Unknown gift item '{}'", entry.item);
      return ItemStack.EMPTY;
    }
    ItemStack stack = new ItemStack(item.get(), entry.count);
    if (entry.nbt != null && !entry.nbt.isBlank()) {
      try {
        NbtCompound nbt = StringNbtReader.parse(entry.nbt);
        stack.setNbt(nbt);
      } catch (Exception e) {
        FabricallyChristmas.LOGGER.warn(
            "Invalid NBT for gift '{}': {}", entry.item, e.getMessage());
      }
    }
    if (entry.name != null && !entry.name.isBlank()) {
      stack.setCustomName(itemText(entry.name));
    }
    return stack;
  }

  /** Gives every entry in the list. Returns a short description for chat. */
  public static Text give(ServerPlayerEntity player, List<GiftEntry> entries) {
    MutableText summary = Text.empty();
    boolean first = true;
    for (GiftEntry entry : entries) {
      Text part = giveOne(player, entry);
      if (part == null) continue;
      if (!first) summary.append(Text.literal(", "));
      summary.append(part);
      first = false;
    }
    return first ? Text.literal("a surprise") : summary;
  }

  /** Gives one entry; returns its description, or null if it only ran commands. */
  public static Text giveOne(ServerPlayerEntity player, GiftEntry entry) {
    Text description = null;
    ItemStack stack = createStack(entry);
    if (!stack.isEmpty()) {
      description = Text.literal(stack.getCount() + "x ").append(stack.getName());
      // Splits oversized stacks properly and drops whatever doesn't fit at the player's feet.
      player.getInventory().offerOrDrop(stack);
    }
    runCommands(player, entry.commands);
    return description;
  }

  public static void runCommands(ServerPlayerEntity player, List<String> commands) {
    if (commands == null || commands.isEmpty()) return;
    MinecraftServer server = player.getServer();
    if (server == null) return;
    for (String command : commands) {
      if (command == null || command.isBlank()) continue;
      String cmd = command.replace("%player%", player.getGameProfile().getName());
      if (cmd.startsWith("/")) cmd = cmd.substring(1);
      server.getCommandManager().executeWithPrefix(server.getCommandSource().withSilent(), cmd);
    }
  }

  /** Weighted random pick; null if the list is empty. */
  public static GiftEntry pickWeighted(List<GiftEntry> entries, Random random) {
    int total = 0;
    for (GiftEntry e : entries) total += Math.max(0, e.weight);
    if (total <= 0) return entries.isEmpty() ? null : entries.get(random.nextInt(entries.size()));
    int roll = random.nextInt(total);
    for (GiftEntry e : entries) {
      roll -= Math.max(0, e.weight);
      if (roll < 0) return e;
    }
    return entries.get(entries.size() - 1);
  }
}
