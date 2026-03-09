package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import core.PseudoPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Jackson-deserializable template for a pseudo-player loaded from pseudoplayers.json.
 *
 * Mirrors the {@link CardTemplate} pattern: public fields for Jackson,
 * factory method {@link #toPseudoPlayer(boolean)} to construct domain objects.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PseudoPlayerTemplate {

    public String        id;
    public String        name;
    public int           hand_size      = 3;
    public int           hitPoints      = 0;   // 0 = no HP bar
    public boolean       freePlay       = false;
    public boolean       canAttack      = false;
    public boolean       canExpandLands = false;
    public boolean       canExpandHands = false;
    public boolean       canBuyCards         = false;
    public List<String>  buyPriority;
    public List<String>  attackPriority;
    public int           init_expand_cost_land = 1;
    public int           init_expand_cost_hand = 3;
    public int           autonomy              = 3; // diplomatic vassal threshold
    public int           buildingHandSize      = 1;
    public List<CardRef> startBuildingRefs;         // null = no starting buildings
    public List<CardRef> startLandRefs;             // null = no starting lands
    public List<CardRef> deck;

    /**
     * List of clan names. If non-empty, the deck is extended by one copy of
     * {@link #clan_members} per clan, with each card's {@code clan} field set
     * to the corresponding clan name.
     */
    public List<String>  clans;

    /**
     * Card refs used as a template for each clan in {@link #clans}.
     * Applied via {@link #buildClanCards(Map)}.
     */
    public List<CardRef> clan_members;

    /**
     * Which hand this player expands when spending CONTROL:
     * {@code "Units"} (default) = character hand, {@code "Lands"} = land hand.
     */
    public String handPriority;

    /**
     * Create a fully-initialised {@link PseudoPlayer} from this template.
     *
     * @param isHuman true if this player is human-controlled
     */
    public PseudoPlayer toPseudoPlayer(boolean isHuman) {
        PseudoPlayer p = new PseudoPlayer(
            id, name, hand_size,
            freePlay, canAttack, canExpandLands, canExpandHands, canBuyCards, isHuman);
        if (hitPoints > 0) p.initHitPoints(hitPoints);
        if (buyPriority    != null) p.setBuyPriority(buyPriority);
        if (attackPriority != null) p.setAttackPriority(attackPriority);
        if (handPriority   != null) p.setHandPriority(handPriority);
        p.setLandPurchaseCost(init_expand_cost_land);
        p.setExpansionCost(init_expand_cost_hand);
        p.setAutonomy(autonomy);
        p.setBuildingHandSize(buildingHandSize);
        return p;
    }

    /**
     * Build the clan-member portion of this player's deck.
     * For each clan name in {@link #clans}, creates one copy of each
     * {@link #clan_members} card with its {@code clan} field set to that clan.
     *
     * @param library the full card template library (id → template)
     * @return list of clan cards to merge into the player's deck, or empty list
     */
    public List<Card> buildClanCards(Map<String, CardTemplate> library) {
        if (clans == null || clans.isEmpty() || clan_members == null || clan_members.isEmpty())
            return new ArrayList<>();
        List<Card> result = new ArrayList<>();
        for (String clan : clans) {
            for (CardRef ref : clan_members) {
                CardTemplate tmpl = library.get(ref.id);
                if (tmpl == null) throw new IllegalArgumentException(
                    "Unknown clan_members card id \"" + ref.id + "\"");
                int copies = Math.max(1, ref.count);
                for (int i = 0; i < copies; i++) {
                    result.add(tmpl.toCard(result.size(), clan));
                }
            }
        }
        return result;
    }
}
