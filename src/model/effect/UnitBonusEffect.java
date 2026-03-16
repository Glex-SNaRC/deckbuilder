package model.effect;

import model.Card;
import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;

/**
 * Turn-wide buff from military buildings (Barracks, ArcheryRange, etc.).
 * On activation: gives retroactive bonus for matching units already played,
 * then registers itself as a buff so future unit plays also get the bonus.
 */
public class UnitBonusEffect implements CardEffect {

    private final String matchField;   // "cardClass" or "subclass"
    private final String matchValue;   // e.g. "Infantry", "Light"
    private final ResourceType resource;
    private final int amount;

    public UnitBonusEffect(String matchField, String matchValue,
                           ResourceType resource, int amount) {
        this.matchField = matchField;
        this.matchValue = matchValue;
        this.resource   = resource;
        this.amount     = amount;
    }

    @Override
    public void apply(ResourcePool pool) { /* needs context */ }

    @Override
    public void applyWithContext(PlayContext ctx) {
        // Retroactive: bonus for matching units already played this turn
        int count = 0;
        for (Card c : ctx.playedThisTurn()) {
            if (matches(c)) count++;
        }
        if (count > 0) ctx.pool().add(resource, amount * count);

        // Register buff for future plays this turn
        if (ctx.owner() != null) {
            try {
                var player = (core.PseudoPlayer) ctx.owner();
                player.addUnitBonusBuff(this);
            } catch (ClassCastException ignored) { }
        }
    }

    /** Check whether a card matches this buff's criteria. */
    public boolean matches(Card c) {
        if (!"Unit".equals(c.getType())) return false;
        String fieldValue = switch (matchField) {
            case "cardClass" -> c.getCardClass();
            case "subclass"  -> c.getSubclass();
            default -> null;
        };
        return matchValue.equals(fieldValue);
    }

    public ResourceType getResource() { return resource; }
    public int          getAmount()   { return amount; }

    @Override
    public String describe() {
        return "+" + amount + " " + resource.getDisplayName()
             + " за " + matchField + "=" + matchValue;
    }
}
