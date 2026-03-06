package zones;

import model.Card;

/**
 * Exile pile — cards placed here are permanently removed from the game.
 * Cards are shown face-up so the player can see what was exiled.
 */
public class ExilePile extends Zone {

    public ExilePile() { super("Exile") ; }

    /** Permanently remove a card from the game by exiling it. */
    public void exile(Card card) {
        card.setFaceUp(true);
        add(card);
    }
}
