package com.fabricallychristmas.santa;

import com.fabricallychristmas.FabricallyChristmas;
import com.fabricallychristmas.Gifts;
import com.fabricallychristmas.config.ChristmasConfig;
import com.fabricallychristmas.config.GiftEntry;
import com.fabricallychristmas.data.ChristmasState;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Santa is an ordinary vanilla entity marked with a scoreboard tag, so vanilla clients see it
 * normally. Right-clicks on tagged entities are intercepted server-side.
 */
public final class Santa {
  public static final String TAG = "fabricallychristmas_santa";

  /**
   * Debounce: a single right-click can arrive as several packets (interact_at + interact, both
   * hands).
   */
  private static final Map<UUID, Integer> lastInteractTick = new HashMap<>();

  private Santa() {}

  public static void register() {
    UseEntityCallback.EVENT.register(
        (player, world, hand, entity, hitResult) -> {
          if (world.isClient || !isSanta(entity)) return ActionResult.PASS;
          // Always swallow the interaction so armour stands/villagers don't do their vanilla thing.
          if (hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity serverPlayer))
            return ActionResult.SUCCESS;

          int now = serverPlayer.getServer().getTicks();
          Integer last = lastInteractTick.get(player.getUuid());
          if (last != null && now - last < 10) return ActionResult.SUCCESS;
          lastInteractTick.put(player.getUuid(), now);

          interact(serverPlayer, entity);
          return ActionResult.SUCCESS;
        });

    // Nobody can punch Santa to death. Admins remove him with /santa remove.
    AttackEntityCallback.EVENT.register(
        (player, world, hand, entity, hitResult) ->
            !world.isClient && isSanta(entity) ? ActionResult.FAIL : ActionResult.PASS);
  }

  public static boolean isSanta(Entity entity) {
    return entity.getCommandTags().contains(TAG);
  }

  // ---------------------------------------------------------------- gifting

  /** What happened when a player asked Santa for a present. */
  public enum GiftResult {
    GIVEN,
    ON_COOLDOWN,
    CLOSED,
    NO_GIFTS
  }

  public static GiftResult interact(ServerPlayerEntity player, Entity santaEntity) {
    ChristmasConfig config = FabricallyChristmas.config();
    ChristmasConfig.Santa cfg = config.santa;
    LocalDate today = config.today();

    if (!cfg.enabled
        || (cfg.onlyDuringAdventMonth && today.getMonthValue() != config.advent.month)) {
      say(player, cfg.closedMessage, null);
      return GiftResult.CLOSED;
    }

    ChristmasState state = ChristmasState.get(player.getServer());
    long nowMillis = config.nowMillis();
    String when =
        SantaCooldown.remaining(
            cfg.cooldownMode,
            cfg.cooldownMinutes,
            state.getLastSantaGift(player.getUuid()),
            nowMillis,
            config.zone());
    if (when != null) {
      say(player, cfg.cooldownMessage, when);
      player.playSound(SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.NEUTRAL, 0.8f, 0.8f);
      return GiftResult.ON_COOLDOWN;
    }

    GiftEntry gift = Gifts.pickWeighted(cfg.gifts, player.getRandom());
    if (gift == null) {
      FabricallyChristmas.LOGGER.warn("Santa has no gifts configured");
      return GiftResult.NO_GIFTS;
    }
    state.setLastSantaGift(player.getUuid(), nowMillis);
    say(player, cfg.giftMessage, null);
    Text received = Gifts.giveOne(player, gift);
    if (received != null) {
      player.sendMessage(Text.literal("§aYou received: ").append(received), false);
    }

    player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.NEUTRAL, 0.7f, 1.2f);
    player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.NEUTRAL, 1.0f, 1.0f);
    if (santaEntity.getWorld() instanceof ServerWorld world) {
      world.spawnParticles(
          ParticleTypes.SNOWFLAKE,
          santaEntity.getX(),
          santaEntity.getY() + 1.5,
          santaEntity.getZ(),
          30,
          0.5,
          0.6,
          0.5,
          0.02);
      world.spawnParticles(
          ParticleTypes.HAPPY_VILLAGER,
          santaEntity.getX(),
          santaEntity.getY() + 1.0,
          santaEntity.getZ(),
          10,
          0.6,
          0.6,
          0.6,
          0.0);
    }
    return GiftResult.GIVEN;
  }

  private static void say(ServerPlayerEntity player, String template, String when) {
    ChristmasConfig.Santa cfg = FabricallyChristmas.config().santa;
    String msg =
        template
            .replace("%player%", player.getGameProfile().getName())
            .replace("%santa%", cfg.name)
            .replace("%when%", when == null ? "" : when);
    player.sendMessage(Gifts.color(msg), false);
  }

  // ---------------------------------------------------------------- placing / removing

  /** Spawns a Santa at the player's feet, facing them. Returns null and logs on failure. */
  public static Entity place(ServerPlayerEntity player) throws Exception {
    ChristmasConfig.Santa cfg = FabricallyChristmas.config().santa;
    ServerWorld world = player.getServerWorld();
    NbtCompound nbt =
        StringNbtReader.parse(
            cfg.entityNbt == null || cfg.entityNbt.isBlank() ? "{}" : cfg.entityNbt);
    nbt.putString("id", cfg.entityType);

    Vec3d pos = player.getPos();
    float yaw = player.getYaw() + 180f; // turn round to face whoever placed him
    Entity entity =
        EntityType.loadEntityWithPassengers(
            nbt,
            world,
            e -> {
              e.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0f);
              return e;
            });
    if (entity == null)
      throw new IllegalArgumentException("Unknown entity type '" + cfg.entityType + "'");

    entity.addCommandTag(TAG);
    entity.setInvulnerable(true);
    entity.setHeadYaw(yaw);
    entity.setBodyYaw(yaw);
    if (entity instanceof MobEntity mob) {
      mob.setPersistent();
      mob.setAiDisabled(true);
    }
    if (!world.spawnNewEntityAndPassengers(entity)) {
      throw new IllegalStateException("Could not spawn Santa (duplicate UUID in the NBT?)");
    }
    return entity;
  }

  /** Removes the nearest Santa within {@code radius} blocks. Returns true if one was removed. */
  public static boolean removeNearest(ServerPlayerEntity player, double radius) {
    ServerWorld world = player.getServerWorld();
    Box box = player.getBoundingBox().expand(radius);
    List<Entity> found = world.getOtherEntities(player, box, Santa::isSanta);
    return found.stream()
        .min(Comparator.comparingDouble(e -> e.squaredDistanceTo(player)))
        .map(
            e -> {
              e.discard();
              return true;
            })
        .orElse(false);
  }
}
