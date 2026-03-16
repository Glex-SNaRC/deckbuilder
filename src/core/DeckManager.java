package core;

import model.Card;
import model.CardTemplate;
import model.Cost;
import model.PseudoPlayerTemplate;
import model.ResourcePool;
import model.ResourceType;
import model.WinCondition;
import model.WinScenario;
import zones.*;

import java.util.Map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Coordinates the game: bridges {@link TurnManager} (player turns)
 * and {@link Shop} (the shared market).
 *
 * <p>Typical game loop:
 * <ol>
 *   <li>Construct with the full template registry and the human player id.
 *   <li>{@link #drawCards(int)} — draw opening hand
 *   <li>Player clicks a card → {@link #playCard(Card)} (called by HandView)
 *   <li>{@link #endTurn()} — discard hand, draw new hand, pass to next player
 * </ol>
 */
public class DeckManager {

    private final GameLogger       logger       = new GameLogger();
    private final TurnManager      turnManager;
    private final Shop             shop         = new Shop();
    private final Shop             buildingShop = new Shop();
    private       util.WordPredictor namePredictor;
    private       List<CardTemplate>              landTemplates = new ArrayList<>();
    private final Map<String, PseudoPlayerTemplate> playerTemplates;
    private final Map<String, CardTemplate>         cardLibrary;
    private       WinScenario                        winScenario;

    /**
     * Initialise the game with the full template registries.
     * The human player is created directly from the {@code humanId} template:
     * hand size, expansion costs, and buy/attack priorities are all read from JSON.
     *
     * @param templates  all pseudo-player templates (id → template)
     * @param library    full card template library (id → template)
     * @param humanId    id of the template to use for the human player
     * @throws IllegalArgumentException if {@code humanId} is not in {@code templates}
     */
    public DeckManager(Map<String, PseudoPlayerTemplate> templates,
                       Map<String, CardTemplate> library,
                       String humanId) {
        this.playerTemplates = templates;
        this.cardLibrary     = library;

        PseudoPlayerTemplate humanTmpl = templates.get(humanId);
        if (humanTmpl == null)
            throw new IllegalArgumentException(
                "Unknown human player id \"" + humanId + "\". Available ids: " + templates.keySet());

        PseudoPlayer human = humanTmpl.toPseudoPlayer(true);

        List<Card> deck = new ArrayList<>();
        if (humanTmpl.deck != null && !humanTmpl.deck.isEmpty())
            deck.addAll(CardLoader.loadFromRefs(humanTmpl.deck, library));
        deck.addAll(humanTmpl.buildClanCards(library));
        if (!deck.isEmpty()) human.setupDeck(deck);

        this.turnManager = new TurnManager(human, logger);
        this.turnManager.setShop(shop);
        this.turnManager.setCardLibrary(library);
    }

    /** Convenience accessor for the current player. */
    private PseudoPlayer current() { return turnManager.getCurrentPlayer(); }

    // ── Setup ─────────────────────────────────────────────────────────────────

    public void setupShop(List<Card> shopCards) {
        shop.setupShop(shopCards);
        current().setTradingRow(shop.getTradingRow());
    }
    public void refillTradingRow() { shop.refillTradingRow(); }

    public void setNamePredictor(util.WordPredictor predictor) { this.namePredictor = predictor; }

    /** Register available building cards and set up the building trading row. */
    public void setupBuildings(List<Card> shopCards) {
        buildingShop.setupShop(shopCards);
        turnManager.setBuildingShop(buildingShop);
    }

    /** Register available land card templates (loaded from lands.json). */
    public void setupLands(List<CardTemplate> templates) {
        this.landTemplates = new ArrayList<>(templates);
        turnManager.setLandTemplates(this.landTemplates);
    }

    /**
     * Create a non-human player from the template registry, build its deck,
     * register it with the turn manager, and return it.
     *
     * @throws IllegalArgumentException if {@code id} is not in the registry
     */
    public PseudoPlayer addPlayerById(String id) {
        PseudoPlayerTemplate tmpl = playerTemplates.get(id);
        if (tmpl == null)
            throw new IllegalArgumentException(
                "Unknown player id \"" + id + "\". Available ids: " + playerTemplates.keySet());
        PseudoPlayer player = tmpl.toPseudoPlayer(false);
        List<Card> deck = new ArrayList<>();
        if (tmpl.deck != null && !tmpl.deck.isEmpty())
            deck.addAll(CardLoader.loadFromRefs(tmpl.deck, cardLibrary));
        deck.addAll(tmpl.buildClanCards(cardLibrary));
        if (!deck.isEmpty()) player.setupDeck(deck);
        if (namePredictor != null)
            player.setUniqueName(namePredictor.newWord(true, true));
        player.setTradingRow(shop.getTradingRow());
        turnManager.addPlayer(player);
        return player;
    }

    /** Register an additional participant with trading row wired in. */
    public void addPlayer(PseudoPlayer player) {
        player.setTradingRow(shop.getTradingRow());
        turnManager.addPlayer(player);
    }

    // ── Draw ──────────────────────────────────────────────────────────────────

    public List<Card> drawCards(int count) { return current().drawCards(count); }

    // ── Play ──────────────────────────────────────────────────────────────────

    public boolean playCard(Card card) {
        Map<ResourceType, Integer> before = GameLogger.snapshotPool(current().getPool());
        boolean played = current().playCard(card);
        if (played) {
            routeTraveler(current());
            turnManager.distributeVulnerabilityTags(card, current());
            String delta = GameLogger.poolDelta(before, current().getPool());
            String msg = current().getDisplayName() + ": сыграна \"" + card.getName() + "\"";
            if (!delta.isEmpty()) msg += ", " + delta;
            logger.log(msg);
        }
        return played;
    }

    public boolean playCardWithBatches(Card card, int batches) {
        Map<ResourceType, Integer> before = GameLogger.snapshotPool(current().getPool());
        boolean played = current().playCardWithBatches(card, batches);
        if (played) {
            routeTraveler(current());
            turnManager.distributeVulnerabilityTags(card, current());
            String delta = GameLogger.poolDelta(before, current().getPool());
            String msg = current().getDisplayName() + ": сыграна \"" + card.getName() + "\"";
            if (!delta.isEmpty()) msg += ", " + delta;
            logger.log(msg);
        }
        return played;
    }

    public List<Card> playSelected()      { return current().playSelected(); }

    // ── Traveler ────────────────────────────────────────────────────────────

    /** Route a traveler card to a random opponent's discard pile. */
    private void routeTraveler(PseudoPlayer source) {
        Card traveler = source.consumeLastTraveler();
        if (traveler == null) return;
        List<PseudoPlayer> others = new java.util.ArrayList<>();
        for (PseudoPlayer p : turnManager.getPlayers()) {
            if (p != source && !p.isEliminated()) others.add(p);
        }
        if (!others.isEmpty()) {
            PseudoPlayer target = others.get(new java.util.Random().nextInt(others.size()));
            target.getDiscardPile().discard(traveler);
            logger.log("\"" + traveler.getName() + "\" уходит к " + target.getDisplayName());
        } else {
            source.getDiscardPile().discard(traveler);
        }
    }

    // ── Discard ───────────────────────────────────────────────────────────────

    public List<Card> discardSelected() { return current().discardSelected(); }
    public void       discardHand()     { current().discardHand(); }

    // ── Exile ─────────────────────────────────────────────────────────────────

    public List<Card> exileSelected() { return current().exileSelected(); }

    // ── Reshuffle ─────────────────────────────────────────────────────────────

    public void reshuffleDiscard() { current().reshuffleDiscard(); }

    // ── Resource pool ─────────────────────────────────────────────────────────

    public void resetPool() { current().resetPool(); }

    // ── Turn ──────────────────────────────────────────────────────────────────

    /** End the current player's turn and advance to the next (auto-playing AI turns). */
    public void endTurn() { turnManager.endTurn(); }

    // ── Buy ──────────────────────────────────────────────────────────────────

    /**
     * Attempt to buy {@code card} from the trading row.
     * Checks shop availability, then delegates payment and receipt to the current player.
     * Rolls back if the player cannot complete the purchase.
     */
    public boolean buyCard(Card card) {
        if (!shop.hasCard(card)) return false;
        shop.removeCard(card);
        if (!current().buyCard(card)) {
            shop.getTradingRow().add(card); // rollback
            return false;
        }
        shop.refillTradingRow();
        logger.log(current().getDisplayName() + ": куплена \"" + card.getName() + "\"");
        return true;
    }

    // ── Lands ─────────────────────────────────────────────────────────────────

    /**
     * Pick 3 different random land types and return fresh Card instances to offer.
     * Returns empty list if fewer than 3 land templates are loaded.
     */
    public List<Card> offerLandCards() {
        if (landTemplates.size() < 3) return new ArrayList<>();
        List<CardTemplate> shuffled = new ArrayList<>(landTemplates);
        Collections.shuffle(shuffled);
        List<Card> offer = new ArrayList<>();
        offer.add(shuffled.get(0).toCard(0));
        offer.add(shuffled.get(1).toCard(1));
        offer.add(shuffled.get(2).toCard(2));
        return offer;
    }

    /**
     * Buy a land card for the human player.
     * Deducts the current ATTACK cost; returns false if unaffordable.
     */
    public boolean buyLand(Card land) {
        PseudoPlayer human = getHumanPlayer();
        int cost = human.getLandPurchaseCost();
        Cost attackCost = new Cost(Map.of(ResourceType.ATTACK, cost));
        if (!human.getPool().canAfford(attackCost)) return false;
        human.getPool().deduct(attackCost);
        human.addLandCard(land);
        human.incrementLandCost();
        logger.log(human.getDisplayName() + ": куплена земля \"" + land.getName() + "\" за " + cost + " Атаки");
        return true;
    }

    public int     getLandPurchaseCost()  { return getHumanPlayer().getLandPurchaseCost(); }
    public int     getLandCount()         { return getHumanPlayer().getLandCount(); }
    public void    setWinScenario(WinScenario s) { this.winScenario = s; }
    public WinScenario getWinScenario()          { return winScenario; }

    public boolean checkWin() {
        if (winScenario == null) return getHumanPlayer().getTotalLandCount() >= 5;
        return winScenario.evaluate(getHumanPlayer(), turnManager.getPlayers());
    }

    public String getWinMessage() {
        if (winScenario != null) {
            WinCondition matched = winScenario.getMatchedCondition(
                    getHumanPlayer(), turnManager.getPlayers());
            if (matched != null && matched.description != null && !matched.description.isBlank())
                return matched.description;
            if (!winScenario.description.isBlank())
                return winScenario.description;
        }
        return "Вы контролируете 5 земель!";
    }

    public int getExpansionCost() { return getHumanPlayer().getExpansionCost(); }

    /**
     * Human player spends {@code attackAmount} ATTACK against {@code target}.
     * Target's DEFENSE absorbs as much as possible; remainder reduces HP.
     * If damage brings target to 0 HP, conquest is handled automatically.
     */
    public void attackPlayer(PseudoPlayer target, int attackAmount) {
        if (attackAmount <= 0) return;
        int damage = turnManager.resolveAttack(getHumanPlayer(), target, attackAmount);
        if (damage > 0 && target.getHitPoints() == 0) {
            turnManager.handleConquest(getHumanPlayer(), target);
        }
    }

    /**
     * Returns true if the human player is allowed to attack {@code target}.
     * Vassals cannot attack their suzerain or co-vassals.
     */
    public boolean canHumanAttack(PseudoPlayer target) {
        PseudoPlayer human = getHumanPlayer();
        if (human.isVassal()) {
            if (target == human.getSuzerain()) return false;
            if (target.isVassal() && target.getSuzerain() == human.getSuzerain()) return false;
        }
        return true;
    }

    /**
     * Human player spends {@code theftAmount} THEFT against {@code target}.
     * Target's DEFENSE absorbs as much as possible; remainder steals GOLD from the target.
     */
    public void stealFromPlayer(PseudoPlayer target, int theftAmount) {
        if (theftAmount <= 0) return;
        PseudoPlayer human = getHumanPlayer();
        human.getPool().add(ResourceType.THEFT, -theftAmount);
        int defense  = target.getPool().get(ResourceType.DEFENSE);
        int absorbed = Math.min(theftAmount, defense);
        if (absorbed > 0) target.getPool().add(ResourceType.DEFENSE, -absorbed);
        int remaining = theftAmount - absorbed;
        int stolen    = Math.min(remaining, target.getPool().get(ResourceType.GOLD));
        if (stolen > 0) {
            target.getPool().add(ResourceType.GOLD, -stolen);
            human.getPool().add(ResourceType.GOLD, stolen);
        }
        logger.log(human.getDisplayName() + ": кража у " + target.getDisplayName()
            + " — " + theftAmount + " Кражи"
            + (stolen > 0 ? ", украдено: " + stolen + " Золото" : ""));
    }

    // ── Diplomacy / gifts ─────────────────────────────────────────────────────

    /**
     * Full cost to gift {@code resource} from {@code donor} to {@code target}.
     * Formula: internal base cost (per resource, rises with each gift) + donor's vassal count.
     */
    public int getGiftCost(PseudoPlayer donor, PseudoPlayer target, ResourceType resource) {
        return target.getInternalGiftCost(resource) + donor.getVassals().size();
    }

    /**
     * Donor spends resources to gift to target, raising donor's influence on target by 1.
     * If influence reaches target's autonomy, target becomes donor's vassal diplomatically.
     * Returns false (no side effects) if donor cannot afford the cost.
     */
    public boolean giftToPlayer(PseudoPlayer donor, PseudoPlayer target, ResourceType resource) {
        int cost = getGiftCost(donor, target, resource);
        Cost c = new Cost(Map.of(resource, cost));
        if (!donor.getPool().canAfford(c)) return false;
        donor.getPool().deduct(c);
        target.addInfluence(String.valueOf(donor.getId()), 1, donor);
        target.incrementGiftCost(resource);
        logger.log("Подарок: " + resource.getDisplayName() + " \u00d7" + cost
                   + " \u043e\u0442 " + donor.getDisplayName()
                   + " \u2192 " + target.getDisplayName()
                   + " (\u0412\u043b\u0438\u044f\u043d\u0438\u0435: " + target.getInfluenceFrom(String.valueOf(donor.getId()))
                   + "/" + target.getAutonomy() + ")");
        return true;
    }

    /** Increase the human player's character hand size by 1, spending CONTROL equal to expansion cost. */
    public void expandHandSize() {
        PseudoPlayer human = getHumanPlayer();
        human.getPool().add(ResourceType.CONTROL, -human.getExpansionCost());
        human.setHandSize(human.getHandSize() + 1);
        human.incrementExpansionCost();
        logger.log(human.getDisplayName() + ": рука персонажей расширена до " + human.getHandSize());
    }

    /** Increase the human player's land hand size by 1, spending CONTROL equal to expansion cost. */
    public void expandLandHandSize() {
        PseudoPlayer human = getHumanPlayer();
        human.getPool().add(ResourceType.CONTROL, -human.getExpansionCost());
        human.setLandHandSize(human.getLandHandSize() + 1);
        human.incrementExpansionCost();
        logger.log(human.getDisplayName() + ": рука земель расширена до " + human.getLandHandSize());
    }

    /** Increase the human player's building hand size by 1, spending CONTROL equal to expansion cost. */
    public void expandBuildingHandSize() {
        PseudoPlayer human = getHumanPlayer();
        human.getPool().add(ResourceType.CONTROL, -human.getExpansionCost());
        human.setBuildingHandSize(human.getBuildingHandSize() + 1);
        human.incrementExpansionCost();
        logger.log(human.getDisplayName() + ": рука построек расширена до " + human.getBuildingHandSize());
    }

    /**
     * Attempt to buy a building from the building trading row.
     * Checks resource cost AND land hand requirements; matching lands are discarded on success.
     */
    public boolean buyBuilding(Card card) {
        PseudoPlayer human = getHumanPlayer();
        if (!buildingShop.hasCard(card)) return false;
        if (!human.getPool().canAfford(card.getBuyCost())) return false;
        // Check land requirements
        Map<String, Integer> landReq = card.getLandBuyCost();
        if (landReq != null && !landReq.isEmpty()) {
            for (Map.Entry<String, Integer> req : landReq.entrySet()) {
                long have = countLandsOfType(human.getLandHand(), req.getKey());
                if (have < req.getValue()) return false;
            }
        }
        // Consume required lands
        if (landReq != null && !landReq.isEmpty()) {
            for (Map.Entry<String, Integer> req : landReq.entrySet()) {
                int needed = req.getValue();
                List<Card> available = landsOfType(human.getLandHand(), req.getKey());
                for (int i = 0; i < needed && i < available.size(); i++) {
                    human.getLandHand().remove(available.get(i));
                    human.getLandDiscardPile().discard(available.get(i));
                }
            }
        }
        human.getPool().deduct(card.getBuyCost());
        buildingShop.removeCard(card);
        human.getBuildingDiscardPile().discard(card);
        buildingShop.refillTradingRow();
        logger.log(human.getDisplayName() + ": куплено строение \"" + card.getName() + "\"");

        // On-buy trigger: create a bonus card and add to discard
        handleOnBuyTrigger(card, human);

        return true;
    }

    /**
     * If the building template has an onBuyCardId, create that card
     * and add it to the buyer's discard pile.
     */
    private void handleOnBuyTrigger(Card buildingCard, PseudoPlayer buyer) {
        String baseId = buildingCard.getId();
        int u = baseId.lastIndexOf('_');
        if (u > 0) baseId = baseId.substring(0, u);
        String onBuyCardId = getOnBuyCardId(baseId);
        if (onBuyCardId == null) return;
        CardTemplate unitTmpl = cardLibrary.get(onBuyCardId);
        if (unitTmpl == null) return;
        Card bonus = unitTmpl.toCard(new java.util.Random().nextInt(1000));
        buyer.getDiscardPile().discard(bonus);
        logger.log("\"" + bonus.getName() + "\" добавлен в колоду " + buyer.getDisplayName());
    }

    /** Map building base IDs to their on-buy card IDs. */
    private String getOnBuyCardId(String buildingBaseId) {
        return switch (buildingBaseId) {
            case "Stable" -> "Caravan";
            case "Tavern" -> "Adventurer";
            default -> null;
        };
    }

    /** Activate a building card from the human player's building hand. */
    public boolean playBuilding(Card card) {
        Map<ResourceType, Integer> before = GameLogger.snapshotPool(getHumanPlayer().getPool());
        boolean played = getHumanPlayer().playBuilding(card);
        if (played) {
            String delta = GameLogger.poolDelta(before, getHumanPlayer().getPool());
            String msg = getHumanPlayer().getDisplayName() + ": активировано строение \"" + card.getName() + "\"";
            if (!delta.isEmpty()) msg += ", " + delta;
            logger.log(msg);
        }
        return played;
    }

    private long countLandsOfType(zones.Zone landHand, String landType) {
        return landsOfType(landHand, landType).size();
    }

    private List<Card> landsOfType(zones.Zone landHand, String landType) {
        List<Card> result = new ArrayList<>();
        for (Card c : landHand.getCards()) {
            if (matchesLandType(c, landType)) result.add(c);
        }
        return result;
    }

    private static boolean matchesLandType(Card c, String landType) {
        if ("any".equalsIgnoreCase(landType)) return true;
        String id = c.getId();
        int u = id.lastIndexOf('_');
        String base = (u >= 0) ? id.substring(0, u) : id;
        return base.equalsIgnoreCase(landType);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public DrawPile     getDrawPile()            { return current().getDrawPile(); }
    public Hand         getHand()                { return current().getHand(); }
    public DiscardPile  getDiscardPile()         { return current().getDiscardPile(); }
    public ExilePile    getExilePile()           { return current().getExilePile(); }
    public ResourcePool getPool()                { return getHumanPlayer().getPool(); }
    public DrawPile     getShopDeck()            { return shop.getShopDeck(); }
    public TradingRow   getTradingRow()          { return shop.getTradingRow(); }
    public TradingRow   getBuildingTradingRow()  { return buildingShop.getTradingRow(); }
    public DrawPile     getBuildingShopDeck()    { return buildingShop.getShopDeck(); }

    public PseudoPlayer getPlayer()      { return current(); }
    public PseudoPlayer getHumanPlayer() { return turnManager.getPlayers().get(0); }
    public TurnManager  getTurnManager() { return turnManager; }
    public Shop         getShop()        { return shop; }
    public GameLogger   getLogger()      { return logger; }
}
