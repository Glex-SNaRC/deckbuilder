package model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Immutable representation of a resource cost (buy or play).
 * An empty cost means "free".
 */
public final class Cost {

    private static final Cost FREE = new Cost(Collections.emptyMap());

    private final Map<ResourceType, Integer> amounts;

    public Cost(Map<ResourceType, Integer> amounts) {
        EnumMap<ResourceType, Integer> copy = new EnumMap<>(ResourceType.class);
        amounts.forEach((k, v) -> { if (v > 0) copy.put(k, v); });
        this.amounts = Collections.unmodifiableMap(copy);
    }

    /** Returns a shared "free / zero cost" instance. */
    public static Cost free() { return FREE; }

    public Map<ResourceType, Integer> getAmounts() { return amounts; }

    public boolean isEmpty() { return amounts.isEmpty(); }

    /** Human-readable, e.g. "2 Еды" or "1 Золото + 1 Еда". */
    @Override
    public String toString() {
        if (amounts.isEmpty()) return "Бесплатно";
        StringJoiner sj = new StringJoiner(" + ");
        amounts.forEach((r, n) -> sj.add(n + " " + r.getDisplayName()));
        return sj.toString();
    }
}
