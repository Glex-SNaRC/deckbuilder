package ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import zones.ExilePile;

/**
 * Displays the exile pile with a red-tinted slot and a card count.
 * Exiled cards are permanently removed, so no individual card is shown.
 */
public class ExilePileView extends ZoneView {

    private final Label countLabel = new Label("0");

    public ExilePileView(ExilePile exilePile) {
        super(exilePile);

        Label title = new Label(exilePile.getName());
        title.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 11;");

        StackPane slot = new StackPane();
        slot.setPrefSize(CardView.CARD_W, CardView.CARD_H);
        slot.setStyle(
            "-fx-background-color: rgba(139,0,0,0.15);"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: #8B0000;"
          + "-fx-border-radius: 8;"
          + "-fx-border-style: dashed;"
          + "-fx-border-width: 2;"
        );

        Label icon = new Label("X");
        icon.setStyle(
            "-fx-text-fill: rgba(139,0,0,0.4);"
          + "-fx-font-size: 44;"
          + "-fx-font-weight: bold;"
        );

        countLabel.setStyle(
            "-fx-text-fill: #ff6b6b;"
          + "-fx-font-size: 22;"
          + "-fx-font-weight: bold;"
        );
        StackPane.setAlignment(countLabel, Pos.TOP_RIGHT);
        countLabel.setTranslateX(-8);
        countLabel.setTranslateY(8);

        slot.getChildren().addAll(icon, countLabel);

        setSpacing(6);
        setAlignment(Pos.CENTER);
        getChildren().addAll(title, slot);
        setStyle("-fx-padding: 8;");

        refresh();
    }

    @Override
    protected void refresh() {
        countLabel.setText(String.valueOf(zone.size()));
    }
}
