package model.effect;

import model.Card;
import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;

/**
 * Gives resources based on the total number of Traveler cards
 * in the owner's character zones (draw pile, hand, discard pile).
 * Used by the Tavern building.
 */
public class TravelerCountEffect implements CardEffect {

    private final ResourceType resource;
    private final int amount;

    public TravelerCountEffect(ResourceType resource, int amount) {
        this.resource = resource;
        this.amount   = amount;
    }

    @Override
    public void apply(ResourcePool pool) { /* needs context */ }

    @Override
    public void applyWithContext(PlayContext ctx) {
        if (ctx.owner() == null) return;
        try {
            var player = (core.PseudoPlayer) ctx.owner();
            int count = 0;
            for (Card c : player.getDrawPile().getCards())    if (c.isTraveler()) count++;
            for (Card c : player.getHand().getCards())        if (c.isTraveler()) count++;
            for (Card c : player.getDiscardPile().getCards()) if (c.isTraveler()) count++;
            if (count > 0) ctx.pool().add(resource, amount * count);
        } catch (ClassCastException ignored) { }
    }

    @Override
    public String describe() {
        return "+" + amount + " " + resource.getDisplayName() + " за Путешественника";
    }
}
