package model.effect;

import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;
import model.Card;
import zones.Zone;

import java.util.ArrayList;
import java.util.List;

/**
 * Building card effect that interacts with the player's land hand.
 *
 * <p>Two modes:
 * <ul>
 *   <li>{@code "per_land"} — give {@code amount} resource per matching land,
 *       discard ALL matching lands from landHand.</li>
 *   <li>{@code "check"} — if ≥1 matching land exists, give {@code amount} resource
 *       and discard ONE matching land from landHand.</li>
 * </ul>
 *
 * <p>{@code landType} values: "Plain", "Forest", "Mountain", "Wasteland", "any".
 * Land card ids follow the pattern "Type_N" (e.g. "Plain_0"), so the base type
 * is extracted by stripping the trailing "_N" suffix.
 *
 * <p>Requires {@code ctx.landHand()} — falls back silently if null (e.g. AI).
 */
public class LandSynergyEffect implements CardEffect {

    private final String       landType; // "Plain", "Forest", "Mountain", "Wasteland", "any"
    private final String       mode;     // "per_land" | "check"
    private final ResourceType resource;
    private final int          amount;

    public LandSynergyEffect(String landType, String mode, ResourceType resource, int amount) {
        this.landType = landType;
        this.mode     = mode;
        this.resource = resource;
        this.amount   = amount;
    }

    /** No-op — requires context. */
    @Override
    public void apply(ResourcePool pool) { /* no landHand context available */ }

    @Override
    public void applyWithContext(PlayContext ctx) {
        Zone landHand = ctx.landHand();
        if (landHand == null) return;

        List<Card> matching = matchingLands(landHand);
        if (matching.isEmpty()) return;

        if ("per_land".equals(mode)) {
            int count = matching.size();
            matching.forEach(c -> landHand.remove(c));
            ctx.pool().add(resource, amount * count);
        } else if ("check".equals(mode)) {
            landHand.remove(matching.get(0));
            ctx.pool().add(resource, amount);
        }
    }

    private List<Card> matchingLands(Zone zone) {
        List<Card> result = new ArrayList<>();
        for (Card c : zone.getCards()) {
            if ("any".equals(landType) || cardMatchesType(c, landType)) {
                result.add(c);
            }
        }
        return result;
    }

    /** Cards in landHand have ids like "Plain_0". Strip the _N suffix to get base type. */
    private static boolean cardMatchesType(Card c, String landType) {
        String id = c.getId();
        int underscore = id.lastIndexOf('_');
        String base = (underscore >= 0) ? id.substring(0, underscore) : id;
        return base.equalsIgnoreCase(landType);
    }

    @Override
    public String describe() {
        if ("per_land".equals(mode))
            return "+" + amount + " " + resource.getDisplayName()
                   + " за каждый " + landType + " (расходует все)";
        return "+" + amount + " " + resource.getDisplayName()
               + " если есть " + landType + " (расходует 1)";
    }
}
