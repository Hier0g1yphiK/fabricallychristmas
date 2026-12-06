package com.fabricallychristmas.wrap;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.PresentLook;
import com.fabricallychristmas.config.ChristmasConfig;
import com.mojang.authlib.GameProfile;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;

/**
 * /wrap turns the item in your hand into a present for another player. The real item is stored
 * inside the present's NBT; right-clicking (by the recipient, from the opening day) unwraps it.
 */
public final class WrappedPresents {
  public static final String NBT_KEY = "FabricallyChristmasPresent";
  private static final DateTimeFormatter PRETTY_DATE =
      DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);
  private static final Map<UUID, Integer> lastMessageTick = new HashMap<>();

  private WrappedPresents() {}

  public enum OpenResult {
    OPENED,
    TOO_EARLY,
    NOT_YOURS,
    NOT_A_PRESENT
  }

  public static void register() {
    // Right-click in the air.
    UseItemCallback.EVENT.register(
        (player, world, hand) -> {
          ItemStack stack = player.getStackInHand(hand);
          if (world.isClient || !isPresent(stack) || !(player instanceof ServerPlayerEntity sp))
            return TypedActionResult.pass(stack);
          tryOpen(sp, hand);
          return TypedActionResult.success(player.getStackInHand(hand));
        });
    // Right-click on a block: open instead of placing the head / shulker box.
    UseBlockCallback.EVENT.register(
        (player, world, hand, hit) -> {
          if (world.isClient
              || !isPresent(player.getStackInHand(hand))
              || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
          tryOpen(sp, hand);
          return ActionResult.SUCCESS;
        });
  }

  public static boolean isPresent(ItemStack stack) {
    return !stack.isEmpty()
        && stack.getNbt() != null
        && stack.getNbt().contains(NBT_KEY, NbtCompound.COMPOUND_TYPE);
  }

  // ---------------------------------------------------------------- wrapping

  /** Builds a present containing {@code contents} (which is copied, not modified). */
  public static ItemStack wrap(
      ItemStack contents, GameProfile from, GameProfile to, String message, LocalDate today) {
    ChristmasConfig.Wrap cfg = FabricallyChristmas.config().wrap;
    LocalDate openOn = WrapRules.openDateFor(today, cfg.openMonth, cfg.openDay);

    NbtCompound data = new NbtCompound();
    data.put("Item", contents.copy().writeNbt(new NbtCompound()));
    data.putUuid("To", to.getId());
    data.putString("ToName", to.getName());
    data.putUuid("From", from.getId());
    data.putString("FromName", from.getName());
    if (message != null && !message.isBlank()) data.putString("Message", message);
    data.putString("OpenOn", openOn.toString());

    ItemStack present = PresentLook.item();
    present.getOrCreateNbt().put(NBT_KEY, data);
    present.setCustomName(Gifts.itemText("&c&l🎁 A present for " + to.getName()));

    NbtList lore = new NbtList();
    lore.add(loreLine("&7To: &f" + to.getName()));
    lore.add(loreLine("&7From: &f" + from.getName()));
    if (message != null && !message.isBlank()) lore.add(loreLine("&e\"" + message + "\""));
    lore.add(
        loreLine(
            openOn.isAfter(today)
                ? "&bOpen on " + PRETTY_DATE.format(openOn) + " - no peeking!"
                : "&aRight-click to open"));
    present.getOrCreateSubNbt("display").put("Lore", lore);
    // Hide vanilla tooltip extras (e.g. "Contents" of a shulker box) so nothing gives the gift
    // away.
    present.getOrCreateNbt().putInt("HideFlags", 127);
    return present;
  }

  private static NbtString loreLine(String text) {
    return NbtString.of(Text.Serializer.toJson(Gifts.itemText(text)));
  }

  // ---------------------------------------------------------------- opening

  public static OpenResult tryOpen(ServerPlayerEntity player, Hand hand) {
    ItemStack present = player.getStackInHand(hand);
    if (!isPresent(present)) return OpenResult.NOT_A_PRESENT;
    ChristmasConfig config = FabricallyChristmas.config();
    NbtCompound data = present.getNbt().getCompound(NBT_KEY);

    if (config.wrap.recipientOnly
        && data.containsUuid("To")
        && !data.getUuid("To").equals(player.getUuid())) {
      notify(
          player,
          Text.literal("This present is for " + data.getString("ToName") + ", not you!")
              .formatted(Formatting.RED));
      return OpenResult.NOT_YOURS;
    }

    LocalDate today = config.today();
    LocalDate openOn = parseDate(data.getString("OpenOn"), today);
    if (!WrapRules.canOpen(openOn, today)) {
      long days = ChronoUnit.DAYS.between(today, openOn);
      notify(
          player,
          Text.literal(
                  "No peeking! You can open this on "
                      + PRETTY_DATE.format(openOn)
                      + " ("
                      + days
                      + (days == 1 ? " day" : " days")
                      + " to go).")
              .formatted(Formatting.AQUA));
      player.playSound(SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.PLAYERS, 0.6f, 1.2f);
      return OpenResult.TOO_EARLY;
    }

    ItemStack contents = ItemStack.fromNbt(data.getCompound("Item"));
    String fromName = data.getString("FromName");
    UUID fromUuid = data.containsUuid("From") ? data.getUuid("From") : null;

    present.decrement(1);
    player.setStackInHand(hand, present.isEmpty() ? ItemStack.EMPTY : present);
    Text contentsText =
        contents.isEmpty()
            ? Text.literal("...nothing at all?!")
            : Text.literal(contents.getCount() + "x ").append(contents.getName());
    if (!contents.isEmpty()) player.getInventory().offerOrDrop(contents);

    player.sendMessage(
        Text.literal("🎁 You unwrapped a present from " + fromName + ": ")
            .formatted(Formatting.GREEN)
            .append(contentsText),
        false);
    player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.7f, 1.3f);
    player.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1.0f, 0.8f);
    player
        .getServerWorld()
        .spawnParticles(
            ParticleTypes.HAPPY_VILLAGER,
            player.getX(),
            player.getY() + 1.2,
            player.getZ(),
            12,
            0.5,
            0.5,
            0.5,
            0.0);

    if (fromUuid != null && !fromUuid.equals(player.getUuid())) {
      ServerPlayerEntity sender = player.getServer().getPlayerManager().getPlayer(fromUuid);
      if (sender != null) {
        sender.sendMessage(
            Text.literal("🎁 " + player.getGameProfile().getName() + " opened your present!")
                .formatted(Formatting.GREEN),
            false);
      }
    }
    return OpenResult.OPENED;
  }

  /** Action-bar message, rate-limited because one click can arrive as two packets. */
  private static void notify(ServerPlayerEntity player, Text text) {
    int now = player.getServer().getTicks();
    Integer last = lastMessageTick.get(player.getUuid());
    if (last != null && now - last < 10) return;
    lastMessageTick.put(player.getUuid(), now);
    player.sendMessage(text, true);
  }

  private static LocalDate parseDate(String s, LocalDate fallback) {
    try {
      return LocalDate.parse(s);
    } catch (Exception e) {
      return fallback;
    }
  }
}
