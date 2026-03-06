package model;

import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;

import java.util.EnumMap;

/**
 * Holds the player's accumulated resources for the current turn.
 *
 * Backed by a JavaFX {@link ObservableMap} so the UI can bind labels
 * via {@code MapChangeListener} and update automatically.
 *
 * All resources start at 0 and are reset between turns via {@link #reset()}.
 */
public class ResourcePool {

    private final ObservableMap<ResourceType, Integer> resources;

    public ResourcePool() {
        EnumMap<ResourceType, Integer> map = new EnumMap<>(ResourceType.class);
        for (ResourceType t : ResourceType.values()) map.put(t, 0);
        resources = FXCollections.observableMap(map);
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    /** Current amount of the given resource (always ≥ 0). */
    public int get(ResourceType type) {
        return resources.getOrDefault(type, 0);
    }

    /** Returns true iff the pool can pay the full cost. */
    public boolean canAfford(Cost cost) {
        for (var entry : cost.getAmounts().entrySet()) {
            if (get(entry.getKey()) < entry.getValue()) return false;
        }
        return true;
    }

    // ── Mutations ─────────────────────────────────────────────────────────────

    /**
     * Add (or subtract if negative) {@code amount} of a resource.
     * The result is clamped to 0 — resources cannot go below zero.
     */
    public void add(ResourceType type, int amount) {
        int newVal = Math.max(0, get(type) + amount);
        resources.put(type, newVal);
    }

    /**
     * Deduct the cost from the pool.
     * Call {@link #canAfford(Cost)} first to avoid underflow.
     */
    public void deduct(Cost cost) {
        cost.getAmounts().forEach((type, amount) -> add(type, -amount));
    }

    /** Reset per-turn resources to zero; GOLD, LABOR and CONTROL persist between turns. */
    public void reset() {
        for (ResourceType t : ResourceType.values()) {
            if (t != ResourceType.GOLD && t != ResourceType.LABOR && t != ResourceType.CONTROL) {
                resources.put(t, 0);
            }
        }
    }

    /** The live observable map — attach {@code MapChangeListener} in the UI. */
    public ObservableMap<ResourceType, Integer> getObservable() {
        return resources;
    }
}
