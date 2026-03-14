package ui;

import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import zones.DrawPile;

import java.util.ArrayList;

/**
 * Displays the draw pile as a face-down stack with a card count.
 * A slight stagger effect (3 offset layers) hints at card depth.
 */
public class DrawPileView extends ZoneView {

    private final Label countLabel = new Label("0");
    private final StackPane stack  = new StackPane();

    public DrawPileView(DrawPile drawPile) {
        super(drawPile);

        Label title = new Label(drawPile.getName());
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.7); -fx-font-size: 11;");

        // Stagger layers to simulate depth
        for (int i = 2; i >= 0; i--) {
            Region layer = new Region();
            layer.setPrefSize(CardView.CARD_W, CardView.CARD_H);
            layer.setTranslateX(i * 2);
            layer.setTranslateY(i * 2);
            layer.setStyle(
                "-fx-background-color: #0b2a50;"
              + "-fx-background-radius: 8;"
              + "-fx-border-color: #1a4a8a;"
              + "-fx-border-radius: 8;"
              + "-fx-border-width: 1;"
            );
            stack.getChildren().add(layer);
        }

        countLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.85);"
          + "-fx-font-size: 28;"
          + "-fx-font-weight: bold;"
        );
        stack.getChildren().add(countLabel);
        stack.setMaxSize(CardView.CARD_W + 6, CardView.CARD_H + 6);

        setSpacing(6);
        setAlignment(Pos.CENTER);
        getChildren().addAll(title, stack);
        setStyle("-fx-padding: 8;");

        stack.setCursor(Cursor.HAND);
        stack.setOnMouseClicked(e -> CardTooltip.showPileBrowser(
            new ArrayList<>(zone.getCards()), zone.getName()));

        refresh();
    }

    @Override
    protected void refresh() {
        countLabel.setText(String.valueOf(zone.size()));
        stack.setOpacity(zone.isEmpty() ? 0.25 : 1.0);
    }
}
