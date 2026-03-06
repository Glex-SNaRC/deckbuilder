package core;

import model.Card;
import zones.DrawPile;
import zones.TradingRow;

import java.util.ArrayList;
import java.util.List;

/**
 * The game shop: owns the shop draw pile and the trading row.
 *
 * Knows nothing about any player — it only manages which cards are
 * available for purchase. Purchasing itself is coordinated by
 * {@link DeckManager}, which bridges the shop and the buying player.
 */
public class Shop {

    private final DrawPile   shopDeck   = new DrawPile();
    private final TradingRow tradingRow = new TradingRow();

    // ── Setup ─────────────────────────────────────────────────────────────────

    /**
     * Load shop cards into the shop draw pile, shuffle, and fill the trading row.
     */
    public void setupShop(List<Card> shopCards) {
        new ArrayList<>(shopDeck.getCards()).forEach(shopDeck::remove);
        shopCards.forEach(shopDeck::add);
        shopDeck.shuffle();
        refillTradingRow();
    }

    /**
     * Fill empty slots in the trading row from the shop deck.
     */
    public void refillTradingRow() {
        while (tradingRow.hasSpace() && !shopDeck.isEmpty()) {
            tradingRow.add(shopDeck.draw());
        }
    }

    // ── Card availability ─────────────────────────────────────────────────────

    /** Returns true if the card is currently in the trading row. */
    public boolean hasCard(Card card) {
        return tradingRow.getCards().contains(card);
    }

    /** Remove a card from the trading row (called before handing it to a player). */
    public void removeCard(Card card) {
        tradingRow.remove(card);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public DrawPile   getShopDeck()   { return shopDeck; }
    public TradingRow getTradingRow() { return tradingRow; }
}
