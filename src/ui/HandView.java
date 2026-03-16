package ui;

import core.DeckManager;
import core.GameLogger;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import model.Card;
import model.ResourceType;
import model.effect.ConvertEffect;
import zones.Hand;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Displays the player's hand as a row of overlapping cards.
 *
 * <ul>
 *   <li>Cards overlap with negative HBox spacing to simulate a fan.</li>
 *   <li>Clicking a card plays it with a fly animation to the discard pile.</li>
 *   <li>Newly drawn cards animate in from the draw pile position (staggered).</li>
 *   <li>{@link #animateDiscardAll(Runnable)} plays a batch discard animation
 *       before the turn actually ends.</li>
 * </ul>
 */
public class HandView extends ZoneView {

    private static final double OVERLAP = -28;

    private final Hand        hand;
    private final DeckManager manager;
    private final Label       titleLabel;
    private final HBox        cardsBox;

    /** Prevents refresh() from rebuilding during the discard-all animation. */
    private boolean    suppressRefresh = false;
    private Set<String> prevCardIds    = new HashSet<>();

    public HandView(Hand hand, DeckManager manager) {
        super(hand);
        this.hand    = hand;
        this.manager = manager;

        titleLabel = new Label("Hand (0 cards)");
        titleLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 11;");

        cardsBox = new HBox(OVERLAP);
        cardsBox.setAlignment(Pos.BOTTOM_CENTER);
        cardsBox.setPadding(new Insets(24, 40, 8, 40));

        ScrollPane scroll = new ScrollPane(cardsBox);
        scroll.setFitToHeight(true);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setPrefHeight(210);

        setAlignment(Pos.TOP_CENTER);
        setSpacing(4);
        getChildren().addAll(titleLabel, scroll);
        setStyle("-fx-padding: 8;");

        refresh();
    }

    // ── ZoneView ──────────────────────────────────────────────────────────────

    @Override
    protected void refresh() {
        if (suppressRefresh) return;

        titleLabel.setText("Hand (" + hand.size() + " card"
                + (hand.size() == 1 ? "" : "s") + ")");

        Set<String> currentIds = hand.getCards().stream()
                .map(Card::getId).collect(Collectors.toSet());

        cardsBox.getChildren().clear();

        int delay = 0;
        for (Card card : hand.getCards()) {
            CardView cv = new CardView(card);
            cv.update();
            cv.setCursor(Cursor.HAND);

            cv.setOnMouseEntered(e -> { cv.setViewOrder(-1.0); cv.setTranslateY(-16); });
            cv.setOnMouseExited(e  -> { cv.setViewOrder( 0.0); cv.setTranslateY(  0); });
            cv.setOnMouseClicked(e -> {
                ConvertEffect ce = card.getEffects().stream()
                    .filter(ef -> ef instanceof ConvertEffect)
                    .map(ef -> (ConvertEffect) ef)
                    .findFirst().orElse(null);
                if (ce != null) {
                    int available = manager.getPool().get(ce.getFrom());
                    if (available < ce.getPer()) return;
                    Stage owner = (Stage) cv.getScene().getWindow();
                    new ConvertDialog(ce, available, owner, batches -> {
                        Map<ResourceType, Integer> before = GameLogger.snapshotPool(manager.getPool());
                        suppressRefresh = true;
                        if (manager.playCardWithBatches(card, batches)) {
                            CardAnimator.flyToCharacterDiscard(cv);
                            Map<ResourceType, Integer> delta = ResourceFloater.computeDelta(before, manager.getPool());
                            ResourceFloater.floatAbove(cv, delta);
                        }
                        suppressRefresh = false;
                        refresh();
                    }).show();
                } else {
                    Map<ResourceType, Integer> before = GameLogger.snapshotPool(manager.getPool());
                    suppressRefresh = true;
                    if (manager.playCard(card)) {
                        CardAnimator.flyToCharacterDiscard(cv);
                        Map<ResourceType, Integer> delta = ResourceFloater.computeDelta(before, manager.getPool());
                        ResourceFloater.floatAbove(cv, delta);
                    }
                    suppressRefresh = false;
                    refresh();
                }
            });

            cardsBox.getChildren().add(cv);

            if (!prevCardIds.contains(card.getId())) {
                CardAnimator.animateDrawFromPile(cv, delay);
                delay += 50;
            }
        }
        prevCardIds = currentIds;
    }

    // ── Batch discard animation ────────────────────────────────────────────────

    /**
     * Animate all current hand cards flying to the discard pile, then invoke
     * {@code onComplete} (which should call {@code manager.endTurn()}).
     * The actual model is NOT touched here — endTurn() will do that.
     *
     * <p>If the glass pane is unavailable or the hand is empty, {@code onComplete}
     * is called immediately.
     */
    public void animateDiscardAll(Runnable onComplete) {
        List<javafx.scene.Node> nodes = new ArrayList<>(cardsBox.getChildren());

        if (nodes.isEmpty() || CardAnimator.getGlassPane() == null) {
            onComplete.run();
            return;
        }

        // Snapshot each card and place ghosts on the glass pane
        List<ImageView> ghosts = new ArrayList<>();
        for (javafx.scene.Node node : nodes) {
            WritableImage img = node.snapshot(null, null);
            ImageView ghost = new ImageView(img);
            Bounds b = node.localToScene(node.getBoundsInLocal());
            ghost.setLayoutX(b.getMinX());
            ghost.setLayoutY(b.getMinY());
            CardAnimator.getGlassPane().getChildren().add(ghost);
            ghosts.add(ghost);
        }

        // Suppress model-driven refreshes until the animation callback fires
        suppressRefresh = true;
        cardsBox.getChildren().clear();
        prevCardIds = new HashSet<>();

        AtomicInteger done = new AtomicInteger(0);
        int total = ghosts.size();

        for (int i = 0; i < ghosts.size(); i++) {
            ImageView ghost = ghosts.get(i);
            int idx = i;
            CardAnimator.flyGhostToCharacterDiscard(ghost, idx * 35, () -> {
                if (done.incrementAndGet() == total) {
                    // All ghosts landed — now run the actual game turn
                    suppressRefresh = false;
                    onComplete.run();
                }
            });
        }
    }
}
