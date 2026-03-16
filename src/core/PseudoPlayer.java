package core;

import model.Card;
import model.Cost;
import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;
import model.effect.AddEffect;
import model.effect.CardEffect;
import model.effect.ConvertEffect;
import model.effect.UnitBonusEffect;
import zones.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.collections.ObservableMap;

/**
 * A deck-owning entity in the game.
 *
 * Holds its own DrawPile, Hand, DiscardPile, ExilePile and ResourcePool.
 * The {@code canBuy} map controls which card types (Unit, Land, Building)
 * this entity is allowed to purchase.
 *
 * The human player is an instance of this class, but NPCs and other
 * non-human entities that own a deck are represented the same way.
 */
public class PseudoPlayer {

    private final DrawPile     drawPile    = new DrawPile();
    private final Hand         hand        = new Hand();
    private final DiscardPile  discardPile = new DiscardPile();
    private final ExilePile    exilePile   = new ExilePile();
    private final ResourcePool pool        = new ResourcePool();

    // ── Land zones ────────────────────────────────────────────────────────────
    private final DrawPile    landDrawPile    = new DrawPile();
    private final DiscardPile landDiscardPile = new DiscardPile();
    private final DiscardPile landHand        = new DiscardPile(); // displayed this turn
    private int landHandSize     = 2;
    private int landPurchaseCost = 1;
    private int expansionCost    = 3;

    // ── Building zones ────────────────────────────────────────────────────────
    private final DrawPile    buildingDrawPile    = new DrawPile();
    private final Hand        buildingHand        = new Hand();
    private final DiscardPile buildingDiscardPile = new DiscardPile();
    private int buildingHandSize = 1;
    private final Map<String, Map<ResourceType, Integer>> pendingBuildingDeltas = new HashMap<>();

    private static int nextId = 1;

    private final int     id;
    private final String  type;
    private final String  name;
    private       boolean freePlay;
    private final boolean canAttack;
    private final boolean canExpandHands;
    private final Map<String, Boolean> canBuy;
    private final boolean human;
    private int handSize;

    private int maxHitPoints = 0;
    private int hitPoints    = 0;

    // ── Vassal / suzerain state ────────────────────────────────────────────────
    private boolean              isVassal   = false;
    private boolean              eliminated = false;
    private PseudoPlayer         suzerain   = null;
    private final List<PseudoPlayer> vassals = new ArrayList<>();
    private final List<Runnable> vassalListeners = new ArrayList<>();

    // ── Diplomacy state ───────────────────────────────────────────────────────
    private int autonomy = 3; // influence threshold to become a vassal diplomatically
    private final Map<String, Integer>       influence        = new HashMap<>(); // playerId → influence level
    private final Map<ResourceType, Integer> giftCosts        = new HashMap<>(); // resource → internal gift cost
    private final List<Runnable>             influenceListeners = new ArrayList<>();

    /** Cards played during the current/most recent turn. */
    private final List<Card> lastPlayedCards = new ArrayList<>();

    /** Vulnerability tags received from opponents' military cards. Accumulates across turns. */
    private final ObservableMap<String, Integer> vulnerabilityTags = FXCollections.observableHashMap();

    private TradingRow tradingRow;

    private List<String> buyPriority    = new ArrayList<>();
    private List<String> attackPriority = new ArrayList<>();
    private String       handPriority   = "Units"; // "Units" or "Lands"

    private final List<Runnable> hitPointsListeners  = new ArrayList<>();
    private final List<Runnable> lastPlayedListeners  = new ArrayList<>();

    /** Last traveler card played (awaiting routing by DeckManager/TurnManager). */
    private Card lastTravelerCard = null;

    // ── Turn-wide buffs ────────────────────────────────────────────────────────
    private boolean weaponsmithBuffActive = false;
    private final List<UnitBonusEffect> unitBonusBuffs = new ArrayList<>();

    /** Procedurally generated unique name (e.g. from WordPredictor). */
    private String uniqueName;

    /** The preset deck this player was initialised with (cards before any shuffling). */
    private List<Card> deckReference;

    public PseudoPlayer(String type, String name, int handSize,
                        boolean freePlay, boolean canAttack,
                        boolean canExpandHands,
                        Map<String, Boolean> canBuy, boolean human) {
        this.id             = nextId++;
        this.type           = type;
        this.name           = name;
        this.handSize       = handSize;
        this.freePlay       = freePlay;
        this.canAttack      = canAttack;
        this.canExpandHands = canExpandHands;
        this.canBuy         = canBuy != null ? canBuy : Map.of();
        this.human          = human;
        giftCosts.put(ResourceType.FOOD,  1);
        giftCosts.put(ResourceType.GOLD,  1);
        giftCosts.put(ResourceType.LABOR, 1);
    }

    // ── Setup ─────────────────────────────────────────────────────────────────

    /**
     * Load {@code cards} as this player's deck.
     * Stores an unmodifiable snapshot as {@link #getDeckReference()} so callers
     * can later identify which preset this player was given.
     */
    public void setupDeck(List<Card> cards) {
        this.deckReference = Collections.unmodifiableList(new ArrayList<>(cards));
        new ArrayList<>(drawPile.getCards()).forEach(drawPile::remove);
        cards.forEach(drawPile::add);
        drawPile.shuffle();
    }

    /** Set maximum and current HP. Call once after construction. */
    public void initHitPoints(int max) {
        this.maxHitPoints = max;
        this.hitPoints    = max;
    }

    // ── Draw ──────────────────────────────────────────────────────────────────

    public List<Card> drawCards(int count) {
        List<Card> drawn = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (drawPile.isEmpty()) {
                if (discardPile.isEmpty()) break;
                reshuffleDiscard();
            }
            Card card = drawPile.draw();
            if (card != null) {
                hand.add(card);
                drawn.add(card);
            }
        }
        return drawn;
    }

    // ── Play ──────────────────────────────────────────────────────────────────

    /**
     * Play a single card from hand: deduct play cost, apply effects, move to discard.
     * Returns false (no side effects) if the pool cannot afford the play cost.
     * If isVassal, the shortfall may be covered from the suzerain's pool.
     */
    public boolean playCard(Card card) {
        if (!freePlay) {
            if (!pool.canAfford(card.getPlayCost())) {
                if (!isVassal || suzerain == null || !canAffordWithSuzerain(card.getPlayCost()))
                    return false;
                deductWithSuzerain(card.getPlayCost());
            } else {
                pool.deduct(card.getPlayCost());
            }
        }
        lastPlayedCards.add(card);
        PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow, landHand, this);
        for (CardEffect effect : card.getEffects()) {
            effect.applyWithContext(ctx);
        }
        checkUnitBonuses(card);
        checkWeaponsmithBuff(card);
        applyGrowth(card);
        hand.remove(card);
        routeOrDiscardTraveler(card);
        lastPlayedListeners.forEach(Runnable::run);
        return true;
    }

    /**
     * Play a card with a specific number of conversion batches for any ConvertEffect.
     * All other effects are applied normally.
     */
    public boolean playCardWithBatches(Card card, int batches) {
        if (!freePlay) {
            if (!pool.canAfford(card.getPlayCost())) {
                if (!isVassal || suzerain == null || !canAffordWithSuzerain(card.getPlayCost()))
                    return false;
                deductWithSuzerain(card.getPlayCost());
            } else {
                pool.deduct(card.getPlayCost());
            }
        }
        lastPlayedCards.add(card);
        PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow, landHand, this);
        for (CardEffect effect : card.getEffects()) {
            if (effect instanceof ConvertEffect ce) ce.applyBatches(pool, batches);
            else effect.applyWithContext(ctx);
        }
        checkUnitBonuses(card);
        checkWeaponsmithBuff(card);
        applyGrowth(card);
        hand.remove(card);
        routeOrDiscardTraveler(card);
        lastPlayedListeners.forEach(Runnable::run);
        return true;
    }

    /**
     * Play all selected cards. Cards that cannot be afforded are re-selected.
     * @return cards that were successfully played
     */
    public List<Card> playSelected() {
        List<Card> toPlay = new ArrayList<>(hand.getSelected());
        hand.clearSelection();
        List<Card> played = new ArrayList<>();
        for (Card card : toPlay) {
            if (playCard(card)) played.add(card);
            else hand.select(card);
        }
        return played;
    }

    // ── Growth ────────────────────────────────────────────────────────────────

    /** If card has Growth keyword, permanently increase its first AddEffect amount
     *  and its playCost by 1 in each resource (or FOOD if free). */
    private void applyGrowth(Card card) {
        if (!card.isGrowth()) return;
        for (CardEffect effect : card.getEffects()) {
            if (effect instanceof model.effect.AddEffect ae) {
                ae.incrementAmount(1);
                break;
            }
        }
        java.util.Map<ResourceType, Integer> oldCost = card.getPlayCost().getAmounts();
        java.util.LinkedHashMap<ResourceType, Integer> newCostMap = new java.util.LinkedHashMap<>();
        if (oldCost.isEmpty()) {
            newCostMap.put(ResourceType.FOOD, 1);
        } else {
            for (var entry : oldCost.entrySet()) {
                newCostMap.put(entry.getKey(), entry.getValue() + 1);
            }
        }
        card.setPlayCost(new Cost(newCostMap));
    }

    // ── Traveler (supply counter) ─────────────────────────────────────────────

    /**
     * Handle traveler supply: decrement supply, if 0 → stage for routing,
     * otherwise discard normally.
     */
    private void routeOrDiscardTraveler(Card card) {
        if (card.isTraveler()) {
            card.setSupply(card.getSupply() - 1);
            if (card.getSupply() <= 0) {
                card.setSupply(1); // reset for next owner
                lastTravelerCard = card;
            } else {
                discardPile.discard(card);
            }
        } else {
            discardPile.discard(card);
        }
    }

    /** Consume and return the last traveler card played (for routing by caller), or null. */
    public Card consumeLastTraveler() {
        Card c = lastTravelerCard;
        lastTravelerCard = null;
        return c;
    }

    // ── Turn-wide buff checks ─────────────────────────────────────────────────

    /** Apply active UnitBonusEffect buffs for a card just played. */
    private void checkUnitBonuses(Card card) {
        for (UnitBonusEffect buff : unitBonusBuffs) {
            if (buff.matches(card)) {
                pool.add(buff.getResource(), buff.getAmount());
            }
        }
    }

    /** If weaponsmith buff active, permanently upgrade the next attack card. */
    private void checkWeaponsmithBuff(Card card) {
        if (!weaponsmithBuffActive) return;
        if (card.isWeaponUpgraded()) return;
        for (CardEffect effect : card.getEffects()) {
            if (effect instanceof AddEffect ae && ae.getResource() == ResourceType.ATTACK) {
                ae.incrementAmount(1);
                card.setWeaponUpgraded(true);
                weaponsmithBuffActive = false;
                return;
            }
        }
    }

    public boolean isWeaponsmithBuffActive()         { return weaponsmithBuffActive; }
    public void    setWeaponsmithBuffActive(boolean v) { this.weaponsmithBuffActive = v; }
    public void    addUnitBonusBuff(UnitBonusEffect buff) { unitBonusBuffs.add(buff); }

    /** Clear all turn-wide buffs (call at end of turn). */
    public void clearTurnBuffs() {
        unitBonusBuffs.clear();
        weaponsmithBuffActive = false;
    }

    // ── Discard ───────────────────────────────────────────────────────────────

    public List<Card> discardSelected() {
        List<Card> taken = hand.takeSelected();
        taken.forEach(discardPile::discard);
        return taken;
    }

    /**
     * Discard all remaining hand cards. Mercenary cards are NOT discarded;
     * they are returned in the list for the caller to route back to the shop.
     */
    public List<Card> discardHand() {
        List<Card> mercenaries = new ArrayList<>();
        new ArrayList<>(hand.getCards()).forEach(card -> {
            hand.remove(card);
            if (card.isMercenary()) {
                mercenaries.add(card);
            } else {
                discardPile.discard(card);
            }
        });
        return mercenaries;
    }

    // ── Exile ─────────────────────────────────────────────────────────────────

    public List<Card> exileSelected() {
        List<Card> taken = hand.takeSelected();
        taken.forEach(exilePile::exile);
        return taken;
    }

    // ── Reshuffle ─────────────────────────────────────────────────────────────

    private Runnable onReshuffle;

    public void setOnReshuffle(Runnable r) { onReshuffle = r; }

    public void reshuffleDiscard() {
        List<Card> cards = discardPile.takeAll();
        cards.forEach(c -> c.setFaceUp(false));
        cards.forEach(drawPile::add);
        drawPile.shuffle();
        if (onReshuffle != null) onReshuffle.run();
    }

    // ── Land cards ────────────────────────────────────────────────────────────

    /**
     * Add a newly acquired land card to the land discard pile so it enters
     * the draw-discard cycle starting next reshuffle.
     */
    public void addLandCard(Card land) {
        landDiscardPile.discard(land);
    }

    /**
     * Draw up to {@code landHandSize} land cards and keep them in the land hand
     * for display until the end of the turn. Resource bonuses are applied via a
     * threshold system: for each land type, all ThresholdEffects with
     * {@code threshold <= count} are triggered once (cumulative).
     *
     * A single Лес gives nothing; two Леса trigger the 2+ bonus; three trigger
     * both the 2+ and 3+ bonuses, etc.
     */
    public void autoPlayLands() {
        // 1. Draw all land cards for this turn
        for (int i = 0; i < landHandSize; i++) {
            if (landDrawPile.isEmpty()) {
                if (landDiscardPile.isEmpty()) break;
                reshuffleLandDiscard();
            }
            Card land = landDrawPile.draw();
            if (land == null) break;
            land.setFaceUp(true);
            landHand.add(land);
        }

        // 2. Group drawn cards by base type ("Plain_0" → "Plain")
        Map<String, Integer> countByType = new java.util.LinkedHashMap<>();
        Map<String, Card>    repByType   = new java.util.LinkedHashMap<>();
        for (Card land : landHand.getCards()) {
            String base = baseLandType(land.getId());
            countByType.merge(base, 1, Integer::sum);
            repByType.putIfAbsent(base, land);
        }

        // 3. For each type, fire cumulative ThresholdEffects where count >= threshold
        for (Map.Entry<String, Integer> entry : countByType.entrySet()) {
            int  count = entry.getValue();
            Card rep   = repByType.get(entry.getKey());
            for (model.effect.CardEffect effect : rep.getEffects()) {
                if (effect instanceof model.effect.ThresholdEffect te) {
                    if (count >= te.getThreshold()) {
                        pool.add(te.getResource(), te.getAmount());
                    }
                }
            }
        }
    }

    /** Strip trailing "_N" copyIndex suffix: "Plain_0" → "Plain". */
    private static String baseLandType(String id) {
        int i = id.lastIndexOf('_');
        return (i >= 0) ? id.substring(0, i) : id;
    }

    /** Move all land hand cards to the land discard pile (call at end of turn). */
    public void discardLandHand() {
        List<Card> cards = landHand.takeAll();
        cards.forEach(landDiscardPile::discard);
    }

    private void reshuffleLandDiscard() {
        List<Card> cards = landDiscardPile.takeAll();
        cards.forEach(c -> c.setFaceUp(false));
        cards.forEach(landDrawPile::add);
        landDrawPile.shuffle();
    }

    // ── Building cards ────────────────────────────────────────────────────────

    /**
     * Load starting buildings into the building discard pile so they enter
     * the draw-discard cycle starting on the first draw.
     */
    public void setupBuildings(List<Card> cards) {
        cards.forEach(buildingDiscardPile::discard);
    }

    /** Draw up to {@code buildingHandSize} building cards for this turn. */
    public void drawBuildings() {
        for (int i = buildingHand.size(); i < buildingHandSize; i++) {
            if (buildingDrawPile.isEmpty()) {
                if (buildingDiscardPile.isEmpty()) break;
                reshuffleBuildingDiscard();
            }
            Card c = buildingDrawPile.draw();
            if (c != null) {
                c.setFaceUp(true);
                buildingHand.add(c);
            }
        }
    }

    /** Move all building hand cards to the building discard pile (call at end of turn). */
    public void discardBuildingHand() {
        new ArrayList<>(buildingHand.getCards()).forEach(c -> {
            c.setActivated(false);
            buildingHand.remove(c);
            buildingDiscardPile.discard(c);
        });
        pendingBuildingDeltas.clear();
    }

    /**
     * Auto-play every free-cost building currently in the building hand.
     * Effects fire and lands are consumed normally; the building is marked
     * as activated and remains in hand (inactive) until end of turn.
     * Call after {@link #autoPlayLands()} and {@link #drawBuildings()}.
     */
    public void autoPlayFreeBuildings() {
        for (Card card : new ArrayList<>(buildingHand.getCards())) {
            if (!card.getPlayCost().isEmpty()) continue;
            if (card.isActivated()) continue;

            card.setActivated(true);

            java.util.LinkedHashMap<ResourceType, Integer> before = new java.util.LinkedHashMap<>();
            for (ResourceType rt : ResourceType.values()) before.put(rt, pool.get(rt));

            List<Card> landsBefore = new ArrayList<>(landHand.getCards());
            PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow, landHand, this);
            for (CardEffect effect : card.getEffects()) {
                effect.applyWithContext(ctx);
            }
            for (Card land : landsBefore) {
                if (!landHand.getCards().contains(land)) {
                    landDiscardPile.discard(land);
                }
            }

            // Store resource delta for UI floating text
            java.util.LinkedHashMap<ResourceType, Integer> delta = new java.util.LinkedHashMap<>();
            for (ResourceType rt : ResourceType.values()) {
                int diff = pool.get(rt) - before.get(rt);
                if (diff != 0) delta.put(rt, diff);
            }
            if (!delta.isEmpty()) pendingBuildingDeltas.put(card.getId(), delta);
        }
    }

    private void reshuffleBuildingDiscard() {
        List<Card> cards = buildingDiscardPile.takeAll();
        cards.forEach(c -> c.setFaceUp(false));
        cards.forEach(buildingDrawPile::add);
        buildingDrawPile.shuffle();
    }

    /**
     * Activate a building from the building hand: deduct play cost, apply effects
     * (with landHand context for LAND_SYNERGY), move to building discard.
     * Returns false (no side effects) if the pool cannot afford the play cost.
     */
    public boolean playBuilding(Card card) {
        if (!pool.canAfford(card.getPlayCost())) return false;
        pool.deduct(card.getPlayCost());
        List<Card> landsBefore = new ArrayList<>(landHand.getCards());
        PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow, landHand, this);
        for (CardEffect effect : card.getEffects()) {
            effect.applyWithContext(ctx);
        }
        // Lands consumed by effects → land discard pile (so they return next turn)
        for (Card land : landsBefore) {
            if (!landHand.getCards().contains(land)) {
                landDiscardPile.discard(land);
            }
        }
        buildingHand.remove(card);
        buildingDiscardPile.discard(card);
        return true;
    }

    public int  getBuildingHandSize()           { return buildingHandSize; }
    public void setBuildingHandSize(int n)      { this.buildingHandSize = n; }
    public DrawPile    getBuildingDrawPile()    { return buildingDrawPile; }
    public Hand        getBuildingHand()        { return buildingHand; }
    public DiscardPile getBuildingDiscardPile() { return buildingDiscardPile; }

    /** Consume the stored resource delta for a free building (used by UI for floating text). */
    public Map<ResourceType, Integer> consumeBuildingDelta(String cardId) {
        return pendingBuildingDeltas.remove(cardId);
    }

    /** Total land cards owned across all land zones. */
    public int getLandCount() {
        return landDrawPile.size() + landHand.size() + landDiscardPile.size();
    }

    private final List<Runnable> landCostListeners      = new ArrayList<>();
    private final List<Runnable> expansionCostListeners = new ArrayList<>();

    public int  getLandPurchaseCost()      { return landPurchaseCost; }
    public void setLandPurchaseCost(int n) { this.landPurchaseCost = n; }
    public void incrementLandCost() {
        landPurchaseCost++;
        landCostListeners.forEach(Runnable::run);
    }
    public int  getLandHandSize()          { return landHandSize; }
    public void setLandHandSize(int n)     { this.landHandSize = n; }
    public int  getExpansionCost()         { return expansionCost; }
    public void setExpansionCost(int n)    { this.expansionCost = n; }
    public void incrementExpansionCost() {
        expansionCost++;
        expansionCostListeners.forEach(Runnable::run);
    }
    public void addLandCostListener(Runnable r)      { landCostListeners.add(r); }
    public void addExpansionCostListener(Runnable r) { expansionCostListeners.add(r); }

    public DrawPile    getLandDrawPile()    { return landDrawPile; }
    public DiscardPile getLandHand()        { return landHand; }
    public DiscardPile getLandDiscardPile() { return landDiscardPile; }

    // ── Resource pool ─────────────────────────────────────────────────────────

    /** Reset all accumulated resources to zero (call at end of turn). */
    public void resetPool() {
        pool.reset();
    }

    // ── Vassal / suzerain ─────────────────────────────────────────────────────

    /** Make this player a vassal of {@code lord}. Removes freePlay. */
    public void setVassalOf(PseudoPlayer lord) {
        this.suzerain = lord;
        this.isVassal = true;
        this.freePlay = false;
        lord.getVassals().add(this);
        vassalListeners.forEach(Runnable::run);
    }

    /** Detach vassal relationship without eliminating. */
    public void clearSuzerain() {
        if (suzerain != null) suzerain.getVassals().remove(this);
        suzerain = null;
        isVassal = false;
        vassalListeners.forEach(Runnable::run);
    }

    /** Permanently remove this player from the game. */
    public void eliminate() {
        eliminated = true;
        // Free own vassals — they become independent
        for (PseudoPlayer v : new ArrayList<>(vassals)) {
            v.clearSuzerain();
        }
        // Detach from own suzerain
        if (suzerain != null) suzerain.getVassals().remove(this);
        suzerain = null;
        isVassal = false;
        vassalListeners.forEach(Runnable::run);
    }

    /**
     * Transfer half (floor) of each canBeTribute resource to the suzerain's pool.
     * Call before resetPool() at end of vassal's turn.
     */
    public void payTribute() {
        if (suzerain == null || suzerain.isEliminated()) return;
        for (ResourceType rt : ResourceType.values()) {
            if (!rt.isCanBeTribute()) continue;
            int tribute = pool.get(rt) / 2;
            if (tribute > 0) {
                pool.add(rt, -tribute);
                suzerain.getPool().add(rt, tribute);
            }
        }
    }

    /** Land count for victory: 0 if vassal (lands count toward suzerain instead). */
    public int getLandCountForVictory() { return isVassal ? 0 : getLandCount(); }

    /** Own land count + direct vassals' land count (for suzerain win check). */
    public int getTotalLandCount() {
        return getLandCount() + vassals.stream().mapToInt(PseudoPlayer::getLandCount).sum();
    }

    public void addVassalListener(Runnable r) { vassalListeners.add(r); }

    // ── Diplomacy ─────────────────────────────────────────────────────────────

    public int getAutonomy() { return autonomy; }
    public void setAutonomy(int autonomy) { this.autonomy = autonomy; }

    /** Current influence of player {@code playerId} over this player. */
    public int getInfluenceFrom(String playerId) {
        return influence.getOrDefault(playerId, 0);
    }

    /**
     * Add {@code amount} influence from {@code lord} to this player.
     * If the accumulated influence reaches {@link #autonomy}, this player
     * becomes a vassal of {@code lord} diplomatically.
     */
    public void addInfluence(String playerId, int amount, PseudoPlayer lord) {
        int current = influence.getOrDefault(playerId, 0) + amount;
        influence.put(playerId, current);
        influenceListeners.forEach(Runnable::run);
        if (current >= autonomy && !isVassal && !eliminated) {
            clearSuzerain();
            setVassalOf(lord);
        }
    }

    /** Internal base cost to gift {@code resource} to this player (starts at 1, rises each gift). */
    public int getInternalGiftCost(ResourceType resource) {
        return giftCosts.getOrDefault(resource, 1);
    }

    /** Increment internal gift cost for {@code resource} by 1 after a successful gift. */
    public void incrementGiftCost(ResourceType resource) {
        giftCosts.put(resource, giftCosts.getOrDefault(resource, 1) + 1);
    }

    /** Register a callback fired whenever influence toward this player changes. */
    public void addInfluenceListener(Runnable r) { influenceListeners.add(r); }

    private boolean canAffordWithSuzerain(Cost cost) {
        for (var entry : cost.getAmounts().entrySet()) {
            int need = entry.getValue();
            int have = pool.get(entry.getKey()) + suzerain.getPool().get(entry.getKey());
            if (have < need) return false;
        }
        return true;
    }

    private void deductWithSuzerain(Cost cost) {
        for (var entry : cost.getAmounts().entrySet()) {
            ResourceType rt = entry.getKey();
            int need    = entry.getValue();
            int fromOwn = Math.min(pool.get(rt), need);
            int fromSuz = need - fromOwn;
            if (fromOwn > 0) pool.add(rt, -fromOwn);
            if (fromSuz > 0) suzerain.getPool().add(rt, -fromSuz);
        }
    }

    // ── Buy (player side) ─────────────────────────────────────────────────────

    public void setTradingRow(TradingRow tr) { this.tradingRow = tr; }

    public void setBuyPriority(List<String> list)    { this.buyPriority    = list; }
    public void setAttackPriority(List<String> list) { this.attackPriority = list; }
    public List<String> getAttackPriority()          { return attackPriority; }
    public String  getHandPriority()                 { return handPriority; }
    public void    setHandPriority(String p)         { this.handPriority = p; }

    /**
     * Evaluate the attackPriority DSL against {@code candidates} and return the target,
     * or null if no rule matches. Falls back to the first human in candidates
     * when attackPriority is empty.
     *
     * <p>Rules: {@code "None"}, {@code "Random"}, {@code "key:value"}
     * Supported keys: {@code id}, {@code name}, {@code isHuman}.
     */
    public PseudoPlayer selectAttackTarget(List<PseudoPlayer> candidates) {
        if (attackPriority.isEmpty()) {
            for (PseudoPlayer p : candidates) if (p.isHuman()) return p;
            return null;
        }
        for (String rule : attackPriority) {
            if (rule.equalsIgnoreCase("BuyLands")) continue; // handled in TurnManager
            if (rule.equals("None")) return null;
            if (rule.equals("Random")) {
                if (!candidates.isEmpty())
                    return candidates.get(new java.util.Random().nextInt(candidates.size()));
                continue;
            }
            int colon = rule.indexOf(':');
            if (colon < 0) continue;
            String key = rule.substring(0, colon), value = rule.substring(colon + 1);
            for (PseudoPlayer p : candidates) {
                if (matchesAttackRule(p, key, value)) return p;
            }
        }
        return null;
    }

    private boolean matchesAttackRule(PseudoPlayer p, String key, String value) {
        return switch (key) {
            case "id"      -> Integer.parseInt(value) == p.getId();
            case "name"    -> value.equals(p.getName());
            case "isHuman" -> Boolean.parseBoolean(value) == p.isHuman();
            default        -> false;
        };
    }

    /**
     * Evaluate the buyPriority DSL against {@code row} and return the card to buy,
     * or null if no rule matches or the list ends without a match.
     *
     * <p>Rules:
     * <ul>
     *   <li>{@code "None"}       — stop, don't buy
     *   <li>{@code "Random"}     — buy a random affordable card
     *   <li>{@code "key:value"}  — buy the first affordable card matching the field
     * </ul>
     * Supported keys: {@code id}, {@code name}, {@code cardClass}, {@code subClass},
     * {@code rank}, {@code type}.
     */
    public Card selectCardToBuy(List<Card> row) {
        for (String rule : buyPriority) {
            if (rule.equals("None")) return null;
            if (rule.equals("Random")) {
                List<Card> affordable = row.stream()
                    .filter(c -> pool.canAfford(c.getBuyCost())).toList();
                if (!affordable.isEmpty())
                    return affordable.get(new java.util.Random().nextInt(affordable.size()));
                continue;
            }
            int colon = rule.indexOf(':');
            if (colon < 0) continue;
            String key = rule.substring(0, colon), value = rule.substring(colon + 1);
            for (Card c : row) {
                if (pool.canAfford(c.getBuyCost()) && matchesBuyRule(c, key, value)) return c;
            }
        }
        return null;
    }

    private boolean matchesBuyRule(Card c, String key, String value) {
        return switch (key) {
            case "id"        -> c.getId().startsWith(value + "_") || c.getId().equals(value);
            case "name"      -> value.equals(c.getName());
            case "cardClass" -> value.equals(c.getCardClass());
            case "subClass"  -> value.equals(c.getSubclass());
            case "rank"      -> Integer.parseInt(value) == c.getRank();
            case "type"      -> value.equals(c.getType());
            default          -> false;
        };
    }

    /**
     * Pay for a card and receive it into the discard pile.
     * Called by {@link DeckManager} after it has verified the card is in the shop.
     * Returns false (no side effects) if canBuy("Unit") is false or the pool cannot afford.
     */
    public boolean buyCard(Card card) {
        if (!canBuy("Unit")) return false;
        if (!pool.canAfford(card.getBuyCost())) return false;
        pool.deduct(card.getBuyCost());
        discardPile.discard(card);
        return true;
    }

    // ── HP ────────────────────────────────────────────────────────────────────

    public void setHitPoints(int hp) {
        this.hitPoints = Math.max(0, hp);
        hitPointsListeners.forEach(Runnable::run);
    }

    /** Register a callback fired on the calling thread whenever HP changes. */
    public void addHitPointsListener(Runnable listener) {
        hitPointsListeners.add(listener);
    }

    // ── Last played cards ─────────────────────────────────────────────────────

    /** Add {@code amount} vulnerability tags of the given military class. */
    public void addVulnerabilityTag(String cardClass, int amount) {
        vulnerabilityTags.put(cardClass,
            vulnerabilityTags.getOrDefault(cardClass, 0) + amount);
    }

    /** Read-only view of vulnerability tags (observable for UI binding). */
    public ObservableMap<String, Integer> getVulnerabilityTags() {
        return vulnerabilityTags;
    }

    /** Clear the last-played list. Call at the start of each new turn. */
    public void clearLastPlayedCards() {
        lastPlayedCards.clear();
        lastPlayedListeners.forEach(Runnable::run);
    }

    /** Register a callback fired whenever lastPlayedCards changes. */
    public void addLastPlayedListener(Runnable listener) {
        lastPlayedListeners.add(listener);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public DrawPile     getDrawPile()    { return drawPile; }
    public Hand         getHand()        { return hand; }
    public DiscardPile  getDiscardPile() { return discardPile; }
    public ExilePile    getExilePile()   { return exilePile; }
    public ResourcePool getPool()        { return pool; }
    public int          getId()             { return id; }
    public String       getType()           { return type; }
    public boolean      isFreePlay()        { return freePlay; }
    public boolean      isCanAttack()       { return canAttack; }
    public boolean      isCanExpandHands()  { return canExpandHands; }
    public boolean      canBuy(String type) { return canBuy.getOrDefault(type, false); }
    public boolean      isHuman()           { return human; }
    public int          getHandSize()       { return handSize; }
    public void         setHandSize(int n)  { this.handSize = n; }
    /** Returns the preset deck this player was set up with, or null if setupDeck was never called. */
    public List<Card>   getDeckReference()  { return deckReference; }

    public String     getName()         { return name; }
    public String     getUniqueName()   { return uniqueName; }
    public void       setUniqueName(String n) { this.uniqueName = n; }
    /** Display name for most log lines: uniqueName if set, otherwise name. */
    public String     getDisplayName()  { return uniqueName != null ? uniqueName : name; }
    /** Full label for turn-start lines: "uniqueName (name)" if uniqueName is set, else name. */
    public String     getTurnLabel()    { return uniqueName != null ? uniqueName + " (" + name + ")" : name; }
    public int        getHitPoints()    { return hitPoints; }
    public int        getMaxHitPoints() { return maxHitPoints; }
    /** Read-only view of last played cards. */
    public List<Card> getLastPlayedCards() { return Collections.unmodifiableList(lastPlayedCards); }

    public boolean       isVassal()    { return isVassal; }
    public boolean       isEliminated(){ return eliminated; }
    public PseudoPlayer  getSuzerain() { return suzerain; }
    public List<PseudoPlayer> getVassals() { return vassals; }
}
