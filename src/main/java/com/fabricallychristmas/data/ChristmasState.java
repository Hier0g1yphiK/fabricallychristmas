package com.fabricallychristmas.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-player progress, saved inside the world folder (data/fabricallychristmas.dat)
 * so it survives restarts and travels with the world.
 */
public class ChristmasState extends PersistentState {
	private static final String ID = "fabricallychristmas";

	/** player -> opened windows, stored as "year-month-day" so the calendar resets every year. */
	private final Map<UUID, Set<String>> openedWindows = new HashMap<>();
	/** player -> epoch millis of their last Santa gift. */
	private final Map<UUID, Long> lastSantaGift = new HashMap<>();

	public static ChristmasState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager()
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

	// ---------------------------------------------------------------- nbt

	@Override
	public NbtCompound writeNbt(NbtCompound nbt) {
		NbtCompound advent = new NbtCompound();
		openedWindows.forEach((uuid, set) -> {
			NbtList list = new NbtList();
			set.forEach(key -> list.add(NbtString.of(key)));
			advent.put(uuid.toString(), list);
		});
		nbt.put("advent", advent);

		NbtCompound santa = new NbtCompound();
		lastSantaGift.forEach((uuid, time) -> santa.putLong(uuid.toString(), time));
		nbt.put("santa", santa);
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
