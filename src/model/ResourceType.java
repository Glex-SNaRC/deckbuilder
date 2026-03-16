package model;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * A game resource type loaded from {@code resource_types.json}.
 *
 * <p>Unlike an enum, new resource types can be added by editing the JSON file
 * alone — no code changes required.  Call {@link #loadFromJson(String)} once
 * at startup before any other code touches resource types.
 *
 * <p>Convenience constants ({@code FOOD}, {@code GOLD}, …) are populated
 * during loading so that existing code can still write
 * {@code ResourceType.ATTACK}.
 */
public final class ResourceType {

    // ── Registry ───────────────────────────────────────────────────────────────

    private static final Map<String, ResourceType> REGISTRY = new LinkedHashMap<>();

    // ── Convenience constants (populated by loadFromJson) ──────────────────────

    public static ResourceType FOOD;
    public static ResourceType GOLD;
    public static ResourceType ATTACK;
    public static ResourceType LABOR;
    public static ResourceType THEFT;
    public static ResourceType CONTROL;
    public static ResourceType DEFENSE;

    // ── Instance fields ────────────────────────────────────────────────────────

    private final String id;
    private String  displayName;
    private String  color;
    private boolean canBeTribute;
    private boolean persists;
    private List<String> patterns;

    private ResourceType(String id) {
        this.id = id;
    }

    // ── Loading ────────────────────────────────────────────────────────────────

    /** Load all resource types from a JSON array file. Must be called once at startup. */
    @SuppressWarnings("unchecked")
    public static void loadFromJson(String path) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        List<Map<String, Object>> list = mapper.readValue(
            new File(path),
            new TypeReference<List<Map<String, Object>>>() {}
        );

        REGISTRY.clear();

        for (Map<String, Object> entry : list) {
            String id = ((String) entry.get("id")).toUpperCase();
            ResourceType rt = new ResourceType(id);
            rt.displayName  = (String)  entry.get("displayName");
            rt.color        = (String)  entry.get("color");
            rt.canBeTribute = Boolean.TRUE.equals(entry.get("canBeTribute"));
            rt.persists     = Boolean.TRUE.equals(entry.get("persists"));

            Object pats = entry.get("patterns");
            rt.patterns = pats instanceof List ? (List<String>) pats : List.of();

            REGISTRY.put(id, rt);
        }

        // Populate convenience constants
        FOOD    = REGISTRY.get("FOOD");
        GOLD    = REGISTRY.get("GOLD");
        ATTACK  = REGISTRY.get("ATTACK");
        LABOR   = REGISTRY.get("LABOR");
        THEFT   = REGISTRY.get("THEFT");
        CONTROL = REGISTRY.get("CONTROL");
        DEFENSE = REGISTRY.get("DEFENSE");
    }

    // ── Registry queries ───────────────────────────────────────────────────────

    /** Look up a resource type by its id (case-insensitive). */
    public static ResourceType get(String id) {
        return REGISTRY.get(id.toUpperCase());
    }

    /** All registered resource types, in definition order. */
    public static Collection<ResourceType> values() {
        return Collections.unmodifiableCollection(REGISTRY.values());
    }

    // ── Accessors ──────────────────────────────────────────────────────────────

    /** The upper-case identifier, e.g. {@code "FOOD"}. */
    public String  name()              { return id; }
    public String  getDisplayName()    { return displayName; }
    public String  getColor()          { return color; }
    public boolean isCanBeTribute()    { return canBeTribute; }
    public boolean isPersists()        { return persists; }
    public List<String> getPatterns()  { return patterns; }

    // ── Object identity ────────────────────────────────────────────────────────

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ResourceType that)) return false;
        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id;
    }
}
