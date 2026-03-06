package ui;

import core.DeckManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import model.Card;
import model.effect.ConvertEffect;
import zones.Hand;

/**
 * Displays the player's hand as a row of overlapping cards.
 *
 * <ul>
 *   <li>Cards overlap with a negative HBox spacing to simulate a fan.</li>
 *   <li>Clicking a card plays it immediately via {@link DeckManager#playCard(Card)}.</li>
 *   <li>Later cards in the list appear on top (typical right-hand convention).</li>
 * </ul>
 */
public class HandView extends ZoneView {

    private static final double OVERLAP = -28;  // negative spacing for fan effect

    private final Hand        hand;
    private final DeckManager manager;
    private final Label       titleLabel;
    private final HBox        cardsBox;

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

    /** Full rebuild: creates a CardView node for each card in hand. */
    @Override
    protected void refresh() {
        titleLabel.setText("Hand (" + hand.size() + " card"
                + (hand.size() == 1 ? "" : "s") + ")");
        cardsBox.getChildren().clear();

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
                    new ConvertDialog(ce, available, owner,
                        batches -> manager.playCardWithBatches(card, batches)).show();
                } else {
                    manager.playCard(card);
                }
            });

            cardsBox.getChildren().add(cv);
        }
    }
}
