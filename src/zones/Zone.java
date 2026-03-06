package zones;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import model.Card;

/**
 * Abstract base for all card zones (draw pile, hand, discard, exile, etc.).
 *
 * Cards are stored in an {@link ObservableList} so JavaFX views can react to
 * changes automatically via {@code ListChangeListener}.
 *
 * Moving a card between zones is done by calling {@code targetZone.add(card)}.
 * The zone handles removing the card from its previous zone automatically.
 */
public abstract class Zone {

    protected final ObservableList<Card> cards = FXCollections.observableArrayList();
    private final String name;

    protected Zone(String name) {
        this.name = name;
    }

    // ── Core operations ───────────────────────────────────────────────────────

    /**
     * Move {@code card} into this zone.
     * If the card is already in another zone it is removed from that zone first.
     * No-op if the card is already in this zone.
     */
    public void add(Card card) {
        Zone prev = card.getZone();
        if (prev == this) return;
        if (prev != null) prev.removeInternal(card);
        card.setZone(this);
        cards.add(card);
    }

    /**
     * Remove {@code card} from this zone and set its zone backref to null.
     * @return true if the card was present and removed
     */
    public boolean remove(Card card) {
        if (!cards.contains(card)) return false;
        removeInternal(card);
        card.setZone(null);
        return true;
    }

    /**
     * Internal removal: removes from the list without clearing the zone backref.
     * Subclasses may override to clean up additional state (e.g. selection sets).
     */
    void removeInternal(Card card) {
        cards.remove(card);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    /** The live, observable list backing this zone. Do not mutate directly. */
    public ObservableList<Card> getCards() { return cards; }

    public String  getName()   { return name; }
    public int     size()      { return cards.size(); }
    public boolean isEmpty()   { return cards.isEmpty(); }

    /** Returns the top card (last in list) without removing it, or null. */
    protected Card top() {
        return cards.isEmpty() ? null : cards.get(cards.size() - 1);
    }

    @Override
    public String toString() {
        return name + " [" + size() + " card(s)]";
    }
}
