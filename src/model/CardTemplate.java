package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import model.effect.AddEffect;
import model.effect.CardEffect;
import model.effect.ClassSynergyEffect;
import model.effect.ConvertEffect;
import model.effect.LandSynergyEffect;
import model.effect.ThresholdEffect;
import model.effect.TravelerCountEffect;
import model.effect.TravelerSupplyEffect;
import model.effect.TribalSynergyEffect;
import model.effect.UnitBonusEffect;
import model.effect.UnreliableEffect;
import model.effect.WeaponsmithEffect;

import java.util.*;

/**
 * Mirrors one entry in cards.json.
 * Jackson deserializes into this class via public fields.
 * Call {@link #toCard(int)} to create a Card instance (copy).
 *
 * JSON format:
 * <pre>
 * {
 *   "id": "kholop",
 *   "name": "Холоп",
 *   "buyCost":  {"FOOD": 1},
 *   "playCost": {},
 *   "type": "Unit",
 *   "description": "+1 Еда",
 *   "color": "#2d1800",
 *   "count": 3,
 *   "effects": [
 *     {"type": "ADD", "resource": "FOOD", "amount": 1}
 *   ]
 * }
 * </pre>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class CardTemplate {

    public String id;
    public String name;
    public String type;
    public String description;
    public String imagePath;
    public String color;
    public int    count     = 1;
    public int    rank      = 1;
    public String cardClass;
    public String subclass;
    public String clan;
    public boolean traveler;
    public boolean mercenary;
    public boolean growth;
    public int    supply    = 0;
    public String onBuyCardId;

    /** Map from ResourceType name (e.g. "FOOD") to amount. Null = free. */
    public Map<String, Integer> buyCost;
    public Map<String, Integer> playCost;
    /** Map from land base-id (e.g. "Plain") to required count. Used for building purchase. */
    public Map<String, Integer> landBuyCost;

    /**
     * Raw effect descriptors from JSON.
     * Each map has at least a "type" key ("ADD" or "CONVERT").
     */
    public List<Map<String, Object>> effects;

    // ── Factory ───────────────────────────────────────────────────────────────

    public Card toCard(int copyIndex) {
        return toCard(copyIndex, null);
    }

    /**
     * Create a Card with an overridden clan name.
     * Used when building clan-member decks where the same template is reused
     * for multiple clans, each needing a distinct {@code clan} value.
     *
     * @param clanOverride if non-null, replaces the template's own {@code clan} field
     */
    public Card toCard(int copyIndex, String clanOverride) {
        String effectiveClan = (clanOverride != null) ? clanOverride : clan;
        String effectiveId   = (clanOverride != null)
                ? id + "_" + clanOverride + "_" + copyIndex
                : id + "_" + copyIndex;
        return new Card(
            effectiveId,
            name,
            parseCost(buyCost),
            parseCost(playCost),
            type,
            description,
            imagePath,
            color,
            parseEffects(effects),
            rank,
            cardClass,
            subclass,
            effectiveClan,
            landBuyCost,
            traveler,
            mercenary,
            growth,
            supply
        );
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static Cost parseCost(Map<String, Integer> raw) {
        if (raw == null || raw.isEmpty()) return Cost.free();
        Map<ResourceType, Integer> map = new LinkedHashMap<>();
        raw.forEach((key, val) -> map.put(ResourceType.get(key.toUpperCase()), val));
        return new Cost(map);
    }

    private static List<CardEffect> parseEffects(List<Map<String, Object>> raw) {
        if (raw == null) return Collections.emptyList();
        List<CardEffect> result = new ArrayList<>();
        for (Map<String, Object> m : raw) {
            result.add(parseEffect(m));
        }
        return result;
    }

    private static CardEffect parseEffect(Map<String, Object> m) {
        String type = ((String) m.get("type")).toUpperCase();
        switch (type) {
            case "ADD": {
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new AddEffect(res, amount);
            }
            case "CONVERT": {
                ResourceType from = ResourceType.get(
                    ((String) m.get("from")).toUpperCase());
                int per = ((Number) m.get("per")).intValue();
                ResourceType to = ResourceType.get(
                    ((String) m.get("to")).toUpperCase());
                int produce = ((Number) m.get("produce")).intValue();
                return new ConvertEffect(from, per, to, produce);
            }
            case "UNRELIABLE": {
                int pct = ((Number) m.get("chance")).intValue();
                @SuppressWarnings("unchecked")
                CardEffect inner = parseEffect((Map<String, Object>) m.get("effect"));
                return new UnreliableEffect(inner, pct / 100.0);
            }
            case "CLASS_SYNERGY": {
                String requiresTag = (String) m.get("requiresTag");
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new ClassSynergyEffect(requiresTag, res, amount);
            }
            case "TRIBAL_SYNERGY": {
                String mode = (String) m.get("mode");
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new TribalSynergyEffect(mode, res, amount);
            }
            case "THRESHOLD": {
                int threshold = ((Number) m.get("threshold")).intValue();
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new ThresholdEffect(threshold, res, amount);
            }
            case "LAND_SYNERGY": {
                String landType = (String) m.get("landType");
                String mode = (String) m.get("mode");
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new LandSynergyEffect(landType, mode, res, amount);
            }
            case "UNIT_BONUS": {
                String matchField = (String) m.get("matchField");
                String matchValue = (String) m.get("matchValue");
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new UnitBonusEffect(matchField, matchValue, res, amount);
            }
            case "WEAPONSMITH":
                return new WeaponsmithEffect();
            case "TRAVELER_SUPPLY":
                return new TravelerSupplyEffect();
            case "TRAVELER_COUNT": {
                ResourceType res = ResourceType.get(
                    ((String) m.get("resource")).toUpperCase());
                int amount = ((Number) m.get("amount")).intValue();
                return new TravelerCountEffect(res, amount);
            }
            default:
                throw new IllegalArgumentException("Unknown effect type: " + type);
        }
    }
}
