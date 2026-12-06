package com.fabricallychristmas.advent;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.config.GiftEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/**
 * A plain vanilla chest screen (so unmodded clients can see it) whose clicks are intercepted on the
 * server. Nothing can be taken out; clicking a window claims that day's gift.
 */
public class AdventScreenHandler extends GenericContainerScreenHandler {
  private final ServerPlayerEntity viewer;
  private final SimpleInventory display;

  /** container slot index -> day of month (or -1 for decoration). */
  private final int[] slotToDay;

  public AdventScreenHandler(
      int syncId, PlayerInventory playerInventory, ServerPlayerEntity viewer) {
    this(syncId, playerInventory, viewer, layoutFor(FabricallyChristmas.config()));
  }

  private AdventScreenHandler(
      int syncId, PlayerInventory playerInventory, ServerPlayerEntity viewer, AdventLayout layout) {
    this(syncId, playerInventory, viewer, layout, new SimpleInventory(layout.rows() * 9));
  }

  private AdventScreenHandler(
      int syncId,
      PlayerInventory playerInventory,
      ServerPlayerEntity viewer,
      AdventLayout layout,
      SimpleInventory inventory) {
    super(typeFor(layout.rows()), syncId, playerInventory, inventory, layout.rows());
    this.viewer = viewer;
    this.display = inventory;
    this.slotToDay = layout.slotToDay();
    refresh();
  }

  private void refresh() {
    for (int slot = 0; slot < slotToDay.length; slot++) {
      int day = slotToDay[slot];
      display.setStack(slot, day < 0 ? filler() : windowIcon(day));
    }
  }

  private ItemStack windowIcon(int day) {
    AdventRules.WindowState state = AdventCalendar.stateOf(viewer, day);
    ItemStack stack;
    List<String> lore = new ArrayList<>();
    switch (state) {
      case OPENED -> {
        stack = new ItemStack(Items.LIME_STAINED_GLASS_PANE);
        stack.setCustomName(Gifts.itemText("&aDay " + day + " &7- opened"));
        lore.add("&7Inside was:");
        for (GiftEntry gift : AdventCalendar.giftsFor(day)) {
          ItemStack preview = Gifts.createStack(gift);
          if (!preview.isEmpty())
            lore.add("&f- " + preview.getCount() + "x " + preview.getName().getString());
        }
      }
      case AVAILABLE -> {
        stack = new ItemStack(Items.CHEST);
        stack.setCustomName(Gifts.itemText("&6&lDay " + day));
        lore.add("&eClick to open!");
        stack.addEnchantment(Enchantments.UNBREAKING, 1); // glint
      }
      case LOCKED -> {
        stack = new ItemStack(Items.RED_STAINED_GLASS_PANE);
        stack.setCustomName(Gifts.itemText("&cDay " + day));
        long days = AdventCalendar.daysUntil(day);
        lore.add("&7Opens in " + days + (days == 1 ? " day" : " days"));
      }
      default -> {
        stack = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
        stack.setCustomName(Gifts.itemText("&8Day " + day));
        lore.add("&7This window has passed.");
      }
    }
    // The stack size doubles as the window number.
    stack.setCount(Math.min(day, stack.getMaxCount()));
    setLore(stack, lore);
    stack.getOrCreateNbt().putInt("HideFlags", 127);
    return stack;
  }

  private static ItemStack filler() {
    ItemStack stack = new ItemStack(Items.WHITE_STAINED_GLASS_PANE);
    stack.setCustomName(Text.literal(" "));
    return stack;
  }

  private static void setLore(ItemStack stack, List<String> lines) {
    if (lines.isEmpty()) return;
    NbtList lore = new NbtList();
    for (String line : lines) lore.add(NbtString.of(Text.Serializer.toJson(Gifts.itemText(line))));
    stack.getOrCreateSubNbt("display").put("Lore", lore);
  }

  @Override
  public void onSlotClick(
      int slotIndex, int button, SlotActionType actionType, PlayerEntity player) {
    // Never call super: nothing in this screen (or the player's inventory while it is open) may
    // move.
    // The server re-sends the real slot contents afterwards, undoing any client-side prediction.
    if (actionType != SlotActionType.PICKUP && actionType != SlotActionType.QUICK_MOVE) return;
    if (slotIndex < 0 || slotIndex >= slotToDay.length) return;
    int day = slotToDay[slotIndex];
    if (day < 0) return;
    if (AdventCalendar.claim(viewer, day)) refresh();
  }

  @Override
  public ItemStack quickMove(PlayerEntity player, int slot) {
    return ItemStack.EMPTY;
  }

  @Override
  public boolean canUse(PlayerEntity player) {
    return true;
  }

  private static ScreenHandlerType<GenericContainerScreenHandler> typeFor(int rows) {
    return switch (rows) {
      case 1 -> ScreenHandlerType.GENERIC_9X1;
      case 2 -> ScreenHandlerType.GENERIC_9X2;
      case 3 -> ScreenHandlerType.GENERIC_9X3;
      case 4 -> ScreenHandlerType.GENERIC_9X4;
      case 5 -> ScreenHandlerType.GENERIC_9X5;
      default -> ScreenHandlerType.GENERIC_9X6;
    };
  }

  private static AdventLayout layoutFor(ChristmasConfig config) {
    return AdventLayout.compute(config.advent.firstDay, config.advent.lastDay);
  }

  /** Container slot showing the given day, or -1. */
  public int slotForDay(int day) {
    for (int i = 0; i < slotToDay.length; i++) {
      if (slotToDay[i] == day) return i;
    }
    return -1;
  }

  /** The (read-only) display inventory, for tests. */
  public SimpleInventory getDisplay() {
    return display;
  }
}
