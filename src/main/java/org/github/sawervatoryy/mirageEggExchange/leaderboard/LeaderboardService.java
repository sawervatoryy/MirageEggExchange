package org.github.sawervatoryy.mirageEggExchange.leaderboard;

import org.github.sawervatoryy.mirageEggExchange.storage.PlayerStats;
import org.github.sawervatoryy.mirageEggExchange.storage.StorageManager;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Кэш топа: меню и плейсхолдеры никогда не обращаются к базе. */
public final class LeaderboardService {

    private record Snapshot(List<PlayerStats> sorted, Map<UUID, Integer> places) {
    }

    private final StorageManager storage;
    private volatile Snapshot snapshot = new Snapshot(List.of(), Map.of());
    private volatile boolean sortByPoints;

    public LeaderboardService(StorageManager storage) {
        this.storage = storage;
    }

    public void sortByPoints(boolean value) {
        this.sortByPoints = value;
    }

    public void refresh() {
        storage.loadAll().thenAccept(all -> {
            Comparator<PlayerStats> comparator = sortByPoints
                    ? Comparator.comparingLong(PlayerStats::points)
                    : Comparator.comparingLong(PlayerStats::eggs);
            List<PlayerStats> sorted = all.stream()
                    .sorted(comparator.reversed().thenComparing(PlayerStats::name))
                    .toList();
            Map<UUID, Integer> places = new HashMap<>();
            for (int i = 0; i < sorted.size(); i++) {
                places.put(sorted.get(i).uuid(), i + 1);
            }
            snapshot = new Snapshot(sorted, Map.copyOf(places));
        });
    }

    public List<PlayerStats> top(int limit) {
        List<PlayerStats> sorted = snapshot.sorted();
        return sorted.subList(0, Math.min(limit, sorted.size()));
    }

    /** Место игрока, 0 — ещё не участвовал. */
    public int place(UUID uuid) {
        return snapshot.places().getOrDefault(uuid, 0);
    }
}
