package model.effect;

import model.Card;
import model.PlayContext;
import model.ResourcePool;

/**
 * Raises the supply counter of every Traveler card in the owner's
 * character zones (draw pile, hand, discard pile) by 1.
 * Used by the Stable building.
 */
public class TravelerSupplyEffect implements CardEffect {

    @Override
    public void apply(ResourcePool pool) { /* needs context */ }

    @Override
    public void applyWithContext(PlayContext ctx) {
        if (ctx.owner() == null) return;
        try {
            var player = (core.PseudoPlayer) ctx.owner();
            for (Card c : player.getDrawPile().getCards())
                if (c.isTraveler()) c.setSupply(c.getSupply() + 1);
            for (Card c : player.getHand().getCards())
                if (c.isTraveler()) c.setSupply(c.getSupply() + 1);
            for (Card c : player.getDiscardPile().getCards())
                if (c.isTraveler()) c.setSupply(c.getSupply() + 1);
        } catch (ClassCastException ignored) { }
    }

    @Override
    public String describe() {
        return "+1 Запас всем Путешественникам";
    }
}
