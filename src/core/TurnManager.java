package core;

import model.Card;
import model.CardTemplate;
import model.ResourceType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
    private       List<CardTemplate> landTemplates = new ArrayList<>();
    private int currentIndex = 0;

    public TurnManager(PseudoPlayer firstPlayer, GameLogger logger) {
        this.logger = logger;
        players.add(firstPlayer);
    }

    public void addPlayer(PseudoPlayer player) {
        players.add(player);
    }

    public void setShop(Shop shop) { this.shop = shop; }
    public void setLandTemplates(List<CardTemplate> templates) { this.landTemplates = templates; }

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
            logger.log("── Ход игрока: " + getCurrentPlayer().getTurnLabel() + " ──");
            playAiTurn(getCurrentPlayer());
            finishTurn(getCurrentPlayer());
            advance();
        }
        getCurrentPlayer().clearLastPlayedCards();
        logger.log("── Ваш ход ──");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Discard remaining hand, reset pool, draw a fresh hand, then auto-play lands.
     *  For players that cannot attack, leftover ATTACK converts to DEFENSE.
     *  Vassals pay tribute before the pool is reset. */
    private void finishTurn(PseudoPlayer p) {
        int leftoverAttack = p.getPool().get(ResourceType.ATTACK);
        p.discardHand();
        p.discardLandHand();
        p.discardBuildingHand();
        if (p.isVassal()) p.payTribute();
        p.resetPool();
        p.getVulnerabilityTags().clear();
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
        if (ai.isCanBuy() && shop != null) {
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
        if (!hasBuyLands && ai.isCanExpandLands() && !landTemplates.isEmpty()) {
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

        // Phase 2: attack a target according to attackPriority
        if (ai.isCanAttack()) {
            // BuyLands: spend ATTACK on a land purchase before attacking
            if (hasBuyLands && ai.isCanExpandLands() && !landTemplates.isEmpty()) {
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
        attacker.getPool().add(ResourceType.ATTACK, -attack);
        int defense  = target.getPool().get(ResourceType.DEFENSE);
        int absorbed = Math.min(attack, defense);
        if (absorbed > 0) target.getPool().add(ResourceType.DEFENSE, -absorbed);
        int damage = attack - absorbed;
        if (damage > 0) target.setHitPoints(target.getHitPoints() - damage);
        logger.log(attacker.getDisplayName() + ": атака на " + target.getDisplayName()
            + " — " + attack + " Атаки"
            + (damage > 0 ? ", урон: " + damage : ""));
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

    // ── Accessors ─────────────────────────────────────────────────────────────

    public List<PseudoPlayer> getPlayers()      { return players; }
    public int                getCurrentIndex() { return currentIndex; }
}
