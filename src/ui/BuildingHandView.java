package ui;

import core.DeckManager;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import model.Card;
import model.ResourceType;

/**
 * Displays the human player's building hand — cards drawn this turn that
 * can be manually activated (played) by clicking.
 *
 * Affordability is re-evaluated whenever the resource pool changes.
 * Cards that consume lands also update when the land hand changes.
 */
public class BuildingHandView extends ZoneView {

    private final DeckManager manager;
    private final HBox        cardsBox;
    private final Label       titleLabel;

    public BuildingHandView(DeckManager manager) {
        super(manager.getHumanPlayer().getBuildingHand());
        this.manager = manager;

        titleLabel = new Label("Постройки");
        titleLabel.setStyle(
            "-fx-text-fill: #9370DB;"
          + "-fx-font-size: 11;"
          + "-fx-font-weight: bold;"
          + "-fx-padding: 2 0 0 40;"
        );

        cardsBox = new HBox(8);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(2, 40, 2, 40));

        setAlignment(Pos.TOP_LEFT);
        setSpacing(0);
        setMaxWidth(Double.MAX_VALUE);
        setStyle("-fx-background-color: rgba(80,0,80,0.10);");
        getChildren().addAll(titleLabel, cardsBox);

        // Recheck affordability when pool changes
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refresh()
        );
        // Recheck when land hand changes (LAND_SYNERGY effects may become available)
        manager.getHumanPlayer().getLandHand().getCards().addListener(
            (ListChangeListener<Card>) c -> refresh()
        );
    }

    @Override
    protected void refresh() {
        titleLabel.setText("Постройки (" + manager.getHumanPlayer().getBuildingHand().size() + ")");
        cardsBox.getChildren().clear();

        for (Card card : manager.getHumanPlayer().getBuildingHand().getCards()) {
            CardView cv = new CardView(card);
            cv.update();

            if (card.getPlayCost().isEmpty()) {
                // Permanent free building — auto-played, not clickable
                cv.setOpacity(0.85);
                cv.setCursor(Cursor.DEFAULT);
            } else {
                boolean canPlay = manager.getPool().canAfford(card.getPlayCost());
                if (canPlay) {
                    cv.setOpacity(1.0);
                    cv.setCursor(Cursor.HAND);
                    cv.setOnMouseEntered(e -> cv.setTranslateY(-8));
                    cv.setOnMouseExited(e  -> cv.setTranslateY(0));
                    cv.setOnMouseClicked(e -> manager.playBuilding(card));
                } else {
                    cv.setOpacity(0.45);
                    cv.setCursor(Cursor.DEFAULT);
                }
            }
            cardsBox.getChildren().add(cv);
        }
    }
}
