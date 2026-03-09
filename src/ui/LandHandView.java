package ui;

import core.PseudoPlayer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import model.Card;
import zones.DiscardPile;

/**
 * Displays the land cards drawn and auto-played at the start of the current turn.
 * Shown above the character hand. Cards are face-up and non-interactive.
 */
public class LandHandView extends ZoneView {

    private final PseudoPlayer player;
    private final Label        titleLabel;
    private final HBox         cardsBox;

    public LandHandView(PseudoPlayer player) {
        super(player.getLandHand());
        this.player = player;

        titleLabel = new Label();
        titleLabel.setStyle("-fx-text-fill: #8fbc8f; -fx-font-size: 11; -fx-font-weight: bold;");

        cardsBox = new HBox(8);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(4, 40, 4, 40));

        setAlignment(Pos.TOP_LEFT);
        setSpacing(2);
        setPadding(new Insets(6, 0, 2, 0));
        setMaxWidth(Double.MAX_VALUE);
        setStyle("-fx-background-color: rgba(0,60,0,0.15);");
        getChildren().addAll(titleLabel, cardsBox);

        // Also refresh when land draw/discard piles change (for total count label)
        player.getLandDrawPile().getCards().addListener(
            (javafx.collections.ListChangeListener<Card>) c -> updateTitle()
        );
        player.getLandDiscardPile().getCards().addListener(
            (javafx.collections.ListChangeListener<Card>) c -> updateTitle()
        );

        refresh();
    }

    @Override
    protected void refresh() {
        updateTitle();
        cardsBox.getChildren().clear();

        DiscardPile landHand = player.getLandHand();
        if (landHand.isEmpty()) {
            Label empty = new Label("Нет активных земель");
            empty.setStyle("-fx-text-fill: rgba(143,188,143,0.4); -fx-font-size: 10;");
            empty.setPadding(new Insets(0, 0, 0, 4));
            cardsBox.getChildren().add(empty);
            return;
        }

        for (Card card : landHand.getCards()) {
            CardView cv = new CardView(card);
            cv.update();
            cardsBox.getChildren().add(cv);
        }
    }

    private void updateTitle() {
        int active = player.getLandHand().size();
        int total  = player.getLandCount();
        titleLabel.setText("Земли (" + active + " активно / " + total + " всего)");
    }
}
