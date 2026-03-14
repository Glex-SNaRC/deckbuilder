package ui;

import core.DeckManager;
import core.GameLogger;
import javafx.animation.PauseTransition;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.util.Duration;
import model.Card;
import model.ResourceType;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Displays the human player's building hand — cards drawn this turn that
 * can be manually activated (played) by clicking.
 *
 * Also shows compact draw-pile and discard-pile indicators at the panel
 * edges, mirroring the pattern used by {@link LandHandView}.
 */
public class BuildingHandView extends ZoneView {

    private final DeckManager        manager;
    private final HBox               cardsBox;
    private final Label              titleLabel;
    private final CompactPileView    discardIndicator;
    private Set<String>              prevCardIds = new HashSet<>();

    public BuildingHandView(DeckManager manager) {
        super(manager.getHumanPlayer().getBuildingHand());
        this.manager = manager;

        titleLabel = new Label("Постройки");
        titleLabel.setStyle(
            "-fx-text-fill: #9370DB;"
          + "-fx-font-size: 11;"
          + "-fx-font-weight: bold;"
          + "-fx-padding: 2 0 0 0;"
        );

        cardsBox = new HBox(8);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(2, 8, 2, 8));
        HBox.setHgrow(cardsBox, Priority.ALWAYS);

        CompactPileView drawIndicator = new CompactPileView(
                manager.getHumanPlayer().getBuildingDrawPile(),    true,  "Добор",  "#200030");
        discardIndicator = new CompactPileView(
                manager.getHumanPlayer().getBuildingDiscardPile(), false, "Сброс",  "#200030");

        HBox row = new HBox(0, drawIndicator, cardsBox, discardIndicator);
        row.setAlignment(Pos.CENTER_LEFT);

        setAlignment(Pos.TOP_LEFT);
        setSpacing(0);
        setMaxWidth(Double.MAX_VALUE);
        setStyle("-fx-background-color: rgba(80,0,80,0.10);");
        getChildren().addAll(titleLabel, row);

        // Recheck affordability when pool changes
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refresh()
        );
        // Recheck when land hand changes (LAND_SYNERGY effects may become available)
        manager.getHumanPlayer().getLandHand().getCards().addListener(
            (ListChangeListener<Card>) c -> refresh()
        );
    }

    /** The compact discard pile view — used by BoardView to register the animation target. */
    public CompactPileView getBuildingDiscardView() {
        return discardIndicator;
    }

    @Override
    protected void refresh() {
        titleLabel.setText("Постройки (" + manager.getHumanPlayer().getBuildingHand().size() + ")");
        cardsBox.getChildren().clear();

        Set<String> currentIds = manager.getHumanPlayer().getBuildingHand().getCards()
                .stream().map(Card::getId).collect(Collectors.toSet());

        int delay = 0;
        for (Card card : manager.getHumanPlayer().getBuildingHand().getCards()) {
            CardView cv = new CardView(card);
            cv.update();

            boolean isNew = !prevCardIds.contains(card.getId());

            if (card.getPlayCost().isEmpty()) {
                if (card.isActivated()) {
                    // Already auto-played this turn — inactive until discarded
                    cv.setOpacity(0.45);
                    cv.setCursor(Cursor.DEFAULT);
                    // Show floating resource text (deferred so delta is stored by then)
                    final CardView anchor = cv;
                    final String cardId = card.getId();
                    PauseTransition wait = new PauseTransition(Duration.millis(delay + 200));
                    wait.setOnFinished(ev -> {
                        Map<ResourceType, Integer> delta =
                                manager.getHumanPlayer().consumeBuildingDelta(cardId);
                        if (delta != null && !delta.isEmpty()) {
                            ResourceFloater.floatAbove(anchor, delta);
                        }
                    });
                    wait.play();
                } else {
                    cv.setOpacity(0.85);
                    cv.setCursor(Cursor.DEFAULT);
                }
            } else {
                boolean canPlay = manager.getPool().canAfford(card.getPlayCost());
                if (canPlay) {
                    cv.setOpacity(1.0);
                    cv.setCursor(Cursor.HAND);
                    cv.setOnMouseEntered(e -> cv.setTranslateY(-8));
                    cv.setOnMouseExited(e  -> cv.setTranslateY(0));
                    cv.setOnMouseClicked(e -> {
                        Map<ResourceType, Integer> before = GameLogger.snapshotPool(manager.getPool());
                        CardAnimator.flyToBuildingDiscard(cv);
                        if (manager.playBuilding(card)) {
                            Map<ResourceType, Integer> delta = ResourceFloater.computeDelta(before, manager.getPool());
                            ResourceFloater.floatAbove(cv, delta);
                        }
                    });
                } else {
                    cv.setOpacity(0.45);
                    cv.setCursor(Cursor.DEFAULT);
                }
            }
            cardsBox.getChildren().add(cv);

            if (isNew) {
                CardAnimator.animateEntrance(cv, delay);
                delay += 40;
            }
        }
        prevCardIds = currentIds;
    }
}
