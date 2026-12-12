package com.fabricallychristmas.data;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/**
 * Per-player progress, saved inside the world folder (data/fabricallychristmas.dat) so it survives
 * restarts and travels with the world.
 */
public class ChristmasState extends PersistentState {
  private static final String ID = "fabricallychristmas";

  /** player -> opened windows, stored as "year-month-day" so the calendar resets every year. */
  private final Map<UUID, Set<String>> openedWindows = new HashMap<>();

  /** player -> epoch millis of their last Santa gift. */
  private final Map<UUID, Long> lastSantaGift = new HashMap<>();

  /** Hidden hunt presents, keyed by "dimension x y z". */
  private final Set<String> huntPresents = new LinkedHashSet<>();

  /** player -> hunt presents they have found. */
  private final Map<UUID, Set<String>> huntFound = new HashMap<>();

  /** player -> hunt gifts they have received (see HuntGifts.keysOf). */
  private final Map<UUID, Set<String>> huntGiftsReceived = new HashMap<>();

  /** players who already got the "found them all" reward. */
  private final Set<UUID> huntCompleted = new HashSet<>();

  public static ChristmasState get(MinecraftServer server) {
    return server
        .getOverworld()
        .getPersistentStateManager()
        .getOrCreate(ChristmasState::fromNbt, ChristmasState::new, ID);
  }

  // ---------------------------------------------------------------- advent

  public boolean hasOpened(UUID player, String windowKey) {
    Set<String> set = openedWindows.get(player);
    return set != null && set.contains(windowKey);
  }

  public void markOpened(UUID player, String windowKey) {
    openedWindows.computeIfAbsent(player, k -> new HashSet<>()).add(windowKey);
    markDirty();
  }

  /** Resets one window, or every window if {@code windowKey} is null. */
  public void resetAdvent(UUID player, String windowKey) {
    if (windowKey == null) {
      openedWindows.remove(player);
    } else {
      Set<String> set = openedWindows.get(player);
      if (set != null) set.remove(windowKey);
    }
    markDirty();
  }

  // ---------------------------------------------------------------- santa

  public Long getLastSantaGift(UUID player) {
    return lastSantaGift.get(player);
  }

  public void setLastSantaGift(UUID player, long millis) {
    lastSantaGift.put(player, millis);
    markDirty();
  }

  public void resetSanta(UUID player) {
    lastSantaGift.remove(player);
    markDirty();
  }

  // ---------------------------------------------------------------- present hunt

  public Set<String> getHuntPresents() {
    return Collections.unmodifiableSet(huntPresents);
  }

  public boolean isHuntPresent(String key) {
    return huntPresents.contains(key);
  }

  public boolean addHuntPresent(String key) {
    boolean added = huntPresents.add(key);
    if (added) markDirty();
    return added;
  }

  public boolean removeHuntPresent(String key) {
    boolean removed = huntPresents.remove(key);
    if (removed) markDirty();
    return removed;
  }

  public boolean hasFound(UUID player, String key) {
    Set<String> set = huntFound.get(player);
    return set != null && set.contains(key);
  }

  public void markFound(UUID player, String key) {
    huntFound.computeIfAbsent(player, k -> new HashSet<>()).add(key);
    markDirty();
  }

  /** How many of the presents that currently exist this player has found. */
  public int foundCount(UUID player) {
    Set<String> set = huntFound.get(player);
    if (set == null) return 0;
    int n = 0;
    for (String key : set) if (huntPresents.contains(key)) n++;
    return n;
  }

  public Map<UUID, Integer> huntScores() {
    Map<UUID, Integer> scores = new HashMap<>();
    for (UUID player : huntFound.keySet()) {
      int n = foundCount(player);
      if (n > 0) scores.put(player, n);
    }
    return scores;
  }

  public Set<String> getHuntGiftsReceived(UUID player) {
    Set<String> set = huntGiftsReceived.get(player);
    return set == null ? Set.of() : Collections.unmodifiableSet(set);
  }

  public void markHuntGiftReceived(UUID player, String giftKey) {
    huntGiftsReceived.computeIfAbsent(player, k -> new HashSet<>()).add(giftKey);
    markDirty();
  }

  public boolean hasCompletedHunt(UUID player) {
    return huntCompleted.contains(player);
  }

  public void markHuntCompleted(UUID player) {
    huntCompleted.add(player);
    markDirty();
  }

  public void resetHunt(UUID player) {
    huntFound.remove(player);
    huntGiftsReceived.remove(player);
    huntCompleted.remove(player);
    markDirty();
  }

  // ---------------------------------------------------------------- nbt

  @Override
  public NbtCompound writeNbt(NbtCompound nbt) {
    NbtCompound advent = new NbtCompound();
    openedWindows.forEach(
        (uuid, set) -> {
          NbtList list = new NbtList();
          set.forEach(key -> list.add(NbtString.of(key)));
          advent.put(uuid.toString(), list);
        });
    nbt.put("advent", advent);

    NbtCompound santa = new NbtCompound();
    lastSantaGift.forEach((uuid, time) -> santa.putLong(uuid.toString(), time));
    nbt.put("santa", santa);

    NbtCompound hunt = new NbtCompound();
    NbtList presents = new NbtList();
    huntPresents.forEach(key -> presents.add(NbtString.of(key)));
    hunt.put("presents", presents);
    NbtCompound found = new NbtCompound();
    huntFound.forEach(
        (uuid, set) -> {
          NbtList list = new NbtList();
          set.forEach(key -> list.add(NbtString.of(key)));
          found.put(uuid.toString(), list);
        });
    hunt.put("found", found);
    NbtCompound gifts = new NbtCompound();
    huntGiftsReceived.forEach(
        (uuid, set) -> {
          NbtList list = new NbtList();
          set.forEach(key -> list.add(NbtString.of(key)));
          gifts.put(uuid.toString(), list);
        });
    hunt.put("giftsReceived", gifts);
    NbtList completed = new NbtList();
    huntCompleted.forEach(uuid -> completed.add(NbtString.of(uuid.toString())));
    hunt.put("completed", completed);
    nbt.put("hunt", hunt);
    return nbt;
  }

  public static ChristmasState fromNbt(NbtCompound nbt) {
    ChristmasState state = new ChristmasState();
    NbtCompound advent = nbt.getCompound("advent");
    for (String key : advent.getKeys()) {
      UUID uuid = parse(key);
      if (uuid == null) continue;
      NbtList list = advent.getList(key, NbtElement.STRING_TYPE);
      Set<String> set = new HashSet<>();
      for (int i = 0; i < list.size(); i++) set.add(list.getString(i));
      state.openedWindows.put(uuid, set);
    }
    NbtCompound santa = nbt.getCompound("santa");
    for (String key : santa.getKeys()) {
      UUID uuid = parse(key);
      if (uuid != null) state.lastSantaGift.put(uuid, santa.getLong(key));
    }

    NbtCompound hunt = nbt.getCompound("hunt");
    NbtList presents = hunt.getList("presents", NbtElement.STRING_TYPE);
    for (int i = 0; i < presents.size(); i++) state.huntPresents.add(presents.getString(i));
    NbtCompound found = hunt.getCompound("found");
    for (String key : found.getKeys()) {
      UUID uuid = parse(key);
      if (uuid == null) continue;
      NbtList list = found.getList(key, NbtElement.STRING_TYPE);
      Set<String> set = new HashSet<>();
      for (int i = 0; i < list.size(); i++) set.add(list.getString(i));
      state.huntFound.put(uuid, set);
    }
    NbtCompound gifts = hunt.getCompound("giftsReceived");
    for (String key : gifts.getKeys()) {
      UUID uuid = parse(key);
      if (uuid == null) continue;
      NbtList list = gifts.getList(key, NbtElement.STRING_TYPE);
      Set<String> set = new HashSet<>();
      for (int i = 0; i < list.size(); i++) set.add(list.getString(i));
      state.huntGiftsReceived.put(uuid, set);
    }
    NbtList completed = hunt.getList("completed", NbtElement.STRING_TYPE);
    for (int i = 0; i < completed.size(); i++) {
      UUID uuid = parse(completed.getString(i));
      if (uuid != null) state.huntCompleted.add(uuid);
    }
    return state;
  }

  private static UUID parse(String s) {
    try {
      return UUID.fromString(s);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
