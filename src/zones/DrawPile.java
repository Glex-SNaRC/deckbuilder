package zones;

import model.Card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Face-down draw pile.
 * The "top" card is the last element of the internal list.
 */
public class DrawPile extends Zone {

    public DrawPile() { super("Draw Pile"); }

    /** Shuffle the cards in random order. */
    public void shuffle() {
        List<Card> tmp = new ArrayList<>(cards);
        Collections.shuffle(tmp);
        cards.setAll(tmp);   // single observable notification
    }

    /**
     * Remove and return the top card, or null if the pile is empty.
     * The returned card's zone backref is cleared.
     */
    public Card draw() {
        if (isEmpty()) return null;
        Card card = top();
        remove(card);
        return card;
    }

    /**
     * Draw up to {@code count} cards.
     * Stops early if the pile runs out.
     */
    public List<Card> drawMany(int count) {
        List<Card> drawn = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Card c = draw();
            if (c == null) break;
            drawn.add(c);
        }
        return drawn;
    }
}
