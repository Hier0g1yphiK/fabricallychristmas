package com.fabricallychristmas.hunt;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.PresentLook;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.data.ChristmasState;
import com.google.common.base.Splitter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Presents hidden around the world. Any block can be registered as a present; players right-click
 * each one once to claim a gift. All state is server-side, so vanilla clients just see a block.
 */
public final class PresentHunt {
  private static final Map<UUID, Integer> lastInteractTick = new HashMap<>();

  private PresentHunt() {}

  public enum FindResult {
    FOUND,
    ALREADY_FOUND,
    COMPLETED,
    DISABLED,
    NOT_A_PRESENT
  }

  public static void register() {
    UseBlockCallback.EVENT.register(
        (player, world, hand, hit) -> {
          if (world.isClient || !(player instanceof ServerPlayerEntity serverPlayer))
            return ActionResult.PASS;
          String key = keyOf(world, hit.getBlockPos());
          if (!ChristmasState.get(serverPlayer.getServer()).isHuntPresent(key))
            return ActionResult.PASS;
          // Swallow every click on a present: no opening shulker boxes, no placing blocks against
          // it.
          if (hand != Hand.MAIN_HAND) return ActionResult.SUCCESS;
          int now = serverPlayer.getServer().getTicks();
          Integer last = lastInteractTick.get(player.getUuid());
          if (last != null && now - last < 10) return ActionResult.SUCCESS;
          lastInteractTick.put(player.getUuid(), now);
          find(serverPlayer, key);
          return ActionResult.SUCCESS;
        });

    PlayerBlockBreakEvents.BEFORE.register(
        (world, player, pos, state, blockEntity) -> {
          if (world.isClient || world.getServer() == null) return true;
          ChristmasState data = ChristmasState.get(world.getServer());
          String key = keyOf(world, pos);
          if (!data.isHuntPresent(key)) return true;
          if (canManage(player)) {
            data.removeHuntPresent(key);
            player.sendMessage(
                Text.literal("Removed a hidden present.").formatted(Formatting.YELLOW), false);
            return true;
          }
          return false;
        });

    ServerTickEvents.END_SERVER_TICK.register(PresentHunt::sparkle);
  }

  /** Ops in creative mode can break presents (which also removes them from the hunt). */
  private static boolean canManage(PlayerEntity player) {
    return player.isCreative() && player.hasPermissionLevel(2);
  }

  public static String keyOf(World world, BlockPos pos) {
    return world.getRegistryKey().getValue()
        + " "
        + pos.getX()
        + " "
        + pos.getY()
        + " "
        + pos.getZ();
  }

  // ---------------------------------------------------------------- admin

  /** Places a present block and registers it. */
  public static boolean place(ServerWorld world, BlockPos pos, float yaw) {
    if (!PresentLook.placeBlock(world, pos, yaw)) return false;
    ChristmasState.get(world.getServer()).addHuntPresent(keyOf(world, pos));
    return true;
  }

  /** Registers an existing block as a present. Returns false if it already was one. */
  public static boolean add(ServerWorld world, BlockPos pos) {
    return ChristmasState.get(world.getServer()).addHuntPresent(keyOf(world, pos));
  }

  /** Unregisters a present. The block itself is left in place. */
  public static boolean remove(ServerWorld world, BlockPos pos) {
    return ChristmasState.get(world.getServer()).removeHuntPresent(keyOf(world, pos));
  }

  // ---------------------------------------------------------------- finding

  public static FindResult find(ServerPlayerEntity player, String key) {
    ChristmasConfig config = FabricallyChristmas.config();
    ChristmasState state = ChristmasState.get(player.getServer());
    if (!state.isHuntPresent(key)) return FindResult.NOT_A_PRESENT;
    if (!config.hunt.enabled) {
      player.sendMessage(
          Text.literal("The present hunt isn't running right now.").formatted(Formatting.GRAY),
          true);
      return FindResult.DISABLED;
    }

    int total = state.getHuntPresents().size();
    if (state.hasFound(player.getUuid(), key)) {
      player.sendMessage(
          format(
              config.hunt.alreadyFoundMessage, player, state.foundCount(player.getUuid()), total),
          true);
      return FindResult.ALREADY_FOUND;
    }

    state.markFound(player.getUuid(), key);
    int found = state.foundCount(player.getUuid());
    player.sendMessage(format(config.hunt.foundMessage, player, found, total), false);
    HuntGifts.Pick pick =
        HuntGifts.pick(
            config.hunt.gifts, state.getHuntGiftsReceived(player.getUuid()), player.getRandom());
    if (pick != null) {
      state.markHuntGiftReceived(player.getUuid(), pick.key());
      Text received = Gifts.giveOne(player, pick.gift());
      if (received != null)
        player.sendMessage(Text.literal("§aYou received: ").append(received), false);
    }
    player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.6f, 1.6f);
    player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), SoundCategory.PLAYERS, 1.0f, 1.2f);
    celebrate(player, key);

    if (found >= total && !state.hasCompletedHunt(player.getUuid())) {
      state.markHuntCompleted(player.getUuid());
      if (!config.hunt.completionGifts.isEmpty()) {
        Text bonus = Gifts.give(player, config.hunt.completionGifts);
        player.sendMessage(Text.literal("§6★ You found them all! Bonus: ").append(bonus), false);
      }
      player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.0f);
      if (config.hunt.completeBroadcast != null && !config.hunt.completeBroadcast.isBlank()) {
        player
            .getServer()
            .getPlayerManager()
            .broadcast(format(config.hunt.completeBroadcast, player, found, total), false);
      }
      return FindResult.COMPLETED;
    }
    return FindResult.FOUND;
  }

  private static void celebrate(ServerPlayerEntity player, String key) {
    BlockPos pos = parsePos(key);
    if (pos == null) return;
    player
        .getServerWorld()
        .spawnParticles(
            ParticleTypes.HAPPY_VILLAGER,
            pos.getX() + 0.5,
            pos.getY() + 0.8,
            pos.getZ() + 0.5,
            12,
            0.4,
            0.4,
            0.4,
            0.0);
  }

  private static Text format(String template, ServerPlayerEntity player, int found, int total) {
    return Gifts.color(
        template
            .replace("%player%", player.getGameProfile().getName())
            .replace("%found%", String.valueOf(found))
            .replace("%total%", String.valueOf(total)));
  }

  // ---------------------------------------------------------------- sparkles

  /** Every two seconds, players near a present they haven't found see a few sparkles on it. */
  private static void sparkle(MinecraftServer server) {
    if (server.getTicks() % 40 != 0) return;
    ChristmasConfig config = FabricallyChristmas.config();
    if (config == null || !config.hunt.enabled || !config.hunt.sparkle) return;
    ChristmasState state = ChristmasState.get(server);
    if (state.getHuntPresents().isEmpty()) return;

    for (ServerWorld world : server.getWorlds()) {
      String dim = world.getRegistryKey().getValue().toString();
      for (ServerPlayerEntity player : world.getPlayers()) {
        for (String key : state.getHuntPresents()) {
          if (!key.startsWith(dim + " ")) continue;
          BlockPos pos = parsePos(key);
          if (pos == null
              || player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                  > 24 * 24) continue;
          if (state.hasFound(player.getUuid(), key)) continue;
          world.spawnParticles(
              player,
              ParticleTypes.END_ROD,
              false,
              pos.getX() + 0.5,
              pos.getY() + 0.7,
              pos.getZ() + 0.5,
              3,
              0.3,
              0.3,
              0.3,
              0.01);
        }
      }
    }
  }

  /** "minecraft:overworld 1 64 -3" -> BlockPos(1, 64, -3). */
  public static BlockPos parsePos(String key) {
    List<String> parts = Splitter.on(' ').splitToList(key);
    if (parts.size() != 4) return null;
    try {
      return new BlockPos(
          Integer.parseInt(parts.get(1)),
          Integer.parseInt(parts.get(2)),
          Integer.parseInt(parts.get(3)));
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
