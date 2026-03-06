package zones;

import model.Card;

import java.util.ArrayList;
import java.util.List;

/**
 * Face-up discard pile.
 * Cards are laid face-up; only the top card is typically visible in the UI.
 */
public class DiscardPile extends Zone {

    public DiscardPile() { super("Discard Pile"); }

    /** Move a card to this pile and flip it face-up. */
    public void discard(Card card) {
        card.setFaceUp(true);
        add(card);
    }

    /** The most recently discarded card (top of pile), or null if empty. */
    public Card topCard() { return top(); }

    /**
     * Remove and return all cards from this pile (e.g. for reshuffling into
     * the draw pile). Cards' zone backrefs are cleared.
     */
    public List<Card> takeAll() {
        List<Card> all = new ArrayList<>(cards);
        all.forEach(c -> c.setZone(null));
        cards.clear();
        return all;
    }
}
