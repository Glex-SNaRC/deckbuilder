package core;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import model.ResourcePool;
import model.ResourceType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Central event log for the game.
 * Callers append entries with {@link #log(String)}.
 * The UI binds to {@link #getEntries()} via a ListChangeListener.
 */
public class GameLogger {

    private static final int MAX_ENTRIES = 200;

    private final ObservableList<String> entries = FXCollections.observableArrayList();

    public void log(String message) {
        entries.add(message);
        if (entries.size() > MAX_ENTRIES) {
            entries.remove(0);
        }
    }

    /** Live list — attach {@code ListChangeListener} in the UI. */
    public ObservableList<String> getEntries() { return entries; }

    // ── Static pool-delta helpers (used by DeckManager and TurnManager) ────────

    public static Map<ResourceType, Integer> snapshotPool(ResourcePool pool) {
        LinkedHashMap<ResourceType, Integer> snap = new LinkedHashMap<>();
        for (ResourceType rt : ResourceType.values()) {
            snap.put(rt, pool.get(rt));
        }
        return snap;
    }

    /** Returns a human-readable string of positive resource deltas, e.g. "+2 Еда, +1 Золото". */
    public static String poolDelta(Map<ResourceType, Integer> before, ResourcePool after) {
        StringJoiner sj = new StringJoiner(", ");
        for (ResourceType rt : ResourceType.values()) {
            int delta = after.get(rt) - before.getOrDefault(rt, 0);
            if (delta > 0) sj.add("+" + delta + "\u00a0" + rt.getDisplayName());
        }
        return sj.toString();
    }
}
