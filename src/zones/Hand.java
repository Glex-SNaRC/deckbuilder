package zones;

import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import model.Card;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * The player's hand.
 * Cards arrive face-up. Supports multi-selection via an observable set.
 */
public class Hand extends Zone {

    /** Currently selected cards (subset of cards in hand). */
    private final ObservableSet<Card> selected =
            FXCollections.observableSet(new LinkedHashSet<>());

    public Hand() { super("Hand"); }

    // ── Adding / removing ────────────────────────────────────────────────────

    /** Cards drawn into the hand are automatically revealed. */
    @Override
    public void add(Card card) {
        card.setFaceUp(true);
        super.add(card);
    }

    @Override
    public boolean remove(Card card) {
        selected.remove(card);
        return super.remove(card);
    }

    /** Also cleans up selection when a card is yanked by another zone's add(). */
    @Override
    void removeInternal(Card card) {
        selected.remove(card);
        super.removeInternal(card);
    }

    // ── Selection ────────────────────────────────────────────────────────────

    public void select(Card card) {
        if (cards.contains(card)) selected.add(card);
    }

    public void deselect(Card card)  { selected.remove(card); }

    public void toggleSelect(Card card) {
        if (selected.contains(card)) deselect(card);
        else select(card);
    }

    public boolean isSelected(Card card) { return selected.contains(card); }

    public ObservableSet<Card> getSelected() { return selected; }

    public void clearSelection() { selected.clear(); }

    /**
     * Remove all currently selected cards from the hand and return them.
     * Their zone backrefs are cleared (ready to be added elsewhere).
     */
    public List<Card> takeSelected() {
        List<Card> taken = new ArrayList<>(selected);
        taken.forEach(this::remove);   // remove() cleans up selection set too
        return taken;
    }
}
