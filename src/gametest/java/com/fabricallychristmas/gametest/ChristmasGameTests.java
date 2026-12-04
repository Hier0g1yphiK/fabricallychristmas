package com.fabricallychristmas.gametest;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.advent.AdventCalendar;
import com.fabricallychristmas.advent.AdventRules.WindowState;
import com.fabricallychristmas.advent.AdventScreenHandler;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.config.GiftEntry;
import com.fabricallychristmas.data.ChristmasState;
import com.fabricallychristmas.santa.Santa;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.GameTestException;
import net.minecraft.test.TestContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * In-game tests run on a real headless server: ./gradlew runGametest
 *
 * Each test runs synchronously in one tick, sets its own config, and uses a fresh fake player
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
		check(count(player, Items.EMERALD) == 2, "expected 2 emeralds after opening day 15, got " + count(player, Items.EMERALD));
		check(AdventCalendar.stateOf(player, 15) == WindowState.OPENED, "day 15 should be OPENED");

		click(screen, screen.slotForDay(15), player);
		click(screen, screen.slotForDay(15), player);
		check(count(player, Items.EMERALD) == 2, "opening the same window again must not give more gifts");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void adventFutureWindowIsLocked(TestContext ctx) {
		useConfig("2026-12-15", true);
		ServerPlayerEntity player = newPlayer(ctx);
		AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);

		click(screen, screen.slotForDay(20), player);
		check(player.getInventory().isEmpty(), "a future window must not give anything");
		check(AdventCalendar.stateOf(player, 20) == WindowState.LOCKED, "day 20 should still be LOCKED");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void adventLateOpeningRespectsConfig(TestContext ctx) {
		useConfig("2026-12-15", false);
		ServerPlayerEntity player = newPlayer(ctx);
		AdventScreenHandler screen = new AdventScreenHandler(1, player.getInventory(), player);
		click(screen, screen.slotForDay(13), player);
		check(player.getInventory().isEmpty(), "missed window must not open when allowLateOpening=false");

		useConfig("2026-12-15", true);
		click(screen, screen.slotForDay(13), player);
		check(count(player, Items.SNOWBALL) == 4, "missed window should open when allowLateOpening=true");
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

		check(screen.getDisplay().getStack(screen.slotForDay(13)).isOf(Items.GRAY_STAINED_GLASS_PANE), "day 13 should be grey (missed)");
		check(screen.getDisplay().getStack(screen.slotForDay(15)).isOf(Items.CHEST), "day 15 should be a chest (available)");
		check(screen.getDisplay().getStack(screen.slotForDay(16)).isOf(Items.RED_STAINED_GLASS_PANE), "day 16 should be red (locked)");
		check(screen.getDisplay().getStack(screen.slotForDay(16)).getCount() == 16, "stack size should show the day number");

		click(screen, screen.slotForDay(15), player);
		check(screen.getDisplay().getStack(screen.slotForDay(15)).isOf(Items.LIME_STAINED_GLASS_PANE), "day 15 should turn green once opened");
		ctx.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void adventResetLetsPlayerReopen(TestContext ctx) {
		useConfig("2026-12-15", true);
		ServerPlayerEntity player = newPlayer(ctx);
		check(AdventCalendar.claim(player, 15), "first claim should succeed");
		check(!AdventCalendar.claim(player, 15), "second claim should fail");

		ChristmasState.get(player.getServer()).resetAdvent(player.getUuid(), AdventCalendar.windowKey(15));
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
		check(AdventCalendar.stateOf(player, 15) == WindowState.AVAILABLE, "the calendar should be fresh next year");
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
			check(Santa.interact(player, santa) == Santa.GiftResult.GIVEN, "first visit should give a gift");
			check(count(player, Items.DIAMOND) == 1, "expected the configured diamond");

			check(Santa.interact(player, santa) == Santa.GiftResult.ON_COOLDOWN, "second visit same day should be on cooldown");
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
			check(Santa.interact(player, santa) == Santa.GiftResult.ON_COOLDOWN, "same year should be on cooldown");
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
			check(Santa.interact(player, santa) == Santa.GiftResult.CLOSED, "santa should be closed in July");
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
			ActionResult offHand = UseEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.OFF_HAND, santa, null);
			check(offHand == ActionResult.SUCCESS, "off-hand click should be swallowed, got " + offHand);
			check(player.getInventory().isEmpty(), "off-hand click must not give a gift");

			ActionResult main = UseEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
			check(main == ActionResult.SUCCESS, "main-hand click should be swallowed, got " + main);
			check(count(player, Items.DIAMOND) == 1, "main-hand click should give the gift");

			// A duplicate packet in the same tick is debounced (and would be on cooldown anyway).
			UseEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
			check(count(player, Items.DIAMOND) == 1, "duplicate click must not give another gift");

			ActionResult attack = AttackEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, santa, null);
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
		Entity pig = ctx.spawnEntity(net.minecraft.entity.EntityType.PIG, 1, 2, 1);
		ActionResult use = UseEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, pig, null);
		ActionResult attack = AttackEntityCallback.EVENT.invoker().interact(player, ctx.getWorld(), Hand.MAIN_HAND, pig, null);
		check(use == ActionResult.PASS && attack == ActionResult.PASS, "non-santa entities must be left alone");
		pig.discard();
		ctx.complete();
	}

	// ================================================================ helpers

	/** A predictable config: fixed date, UTC, small known gifts. */
	private static ChristmasConfig useConfig(String date, boolean allowLateOpening) {
		ChristmasConfig config = new ChristmasConfig();
		config.timezone = "UTC";
		config.debugDateOverride = date;
		config.advent.allowLateOpening = allowLateOpening;
		config.advent.gifts = Map.of(
				"13", List.of(GiftEntry.of("minecraft:snowball", 4)),
				"15", List.of(GiftEntry.of("minecraft:emerald", 2)),
				"20", List.of(GiftEntry.of("minecraft:gold_ingot", 1)));
		config.santa.cooldownMode = ChristmasConfig.CooldownMode.DAILY;
		config.santa.gifts = new ArrayList<>(List.of(GiftEntry.of("minecraft:diamond", 1)));
		FabricallyChristmas.setConfig(config);
		return config;
	}

	private static ServerPlayerEntity newPlayer(TestContext ctx) {
		UUID uuid = UUID.randomUUID();
		FakePlayer player = FakePlayer.get(ctx.getWorld(), new GameProfile(uuid, "elf_" + uuid.toString().substring(0, 8)));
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
		for (int i = 0; i < screen.getDisplay().size(); i++) list.add(screen.getDisplay().getStack(i).copy());
		return list;
	}

	private static int count(ServerPlayerEntity player, net.minecraft.item.Item item) {
		return player.getInventory().count(item);
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new GameTestException(message);
	}
}
