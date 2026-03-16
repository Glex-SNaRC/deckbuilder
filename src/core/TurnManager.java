package core;

import model.Card;
import model.CardTemplate;
import model.ResourceType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Manages turn order for a list of {@link PseudoPlayer} participants.
 *
 * Human players wait for input; AI (non-human) players play their turn
 * automatically and synchronously as soon as the previous turn ends.
 */
public class TurnManager {

    private final List<PseudoPlayer> players = new ArrayList<>();
    private final GameLogger         logger;
    private       Shop               shop;
    private       Shop               buildingShop;
    private       List<CardTemplate> landTemplates = new ArrayList<>();
    private       Map<String, CardTemplate> cardLibrary;
    private int currentIndex = 0;

    /**
     * Optional UI callback fired when an AI action changes the human player's resources.
     * Parameters: (source AI player, resource deltas on human pool).
     */
    private BiConsumer<PseudoPlayer, Map<ResourceType, Integer>> humanResourceCallback;

    public TurnManager(PseudoPlayer firstPlayer, GameLogger logger) {
        this.logger = logger;
        players.add(firstPlayer);
    }

    public void addPlayer(PseudoPlayer player) {
        players.add(player);
    }

    public void setHumanResourceCallback(BiConsumer<PseudoPlayer, Map<ResourceType, Integer>> cb) {
        this.humanResourceCallback = cb;
    }

    public void setShop(Shop shop)         { this.shop = shop; }
    public void setBuildingShop(Shop shop) { this.buildingShop = shop; }
    public void setLandTemplates(List<CardTemplate> templates) { this.landTemplates = templates; }
    public void setCardLibrary(Map<String, CardTemplate> lib) { this.cardLibrary = lib; }

    public PseudoPlayer getCurrentPlayer() {
        return players.get(currentIndex);
    }

    /**
     * End the current player's turn:
     * 1. Discard hand, reset pool, draw {@code handSize} new cards.
     * 2. Advance to the next player.
     * 3. Auto-play any consecutive AI players until a human is reached.
     */
    public void endTurn() {
        logger.log("── Конец хода: " + getCurrentPlayer().getTurnLabel() + " ──");
        finishTurn(getCurrentPlayer());
        advance();
        while (!getCurrentPlayer().isHuman()) {
            if (allEliminated()) break;
            logger.log("── Ход игрока: " + getCurrentPlayer().getTurnLabel() + " ──");
            playAiTurn(getCurrentPlayer());
            finishTurn(getCurrentPlayer());
            advance();
            // If the human was eliminated during AI turns, stop the loop
            if (isHumanEliminated()) break;
        }
        if (!getCurrentPlayer().isEliminated()) {
            getCurrentPlayer().clearLastPlayedCards();
        }
        if (getCurrentPlayer().isHuman() && !getCurrentPlayer().isEliminated()) {
            logger.log("── Ваш ход ──");
        }
    }

    /** Check if the human player has been eliminated. */
    public boolean isHumanEliminated() {
        return players.stream().anyMatch(p -> p.isHuman() && p.isEliminated());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Discard remaining hand, reset pool, draw a fresh hand, then auto-play lands.
     *  For players that cannot attack, leftover ATTACK converts to DEFENSE.
     *  Vassals pay tribute before the pool is reset. */
    private void finishTurn(PseudoPlayer p) {
        int leftoverAttack = p.getPool().get(ResourceType.ATTACK);
        List<Card> mercenaries = p.discardHand();
        returnMercenariesToShop(mercenaries);
        p.discardLandHand();
        p.discardBuildingHand();
        if (p.isVassal()) p.payTribute();
        p.resetPool();
        p.getVulnerabilityTags().clear();
        p.clearTurnBuffs();
        if (!p.isCanAttack() && leftoverAttack > 0)
            p.getPool().add(ResourceType.DEFENSE, leftoverAttack);
        p.drawCards(p.getHandSize());
        p.autoPlayLands();
        p.drawBuildings();
        p.autoPlayFreeBuildings();
    }

    /**
     * AI plays every card it can afford (phase 1), then spends accumulated
     * resources according to its capability flags (phase 2).
     */
    private void playAiTurn(PseudoPlayer ai) {
        ai.clearLastPlayedCards();

        // Phase 1: play all affordable cards
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Card card : new ArrayList<>(ai.getHand().getCards())) {
                java.util.Map<ResourceType, Integer> before = GameLogger.snapshotPool(ai.getPool());
                if (ai.playCard(card)) {
                    routeTraveler(ai);
                    distributeVulnerabilityTags(card, ai);
                    String delta = GameLogger.poolDelta(before, ai.getPool());
                    String msg = ai.getDisplayName() + ": сыграна \"" + card.getName() + "\"";
                    if (!delta.isEmpty()) msg += ", " + delta;
                    logger.log(msg);
                    progress = true;
                    break; // list changed — restart iteration
                }
            }
        }

        // Phase 1.5: buy one card according to buyPriority
        if (ai.canBuy("Unit") && shop != null) {
            List<Card> row = new ArrayList<>(shop.getTradingRow().getCards());
            Card toBuy = ai.selectCardToBuy(row);
            if (toBuy != null && shop.hasCard(toBuy)) {
                shop.removeCard(toBuy);
                if (!ai.buyCard(toBuy)) {
                    shop.getTradingRow().add(toBuy); // rollback
                } else {
                    shop.refillTradingRow();
                    logger.log(ai.getDisplayName() + ": куплена \"" + toBuy.getName() + "\"");
                }
            }
        }

        // Phase 1.6: expand a hand with CONTROL if canExpandHands
        if (ai.isCanExpandHands()) {
            int control = ai.getPool().get(ResourceType.CONTROL);
            int cost    = ai.getExpansionCost();
            if (control >= cost) {
                if ("Lands".equalsIgnoreCase(ai.getHandPriority())) {
                    ai.getPool().add(ResourceType.CONTROL, -cost);
                    ai.setLandHandSize(ai.getLandHandSize() + 1);
                    ai.incrementExpansionCost();
                    logger.log(ai.getDisplayName() + ": рука земель расширена до " + ai.getLandHandSize());
                } else if ("Buildings".equalsIgnoreCase(ai.getHandPriority())) {
                    ai.getPool().add(ResourceType.CONTROL, -cost);
                    ai.setBuildingHandSize(ai.getBuildingHandSize() + 1);
                    ai.incrementExpansionCost();
                    logger.log(ai.getDisplayName() + ": рука построек расширена до " + ai.getBuildingHandSize());
                } else {
                    ai.getPool().add(ResourceType.CONTROL, -cost);
                    ai.setHandSize(ai.getHandSize() + 1);
                    ai.incrementExpansionCost();
                    logger.log(ai.getDisplayName() + ": рука персонажей расширена до " + ai.getHandSize());
                }
            }
        }

        // Phase 1.7: buy a random land if able (only for players not using BuyLands in attackPriority)
        boolean hasBuyLands = ai.getAttackPriority().stream()
            .anyMatch(r -> r.equalsIgnoreCase("BuyLands"));
        if (!hasBuyLands && ai.canBuy("Land") && !landTemplates.isEmpty()) {
            int cost = ai.getLandPurchaseCost();
            if (ai.getPool().get(ResourceType.ATTACK) >= cost) {
                List<CardTemplate> shuffled = new ArrayList<>(landTemplates);
                Collections.shuffle(shuffled);
                Card land = shuffled.get(0).toCard(ai.getLandCount());
                ai.getPool().add(ResourceType.ATTACK, -cost);
                ai.addLandCard(land);
                ai.incrementLandCost();
                logger.log(ai.getDisplayName() + ": куплена земля \"" + land.getName()
                    + "\" за " + cost + " Атаки");
            }
        }

        // Phase 1.8: buy a random affordable building if able
        if (ai.canBuy("Building") && buildingShop != null) {
            List<Card> bRow = new ArrayList<>(buildingShop.getTradingRow().getCards());
            Collections.shuffle(bRow);
            for (Card b : bRow) {
                if (!ai.getPool().canAfford(b.getBuyCost())) continue;
                // Check land requirements
                Map<String, Integer> landReq = b.getLandBuyCost();
                if (landReq != null && !landReq.isEmpty()) {
                    boolean hasLands = true;
                    for (Map.Entry<String, Integer> req : landReq.entrySet()) {
                        long have = countLandsOfType(ai, req.getKey());
                        if (have < req.getValue()) { hasLands = false; break; }
                    }
                    if (!hasLands) continue;
                    // Consume required lands
                    for (Map.Entry<String, Integer> req : landReq.entrySet()) {
                        consumeLands(ai, req.getKey(), req.getValue());
                    }
                }
                ai.getPool().deduct(b.getBuyCost());
                buildingShop.removeCard(b);
                ai.getBuildingDiscardPile().discard(b);
                buildingShop.refillTradingRow();
                logger.log(ai.getDisplayName() + ": куплено строение \"" + b.getName() + "\"");
                handleAiOnBuyTrigger(b, ai);
                break; // one building per turn
            }
        }

        // Phase 2: attack a target according to attackPriority
        if (ai.isCanAttack()) {
            // BuyLands: spend ATTACK on a land purchase before attacking
            if (hasBuyLands && ai.canBuy("Land") && !landTemplates.isEmpty()) {
                int landCost = ai.getLandPurchaseCost();
                if (ai.getPool().get(ResourceType.ATTACK) >= landCost) {
                    List<CardTemplate> shuffled = new ArrayList<>(landTemplates);
                    Collections.shuffle(shuffled);
                    Card land = shuffled.get(0).toCard(ai.getLandCount());
                    ai.getPool().add(ResourceType.ATTACK, -landCost);
                    ai.addLandCard(land);
                    ai.incrementLandCost();
                    logger.log(ai.getDisplayName() + ": куплена земля \"" + land.getName()
                        + "\" за " + landCost + " Атаки");
                }
            }
            int attack = ai.getPool().get(ResourceType.ATTACK);
            if (attack > 0) {
                List<PseudoPlayer> candidates = new ArrayList<>();
                for (PseudoPlayer p : players) {
                    if (p == ai || p.isEliminated()) continue;
                    // Vassals cannot attack their suzerain or co-vassals
                    if (ai.isVassal()) {
                        if (p == ai.getSuzerain()) continue;
                        if (p.isVassal() && p.getSuzerain() == ai.getSuzerain()) continue;
                    }
                    candidates.add(p);
                }
                PseudoPlayer target = ai.selectAttackTarget(candidates);
                if (target != null) {
                    int damage = resolveAttack(ai, target, attack);
                    if (damage > 0 && target.getHitPoints() == 0) {
                        handleConquest(ai, target);
                    }
                }
            }
        }

        // Phase 3: steal from human player if THEFT available
        int theft = ai.getPool().get(ResourceType.THEFT);
        if (theft > 0) {
            PseudoPlayer target = null;
            for (PseudoPlayer p : players) {
                if (p.isHuman()) { target = p; break; }
            }
            if (target != null) {
                Map<ResourceType, Integer> beforeHuman = GameLogger.snapshotPool(target.getPool());
                ai.getPool().add(ResourceType.THEFT, -theft);
                int defense  = target.getPool().get(ResourceType.DEFENSE);
                int absorbed = Math.min(theft, defense);
                if (absorbed > 0) target.getPool().add(ResourceType.DEFENSE, -absorbed);
                int remaining = theft - absorbed;
                int stolen    = Math.min(remaining, target.getPool().get(ResourceType.GOLD));
                if (stolen > 0) {
                    target.getPool().add(ResourceType.GOLD, -stolen);
                    ai.getPool().add(ResourceType.GOLD, stolen);
                }
                logger.log(ai.getDisplayName() + ": кража у " + target.getDisplayName()
                    + " — " + theft + " Кражи"
                    + (stolen > 0 ? ", украдено: " + stolen + " Золото" : ""));
                if (humanResourceCallback != null) {
                    fireHumanCallback(ai, beforeHuman, target.getPool());
                }
            }
        }
    }

    /**
     * When a military card (Infantry / Cavalry / Archery) is played,
     * each opponent receives one vulnerability tag of that class.
     */
    public void distributeVulnerabilityTags(Card card, PseudoPlayer source) {
        String cardClass = card.getCardClass();
        if (!"Infantry".equals(cardClass) && !"Cavalry".equals(cardClass)
                && !"Archery".equals(cardClass)) return;
        for (PseudoPlayer p : players) {
            if (p != source) p.addVulnerabilityTag(cardClass, 1);
        }
    }

    /**
     * Resolve an attack: deduct ATTACK from attacker, absorb DEFENSE, apply HP damage.
     * Returns actual damage dealt.
     */
    int resolveAttack(PseudoPlayer attacker, PseudoPlayer target, int attack) {
        Map<ResourceType, Integer> beforeTarget = target.isHuman()
                ? GameLogger.snapshotPool(target.getPool()) : null;
        attacker.getPool().add(ResourceType.ATTACK, -attack);
        int defense  = target.getPool().get(ResourceType.DEFENSE);
        int absorbed = Math.min(attack, defense);
        if (absorbed > 0) target.getPool().add(ResourceType.DEFENSE, -absorbed);
        int damage = attack - absorbed;
        if (damage > 0) target.setHitPoints(target.getHitPoints() - damage);
        logger.log(attacker.getDisplayName() + ": атака на " + target.getDisplayName()
            + " — " + attack + " Атаки"
            + (damage > 0 ? ", урон: " + damage : ""));
        if (beforeTarget != null && humanResourceCallback != null) {
            fireHumanCallback(attacker, beforeTarget, target.getPool());
        }
        return damage;
    }

    /**
     * Handle the outcome when an attacker brings a target's HP to 0.
     * - Suzerain kills own vassal → vassal eliminated.
     * - Anyone else → target becomes vassal of attacker (or changes suzerain).
     */
    void handleConquest(PseudoPlayer attacker, PseudoPlayer target) {
        if (target.getSuzerain() == attacker) {
            target.eliminate();
            logger.log(target.getDisplayName() + " выбыл из игры!");
        } else {
            if (target.getSuzerain() != null) target.clearSuzerain();
            target.setVassalOf(attacker);
            int restoredHp = (int) Math.ceil(target.getMaxHitPoints() * 0.6);
            target.setHitPoints(restoredHp);
            logger.log(target.getDisplayName() + " стал вассалом " + attacker.getDisplayName()
                + "! HP восстановлено до " + restoredHp);
        }
    }

    private void advance() {
        do {
            currentIndex = (currentIndex + 1) % players.size();
        } while (getCurrentPlayer().isEliminated() && !allEliminated());
    }

    private boolean allEliminated() {
        return players.stream().allMatch(PseudoPlayer::isEliminated);
    }

    // ── Mercenary / Traveler helpers ─────────────────────────────────────────

    /** Return mercenary cards to shop as fresh copies from the card library. */
    private void returnMercenariesToShop(List<Card> mercenaries) {
        if (mercenaries.isEmpty() || shop == null) return;
        for (Card merc : mercenaries) {
            String baseId = merc.getId();
            int lastUnderscore = baseId.lastIndexOf('_');
            if (lastUnderscore > 0) baseId = baseId.substring(0, lastUnderscore);
            CardTemplate tmpl = cardLibrary != null ? cardLibrary.get(baseId) : null;
            if (tmpl != null) {
                Card fresh = tmpl.toCard(new java.util.Random().nextInt(1000));
                shop.getShopDeck().add(fresh);
            } else {
                shop.getShopDeck().add(merc);
            }
            shop.refillTradingRow();
            logger.log("\"" + merc.getName() + "\" вернулся в магазин");
        }
    }

    /** Route a traveler card to a random opponent's discard pile. */
    private void routeTraveler(PseudoPlayer source) {
        Card trav = source.consumeLastTraveler();
        if (trav == null) return;
        List<PseudoPlayer> others = new ArrayList<>();
        for (PseudoPlayer p : players) {
            if (p != source && !p.isEliminated()) others.add(p);
        }
        if (!others.isEmpty()) {
            PseudoPlayer target = others.get(new java.util.Random().nextInt(others.size()));
            target.getDiscardPile().discard(trav);
            logger.log("\"" + trav.getName() + "\" уходит к " + target.getDisplayName());
        } else {
            source.getDiscardPile().discard(trav);
        }
    }

    // ── Callback helper ──────────────────────────────────────────────────────

    private void fireHumanCallback(PseudoPlayer source,
                                   Map<ResourceType, Integer> before,
                                   model.ResourcePool afterPool) {
        java.util.LinkedHashMap<ResourceType, Integer> delta = new java.util.LinkedHashMap<>();
        for (ResourceType rt : ResourceType.values()) {
            int diff = afterPool.get(rt) - before.getOrDefault(rt, 0);
            if (diff != 0) delta.put(rt, diff);
        }
        if (!delta.isEmpty()) {
            humanResourceCallback.accept(source, delta);
        }
    }

    // ── On-buy trigger for AI building purchase ────────────────────────────────

    private void handleAiOnBuyTrigger(Card buildingCard, PseudoPlayer buyer) {
        String baseId = buildingCard.getId();
        int u = baseId.lastIndexOf('_');
        if (u > 0) baseId = baseId.substring(0, u);
        String onBuyCardId = switch (baseId) {
            case "Stable" -> "Caravan";
            case "Tavern" -> "Adventurer";
            default -> null;
        };
        if (onBuyCardId == null || cardLibrary == null) return;
        CardTemplate tmpl = cardLibrary.get(onBuyCardId);
        if (tmpl == null) return;
        Card bonus = tmpl.toCard(new java.util.Random().nextInt(1000));
        buyer.getDiscardPile().discard(bonus);
        logger.log("\"" + bonus.getName() + "\" добавлен в колоду " + buyer.getDisplayName());
    }

    // ── Land helpers for AI building purchase ─────────────────────────────────

    private long countLandsOfType(PseudoPlayer p, String landType) {
        long count = 0;
        for (Card c : p.getLandHand().getCards()) {
            if (matchesLandType(c, landType)) count++;
        }
        return count;
    }

    private void consumeLands(PseudoPlayer p, String landType, int needed) {
        List<Card> toRemove = new ArrayList<>();
        for (Card c : p.getLandHand().getCards()) {
            if (toRemove.size() >= needed) break;
            if (matchesLandType(c, landType)) toRemove.add(c);
        }
        for (Card c : toRemove) {
            p.getLandHand().remove(c);
            p.getLandDiscardPile().discard(c);
        }
    }

    private static boolean matchesLandType(Card c, String landType) {
        if ("any".equalsIgnoreCase(landType)) return true;
        String id = c.getId();
        int u = id.lastIndexOf('_');
        String base = (u >= 0) ? id.substring(0, u) : id;
        return base.equalsIgnoreCase(landType);
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    public List<PseudoPlayer> getPlayers()      { return players; }
    public int                getCurrentIndex() { return currentIndex; }
}
