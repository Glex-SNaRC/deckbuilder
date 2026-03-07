package core;

import model.Card;
import model.Cost;
import model.PlayContext;
import model.ResourcePool;
import model.ResourceType;
import model.effect.CardEffect;
import model.effect.ConvertEffect;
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
 * The {@code canBuy} flag controls whether this entity is allowed to
 * purchase cards from the trading row (via {@link Shop}).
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
    private int landHandSize     = 3;
    private int landPurchaseCost = 1;
    private int expansionCost    = 3;

    private static int nextId = 1;

    private final int     id;
    private final String  type;
    private final String  name;
    private       boolean freePlay;
    private final boolean canAttack;
    private final boolean canExpandLands;
    private final boolean canExpandHands;
    private final boolean canBuy;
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

    /** Procedurally generated unique name (e.g. from WordPredictor). */
    private String uniqueName;

    /** The preset deck this player was initialised with (cards before any shuffling). */
    private List<Card> deckReference;

    public PseudoPlayer(String type, String name, int handSize,
                        boolean freePlay, boolean canAttack,
                        boolean canExpandLands, boolean canExpandHands,
                        boolean canBuyCards, boolean human) {
        this.id             = nextId++;
        this.type           = type;
        this.name           = name;
        this.handSize       = handSize;
        this.freePlay       = freePlay;
        this.canAttack      = canAttack;
        this.canExpandLands = canExpandLands;
        this.canExpandHands = canExpandHands;
        this.canBuy         = canBuyCards;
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
        PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow);
        for (CardEffect effect : card.getEffects()) {
            effect.applyWithContext(ctx);
        }
        hand.remove(card);
        discardPile.discard(card);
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
        PlayContext ctx = new PlayContext(pool, card, vulnerabilityTags, lastPlayedCards, tradingRow);
        for (CardEffect effect : card.getEffects()) {
            if (effect instanceof ConvertEffect ce) ce.applyBatches(pool, batches);
            else effect.applyWithContext(ctx);
        }
        hand.remove(card);
        discardPile.discard(card);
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

    // ── Discard ───────────────────────────────────────────────────────────────

    public List<Card> discardSelected() {
        List<Card> taken = hand.takeSelected();
        taken.forEach(discardPile::discard);
        return taken;
    }

    public void discardHand() {
        new ArrayList<>(hand.getCards()).forEach(card -> {
            hand.remove(card);
            discardPile.discard(card);
        });
    }

    // ── Exile ─────────────────────────────────────────────────────────────────

    public List<Card> exileSelected() {
        List<Card> taken = hand.takeSelected();
        taken.forEach(exilePile::exile);
        return taken;
    }

    // ── Reshuffle ─────────────────────────────────────────────────────────────

    public void reshuffleDiscard() {
        List<Card> cards = discardPile.takeAll();
        cards.forEach(c -> c.setFaceUp(false));
        cards.forEach(drawPile::add);
        drawPile.shuffle();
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
     * Draw up to {@code landHandSize} land cards, apply their effects to the pool,
     * and keep them in the land hand for display until the end of the turn.
     * Reshuffles the land discard pile into the land draw pile if needed.
     */
    public void autoPlayLands() {
        for (int i = 0; i < landHandSize; i++) {
            if (landDrawPile.isEmpty()) {
                if (landDiscardPile.isEmpty()) break;
                reshuffleLandDiscard();
            }
            Card land = landDrawPile.draw();
            if (land == null) break;
            land.setFaceUp(true);
            landHand.add(land);
            for (model.effect.CardEffect effect : land.getEffects()) {
                effect.apply(pool);
            }
        }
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
        if (suzerain == null) return;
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
     * Returns false (no side effects) if canBuy is false or the pool cannot afford.
     */
    public boolean buyCard(Card card) {
        if (!canBuy) return false;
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
    public boolean      isCanExpandLands()  { return canExpandLands; }
    public boolean      isCanExpandHands()  { return canExpandHands; }
    public boolean      isCanBuy()          { return canBuy; }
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
