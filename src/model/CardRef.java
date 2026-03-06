package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Lightweight reference to a card in the library.
 * Used in deck-list files (base_deck.json, base_shop.json) to specify
 * which cards and how many copies to include.
 *
 * Example JSON entry: {"id": "kholop", "count": 2}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class CardRef {
    public String id;
    public int    count = 1;
}
