package com.fabricallychristmas.gametest;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.advent.AdventCalendar;
import com.fabricallychristmas.advent.AdventRules.WindowState;
import com.fabricallychristmas.advent.AdventScreenHandler;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.config.GiftEntry;
import com.fabricallychristmas.data.ChristmasState;
import com.fabricallychristmas.hunt.PresentHunt;
import com.fabricallychristmas.santa.Santa;
import com.fabricallychristmas.wrap.WrappedPresents;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.GameTestException;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * In-game tests run on a real headless server: ./gradlew runGametest
 *
 * <p>Each test runs synchronously in one tick, sets its own config, and uses a fresh fake player
 * (new UUID), so tests don't interfere through the shared config or save data.
 */
public class ChristmasGameTests implements FabricGameTest {

  // ================================================================ advent calendar

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventTodaysWindowGivesGiftOnce(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);

    click(screen, screen.slotForDay(15), player);
    check(
        count(player, Items.EMERALD) == 2,
        "expected 2 emeralds after opening day 15, got " + count(player, Items.EMERALD));
    check(AdventCalendar.stateOf(player, 15) == WindowState.OPENED, "day 15 should be OPENED");

    click(screen, screen.slotForDay(15), player);
    click(screen, screen.slotForDay(15), player);
    check(
        count(player, Items.EMERALD) == 2,
        "opening the same window again must not give more gifts");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventFutureWindowIsLocked(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);

    click(screen, screen.slotForDay(20), player);
    check(player.getInventory().isEmpty(), "a future window must not give anything");
    check(
        AdventCalendar.stateOf(player, 20) == WindowState.LOCKED, "day 20 should still be LOCKED");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventLateOpeningRespectsConfig(TestContext ctx) {
    useConfig("2026-12-15", false);
    ServerPlayerEntity player = newPlayer(ctx);
    AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);
    click(screen, screen.slotForDay(13), player);
    check(
        player.getInventory().isEmpty(), "missed window must not open when allowLateOpening=false");

    useConfig("2026-12-15", true);
    click(screen, screen.slotForDay(13), player);
    check(
        count(player, Items.SNOWBALL) == 4, "missed window should open when allowLateOpening=true");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventDisplayItemsCannotBeTaken(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);

    List<ItemStack> before = snapshot(screen);
    int windowSlot = screen.slotForDay(20);
    int fillerSlot = 0;
    for (SlotActionType action : SlotActionType.values()) {
      screen.onSlotClick(fillerSlot, 0, action, player);
      screen.onSlotClick(windowSlot, 0, action, player);
      screen.onSlotClick(windowSlot, 1, action, player);
      check(screen.getCursorStack().isEmpty(), action + " put something on the cursor");
    }
    check(screen.quickMove(player, windowSlot).isEmpty(), "shift-click must move nothing");
    check(player.getInventory().isEmpty(), "player must not receive display items");

    List<ItemStack> after = snapshot(screen);
    for (int i = 0; i < before.size(); i++) {
      check(ItemStack.areEqual(before.get(i), after.get(i)), "display slot " + i + " changed");
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventWindowIconsReflectState(TestContext ctx) {
    useConfig("2026-12-15", false);
    ServerPlayerEntity player = newPlayer(ctx);
    AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);

    check(
        screen.getDisplay().getStack(screen.slotForDay(13)).isOf(Items.GRAY_STAINED_GLASS_PANE),
        "day 13 should be grey (missed)");
    check(
        screen.getDisplay().getStack(screen.slotForDay(15)).isOf(Items.CHEST),
        "day 15 should be a chest (available)");
    check(
        screen.getDisplay().getStack(screen.slotForDay(16)).isOf(Items.RED_STAINED_GLASS_PANE),
        "day 16 should be red (locked)");
    check(
        screen.getDisplay().getStack(screen.slotForDay(16)).getCount() == 16,
        "stack size should show the day number");

    click(screen, screen.slotForDay(15), player);
    check(
        screen.getDisplay().getStack(screen.slotForDay(15)).isOf(Items.LIME_STAINED_GLASS_PANE),
        "day 15 should turn green once opened");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventResetLetsPlayerReopen(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    check(AdventCalendar.claim(player, 15), "first claim should succeed");
    check(!AdventCalendar.claim(player, 15), "second claim should fail");

    ChristmasState.get(player.getServer())
        .resetAdvent(player.getUuid(), AdventCalendar.windowKey(15));
    check(AdventCalendar.claim(player, 15), "claim after reset should succeed");
    check(count(player, Items.EMERALD) == 4, "expected 4 emeralds after reset + reopen");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void adventProgressIsPerYear(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    check(AdventCalendar.claim(player, 15), "2026 claim should succeed");

    useConfig("2027-12-15", true);
    check(
        AdventCalendar.stateOf(player, 15) == WindowState.AVAILABLE,
        "the calendar should be fresh next year");
    ctx.complete();
  }

  // ================================================================ santa

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void santaPlaceAndRemove(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    Entity santa = placeSanta(player);

    check(Santa.isSanta(santa), "placed entity should carry the santa tag");
    check(santa.isInvulnerable(), "santa should be invulnerable");
    check(santa.isAlive() && santa.getWorld() == ctx.getWorld(), "santa should be in the world");
    check(santa.squaredDistanceTo(player) < 0.01, "santa should spawn at the player's feet");

    check(Santa.removeNearest(player, 5), "removeNearest should find santa");
    check(santa.isRemoved(), "santa should be gone");
    check(!Santa.removeNearest(player, 5), "nothing left to remove");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void santaGivesGiftThenDailyCooldown(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    Entity santa = placeSanta(player);
    try {
      check(
          Santa.interact(player, santa) == Santa.GiftResult.GIVEN,
          "first visit should give a gift");
      check(count(player, Items.DIAMOND) == 1, "expected the configured diamond");

      check(
          Santa.interact(player, santa) == Santa.GiftResult.ON_COOLDOWN,
          "second visit same day should be on cooldown");
      check(count(player, Items.DIAMOND) == 1, "cooldown must not give another gift");

      useConfig("2026-12-16", true);
      check(Santa.interact(player, santa) == Santa.GiftResult.GIVEN, "next day should give again");
      check(count(player, Items.DIAMOND) == 2, "expected a second diamond the next day");
    } finally {
      santa.discard();
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void santaOncePerYear(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-15", true);
    config.santa.cooldownMode = ChristmasConfig.CooldownMode.ONCE_PER_YEAR;
    ServerPlayerEntity player = newPlayer(ctx);
    Entity santa = placeSanta(player);
    try {
      check(Santa.interact(player, santa) == Santa.GiftResult.GIVEN, "first visit should give");
      config.debugDateOverride = "2026-12-24";
      check(
          Santa.interact(player, santa) == Santa.GiftResult.ON_COOLDOWN,
          "same year should be on cooldown");
      config.debugDateOverride = "2027-12-01";
      check(Santa.interact(player, santa) == Santa.GiftResult.GIVEN, "next year should give again");
    } finally {
      santa.discard();
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void santaClosedOutsideAdventMonth(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-07-01", true);
    config.santa.onlyDuringAdventMonth = true;
    ServerPlayerEntity player = newPlayer(ctx);
    Entity santa = placeSanta(player);
    try {
      check(
          Santa.interact(player, santa) == Santa.GiftResult.CLOSED,
          "santa should be closed in July");
      check(player.getInventory().isEmpty(), "no gift while closed");
    } finally {
      santa.discard();
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void santaRightClickEventGivesGiftAndBlocksVanilla(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    Entity santa = placeSanta(player);
    try {
      ActionResult offHand =
          UseEntityCallback.EVENT
              .invoker()
              .interact(player, ctx.getWorld(), Hand.OFF_HAND, santa, null);
      check(offHand == ActionResult.SUCCESS, "off-hand click should be swallowed, got " + offHand);
      check(player.getInventory().isEmpty(), "off-hand click must not give a gift");

      ActionResult main =
          UseEntityCallback.EVENT
              .invoker()
              .interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
      check(main == ActionResult.SUCCESS, "main-hand click should be swallowed, got " + main);
      check(count(player, Items.DIAMOND) == 1, "main-hand click should give the gift");

      // A duplicate packet in the same tick is debounced (and would be on cooldown anyway).
      UseEntityCallback.EVENT
          .invoker()
          .interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
      check(count(player, Items.DIAMOND) == 1, "duplicate click must not give another gift");

      ActionResult attack =
          AttackEntityCallback.EVENT
              .invoker()
              .interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
      check(attack == ActionResult.FAIL, "attacking santa should be blocked, got " + attack);
    } finally {
      santa.discard();
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void ordinaryEntitiesAreNotAffected(TestContext ctx) {
    useConfig("2026-12-15", true);
    ServerPlayerEntity player = newPlayer(ctx);
    Entity pig = ctx.spawnEntity(EntityType.PIG, 1, 2, 1);
    ActionResult use =
        UseEntityCallback.EVENT
            .invoker()
            .interact(player, ctx.getWorld(), Hand.MAIN_HAND, pig, null);
    ActionResult attack =
        AttackEntityCallback.EVENT
            .invoker()
            .interact(player, ctx.getWorld(), Hand.MAIN_HAND, pig, null);
    check(
        use == ActionResult.PASS && attack == ActionResult.PASS,
        "non-santa entities must be left alone");
    pig.discard();
    ctx.complete();
  }

  // ================================================================ present hunt

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void huntFindGivesGiftsAndCompletionBonus(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-15", true);
    config.hunt.gifts = new ArrayList<>(List.of(GiftEntry.of("minecraft:diamond", 1)));
    config.hunt.completionGifts = new ArrayList<>(List.of(GiftEntry.of("minecraft:emerald", 5)));
    config.hunt.completeBroadcast = "";
    ServerPlayerEntity player = newPlayer(ctx);
    BlockPos a = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    BlockPos b = ctx.getAbsolutePos(new BlockPos(3, 2, 1));
    try {
      check(PresentHunt.place(ctx.getWorld(), a, 0f), "placing present a failed");
      check(PresentHunt.place(ctx.getWorld(), b, 0f), "placing present b failed");
      String keyA = PresentHunt.keyOf(ctx.getWorld(), a);
      String keyB = PresentHunt.keyOf(ctx.getWorld(), b);

      check(
          PresentHunt.find(player, keyA) == PresentHunt.FindResult.FOUND,
          "first present should be FOUND");
      check(count(player, Items.DIAMOND) == 1, "expected a diamond for the first present");
      check(
          PresentHunt.find(player, keyA) == PresentHunt.FindResult.ALREADY_FOUND,
          "same present again should be ALREADY_FOUND");
      check(count(player, Items.DIAMOND) == 1, "finding the same present twice must not give more");

      check(
          PresentHunt.find(player, keyB) == PresentHunt.FindResult.COMPLETED,
          "last present should complete the hunt");
      check(count(player, Items.DIAMOND) == 2, "expected a diamond for the second present");
      check(count(player, Items.EMERALD) == 5, "expected the completion bonus");
      check(
          ChristmasState.get(ctx.getWorld().getServer()).foundCount(player.getUuid()) == 2,
          "found count should be 2");
    } finally {
      PresentHunt.remove(ctx.getWorld(), a);
      PresentHunt.remove(ctx.getWorld(), b);
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void huntPresentLooksLikeAPresent(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-15", true);
    BlockPos plain = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    BlockPos head = ctx.getAbsolutePos(new BlockPos(3, 2, 1));
    try {
      PresentHunt.place(ctx.getWorld(), plain, 0f);
      check(
          ctx.getWorld().getBlockState(plain).isOf(Blocks.RED_SHULKER_BOX),
          "without a texture presents should be red shulker boxes");

      config.presentHeadTexture = "dGVzdC10ZXh0dXJl";
      PresentHunt.place(ctx.getWorld(), head, 0f);
      check(
          ctx.getWorld().getBlockState(head).isOf(Blocks.PLAYER_HEAD),
          "with a texture presents should be player heads");
      check(
          ctx.getWorld().getBlockEntity(head) instanceof SkullBlockEntity skull
              && skull.getOwner() != null
              && skull.getOwner().getProperties().get("textures").stream()
                  .anyMatch(p -> p.getValue().equals("dGVzdC10ZXh0dXJl")),
          "the head should carry the configured texture");
    } finally {
      PresentHunt.remove(ctx.getWorld(), plain);
      PresentHunt.remove(ctx.getWorld(), head);
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void huntRightClickFindsAndBlocksVanillaAndBreaking(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-15", true);
    config.hunt.gifts = new ArrayList<>(List.of(GiftEntry.of("minecraft:diamond", 1)));
    config.hunt.completeBroadcast = "";
    ServerPlayerEntity player = newPlayer(ctx);
    BlockPos pos = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    try {
      PresentHunt.place(ctx.getWorld(), pos, 0f);
      BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);

      ActionResult offHand =
          UseBlockCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.OFF_HAND, hit);
      check(
          offHand == ActionResult.SUCCESS,
          "off-hand click on a present should be swallowed, got " + offHand);
      check(player.getInventory().isEmpty(), "off-hand click must not count as finding it");

      ActionResult main =
          UseBlockCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, hit);
      check(
          main == ActionResult.SUCCESS,
          "main-hand click on a present should be swallowed, got " + main);
      check(count(player, Items.DIAMOND) == 1, "right-clicking a present should find it");

      boolean canBreak =
          PlayerBlockBreakEvents.BEFORE
              .invoker()
              .beforeBlockBreak(
                  ctx.getWorld(), player, pos, ctx.getWorld().getBlockState(pos), null);
      check(!canBreak, "survival players must not be able to break a hidden present");

      BlockPos plainBlock = ctx.getAbsolutePos(new BlockPos(3, 2, 1));
      ctx.getWorld().setBlockState(plainBlock, Blocks.STONE.getDefaultState());
      ActionResult other =
          UseBlockCallback.EVENT
              .invoker()
              .interact(
                  player,
                  ctx.getWorld(),
                  Hand.MAIN_HAND,
                  new BlockHitResult(Vec3d.ofCenter(plainBlock), Direction.UP, plainBlock, false));
      check(other == ActionResult.PASS, "ordinary blocks must be left alone, got " + other);
    } finally {
      PresentHunt.remove(ctx.getWorld(), pos);
    }
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void huntRemovedPresentsStopCounting(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-15", true);
    config.hunt.completeBroadcast = "";
    ServerPlayerEntity player = newPlayer(ctx);
    BlockPos a = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    BlockPos b = ctx.getAbsolutePos(new BlockPos(3, 2, 1));
    ChristmasState state = ChristmasState.get(ctx.getWorld().getServer());
    try {
      PresentHunt.place(ctx.getWorld(), a, 0f);
      PresentHunt.place(ctx.getWorld(), b, 0f);
      PresentHunt.find(player, PresentHunt.keyOf(ctx.getWorld(), a));
      check(state.foundCount(player.getUuid()) == 1, "should have found 1");
      check(PresentHunt.remove(ctx.getWorld(), a), "remove should succeed");
      check(!PresentHunt.remove(ctx.getWorld(), a), "removing twice should report nothing removed");
      check(state.foundCount(player.getUuid()) == 0, "removed presents should no longer count");
      check(
          PresentHunt.find(player, PresentHunt.keyOf(ctx.getWorld(), a))
              == PresentHunt.FindResult.NOT_A_PRESENT,
          "a removed present can't be found");
    } finally {
      PresentHunt.remove(ctx.getWorld(), a);
      PresentHunt.remove(ctx.getWorld(), b);
    }
    ctx.complete();
  }

  // ================================================================ wrapped presents

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void wrapOnlyRecipientCanOpenOnChristmas(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-20", true);
    ServerPlayerEntity alex = newPlayer(ctx);
    ServerPlayerEntity steve = newPlayer(ctx);
    ItemStack present =
        WrappedPresents.wrap(
            new ItemStack(Items.DIAMOND, 3),
            alex.getGameProfile(),
            steve.getGameProfile(),
            "Merry Christmas!",
            config.today());

    check(WrappedPresents.isPresent(present), "wrap should produce a present");
    check(
        present.isOf(Items.RED_SHULKER_BOX),
        "without a texture presents should be red shulker boxes");
    check(
        "2026-12-25"
            .equals(present.getNbt().getCompound(WrappedPresents.NBT_KEY).getString("OpenOn")),
        "presents wrapped on the 20th should open on the 25th");

    steve.setStackInHand(Hand.MAIN_HAND, present.copy());
    check(
        WrappedPresents.tryOpen(steve, Hand.MAIN_HAND) == WrappedPresents.OpenResult.TOO_EARLY,
        "should be too early on the 20th");
    check(
        WrappedPresents.isPresent(steve.getMainHandStack()),
        "a present opened too early must stay wrapped");

    config.debugDateOverride = "2026-12-25";
    alex.setStackInHand(Hand.MAIN_HAND, present.copy());
    check(
        WrappedPresents.tryOpen(alex, Hand.MAIN_HAND) == WrappedPresents.OpenResult.NOT_YOURS,
        "only Steve may open it");
    check(count(alex, Items.DIAMOND) == 0, "the wrong player must not get the contents");

    check(
        WrappedPresents.tryOpen(steve, Hand.MAIN_HAND) == WrappedPresents.OpenResult.OPENED,
        "Steve should open it on the 25th");
    check(count(steve, Items.DIAMOND) == 3, "Steve should get the 3 diamonds");
    check(!WrappedPresents.isPresent(steve.getMainHandStack()), "the present should be used up");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void wrapKeepsEnchantmentsAndNames(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-26", true);
    ServerPlayerEntity alex = newPlayer(ctx);
    ServerPlayerEntity steve = newPlayer(ctx);
    ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
    sword.addEnchantment(Enchantments.SHARPNESS, 5);
    sword.setCustomName(Text.literal("Candy Cane"));
    sword.setDamage(10);

    ItemStack present =
        WrappedPresents.wrap(
            sword, alex.getGameProfile(), steve.getGameProfile(), "", config.today());
    steve.setStackInHand(Hand.MAIN_HAND, present);
    check(
        WrappedPresents.tryOpen(steve, Hand.MAIN_HAND) == WrappedPresents.OpenResult.OPENED,
        "a present wrapped after Christmas should open straight away");
    ItemStack received = null;
    for (int i = 0; i < steve.getInventory().size(); i++) {
      if (steve.getInventory().getStack(i).isOf(Items.DIAMOND_SWORD))
        received = steve.getInventory().getStack(i);
    }
    check(received != null, "Steve should get the sword");
    check(
        ItemStack.areEqual(sword, received),
        "the unwrapped sword should be identical to the wrapped one");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void wrapAnyoneCanOpenWhenRecipientOnlyIsOff(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-25", true);
    config.wrap.recipientOnly = false;
    ServerPlayerEntity alex = newPlayer(ctx);
    ServerPlayerEntity steve = newPlayer(ctx);
    alex.setStackInHand(
        Hand.MAIN_HAND,
        WrappedPresents.wrap(
            new ItemStack(Items.COOKIE, 4),
            alex.getGameProfile(),
            steve.getGameProfile(),
            "",
            config.today()));
    check(
        WrappedPresents.tryOpen(alex, Hand.MAIN_HAND) == WrappedPresents.OpenResult.OPENED,
        "anyone may open it");
    check(count(alex, Items.COOKIE) == 4, "the opener gets the contents");
    ctx.complete();
  }

  @GameTest(templateName = EMPTY_STRUCTURE)
  public void wrapPresentsCannotBePlacedAsBlocks(TestContext ctx) {
    ChristmasConfig config = useConfig("2026-12-20", true);
    ServerPlayerEntity alex = newPlayer(ctx);
    ServerPlayerEntity steve = newPlayer(ctx);
    steve.setStackInHand(
        Hand.MAIN_HAND,
        WrappedPresents.wrap(
            new ItemStack(Items.DIAMOND),
            alex.getGameProfile(),
            steve.getGameProfile(),
            "",
            config.today()));

    BlockPos floor = ctx.getAbsolutePos(new BlockPos(1, 1, 1));
    ctx.getWorld().setBlockState(floor, Blocks.STONE.getDefaultState());
    ActionResult onBlock =
        UseBlockCallback.EVENT
            .invoker()
            .interact(
                steve,
                ctx.getWorld(),
                Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(floor), Direction.UP, floor, false));
    check(
        onBlock != ActionResult.PASS,
        "right-clicking a block with a present must not fall through to placing it");
    check(ctx.getWorld().getBlockState(floor.up()).isAir(), "the present must not be placed");

    TypedActionResult<ItemStack> inAir =
        UseItemCallback.EVENT.invoker().interact(steve, ctx.getWorld(), Hand.MAIN_HAND);
    check(
        inAir.getResult() != ActionResult.PASS,
        "right-clicking in the air with a present must be handled");
    check(
        WrappedPresents.isPresent(steve.getMainHandStack()),
        "it's too early, so it should still be wrapped");
    ctx.complete();
  }

  // ================================================================ helpers

  /** A predictable config: fixed date, UTC, small known gifts. */
  private static ChristmasConfig useConfig(String date, boolean allowLateOpening) {
    ChristmasConfig config = new ChristmasConfig();
    config.timezone = "UTC";
    config.debugDateOverride = date;
    config.advent.allowLateOpening = allowLateOpening;
    config.advent.gifts =
        Map.of(
            "13", List.of(GiftEntry.of("minecraft:snowball", 4)),
            "15", List.of(GiftEntry.of("minecraft:emerald", 2)),
            "20", List.of(GiftEntry.of("minecraft:gold_ingot", 1)));
    config.santa.cooldownMode = ChristmasConfig.CooldownMode.DAILY;
    config.santa.gifts = new ArrayList<>(List.of(GiftEntry.of("minecraft:diamond", 1)));
    // Hunt tests opt in to completion bonuses and broadcasts explicitly.
    config.hunt.completionGifts = new ArrayList<>();
    config.hunt.completeBroadcast = "";
    FabricallyChristmas.setConfig(config);
    return config;
  }

  private static ServerPlayerEntity newPlayer(TestContext ctx) {
    UUID uuid = UUID.randomUUID();
    FakePlayer player =
        FakePlayer.get(
            ctx.getWorld(), new GameProfile(uuid, "elf_" + uuid.toString().substring(0, 8)));
    Vec3d pos = ctx.getAbsolute(new Vec3d(1.5, 2, 1.5));
    player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0f, 0f);
    return player;
  }

  private static Entity placeSanta(ServerPlayerEntity player) {
    try {
      return Santa.place(player);
    } catch (Exception e) {
      throw new GameTestException("Santa.place failed: " + e);
    }
  }

  private static void click(AdventScreenHandler screen, int slot, ServerPlayerEntity player) {
    check(slot >= 0, "day is not on the calendar");
    screen.onSlotClick(slot, 0, SlotActionType.PICKUP, player);
  }

  private static List<ItemStack> snapshot(AdventScreenHandler screen) {
    List<ItemStack> list = new ArrayList<>();
    for (int i = 0; i < screen.getDisplay().size(); i++)
      list.add(screen.getDisplay().getStack(i).copy());
    return list;
  }

  private static int count(ServerPlayerEntity player, net.minecraft.item.Item item) {
    return player.getInventory().count(item);
  }

  private static void check(boolean condition, String message) {
    if (!condition) throw new GameTestException(message);
  }
}
