package model.effect;

import model.Card;
import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;

import java.util.List;

/**
 * Conditional effect for Tribal-subclass cards.
 *
 * <p>Counts how many cards with the same {@code clan} value as the card being
 * played are in {@code playedThisTurn} (which already includes the current card).
 * A card with {@code clan = "all"} (e.g. Clan Chief) matches any clan.
 *
 * <p>Two modes:
 * <ul>
 *   <li>{@code "any"}      — triggers once if ≥ 2 same-clan cards are in play this turn
 *                            (i.e. at least one OTHER clan card was played before this one)
 *   <li>{@code "per_card"} — adds {@code amount} per each same-clan card in play this turn
 *                            (including the card itself)
 * </ul>
 *
 * JSON format:
 * <pre>
 * {"type": "TRIBAL_SYNERGY", "mode": "any",      "resource": "ATTACK", "amount": 1}
 * {"type": "TRIBAL_SYNERGY", "mode": "per_card", "resource": "ATTACK", "amount": 1}
 * </pre>
 */
public class TribalSynergyEffect implements CardEffect {

    private final String       mode;
    private final ResourceType resource;
    private final int          amount;

    public TribalSynergyEffect(String mode, ResourceType resource, int amount) {
        this.mode     = mode;
        this.resource = resource;
        this.amount   = amount;
    }

    @Override
    public void apply(ResourcePool pool) {
        // No context available — cannot check played cards; do nothing.
    }

    @Override
    public void applyWithContext(PlayContext ctx) {
        String clan = ctx.cardBeingPlayed().getClan();
        if (clan == null || clan.isEmpty()) return;

        int count = countSameClan(ctx.playedThisTurn(), clan);

        if ("any".equals(mode)) {
            if (count >= 2) ctx.pool().add(resource, amount);
        } else if ("per_card".equals(mode)) {
            if (count > 0) ctx.pool().add(resource, amount * count);
        }
    }

    /**
     * Count cards whose clan matches {@code clan}.
     * "all" matches everything (Clan Chief is allied to all clans).
     */
    private static int countSameClan(List<Card> cards, String clan) {
        int count = 0;
        for (Card c : cards) {
            String cc = c.getClan();
            if (cc != null && (cc.equals(clan) || "all".equals(cc))) {
                count++;
            }
        }
        return count;
    }

    @Override
    public String describe() {
        if ("any".equals(mode))
            return "Клан: +" + amount + " " + resource.getDisplayName() + " (если есть союзник)";
        return "Клан: +" + amount + " " + resource.getDisplayName() + " за каждого";
    }
}
