package ui;

import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import model.Card;
import zones.DiscardPile;

import java.util.ArrayList;

/**
 * Displays the discard pile: shows the top card face-up, or an empty slot.
 * A small badge in the corner shows the total discard count.
 */
public class DiscardPileView extends ZoneView {

    private final StackPane slot       = new StackPane();
    private final Label     countBadge = new Label("0");

    public DiscardPileView(DiscardPile discardPile) {
        super(discardPile);

        Label title = new Label(discardPile.getName());
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.7); -fx-font-size: 11;");

        slot.setPrefSize(CardView.CARD_W, CardView.CARD_H);
        slot.setStyle(
            "-fx-background-color: rgba(255,255,255,0.04);"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: rgba(255,255,255,0.18);"
          + "-fx-border-radius: 8;"
          + "-fx-border-style: dashed;"
          + "-fx-border-width: 2;"
        );

        countBadge.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.55);"
          + "-fx-font-size: 10;"
          + "-fx-background-color: rgba(0,0,0,0.5);"
          + "-fx-background-radius: 4;"
          + "-fx-padding: 1 4;"
        );
        StackPane.setAlignment(countBadge, Pos.BOTTOM_RIGHT);
        countBadge.setTranslateX(-4);
        countBadge.setTranslateY(-4);

        setSpacing(6);
        setAlignment(Pos.CENTER);
        getChildren().addAll(title, slot);
        setStyle("-fx-padding: 8;");

        slot.setCursor(Cursor.HAND);
        slot.setOnMouseClicked(e -> CardTooltip.showPileBrowser(
            new ArrayList<>(zone.getCards()), zone.getName()));

        refresh();
    }

    @Override
    protected void refresh() {
        slot.getChildren().clear();
        Card top = ((DiscardPile) zone).topCard();
        if (top != null) {
            CardView cv = new CardView(top);
            cv.update();
            slot.getChildren().add(cv);
        } else {
            Label empty = new Label("Empty");
            empty.setStyle("-fx-text-fill: rgba(255,255,255,0.25); -fx-font-size: 12;");
            slot.getChildren().add(empty);
        }
        // Always show count badge on top
        countBadge.setText(zone.size() + " cards");
        slot.getChildren().add(countBadge);
    }
}
