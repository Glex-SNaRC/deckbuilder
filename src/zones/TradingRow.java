package zones;

import model.Card;

/**
 * The trading row — a limited-size zone of face-up shop cards.
 *
 * Cards are automatically flipped face-up when added.
 * {@link #hasSpace()} lets the DeckManager know when to refill from the shop deck.
 */
public class TradingRow extends Zone {

    public static final int DEFAULT_SIZE = 6;

    private final int maxSize;
    private Runnable cardStateChangedCallback;

    public TradingRow()           { this(DEFAULT_SIZE); }
    public TradingRow(int maxSize) {
        super("Торговый ряд");
        this.maxSize = maxSize;
    }

    /** Cards entering the trading row are always shown face-up. */
    @Override
    public void add(Card card) {
        card.setFaceUp(true);
        super.add(card);
    }

    public boolean hasSpace() { return size() < maxSize; }
    public int     getMaxSize() { return maxSize; }

    /** Register a callback to be fired when a card's blocked state changes in-place. */
    public void setOnCardStateChanged(Runnable callback) {
        this.cardStateChangedCallback = callback;
    }

    /** Notify the UI that a card's blocked state has changed without altering the list. */
    public void notifyCardStateChanged() {
        if (cardStateChangedCallback != null) cardStateChangedCallback.run();
    }
}
