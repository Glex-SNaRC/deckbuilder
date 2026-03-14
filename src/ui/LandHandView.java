package ui;

import core.PseudoPlayer;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import model.Card;
import zones.DiscardPile;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Displays the land cards drawn and auto-played at the start of the current
 * turn.  Shown above the character hand.  Cards are face-up and non-interactive.
 *
 * Also shows compact draw-pile and discard-pile indicators at the left/right
 * edges of the panel so the player can always see the state of all three land
 * zones at a glance.
 */
public class LandHandView extends ZoneView {

    private final PseudoPlayer player;
    private final Label        titleLabel;
    private final HBox         cardsBox;
    private Set<String>        prevCardIds = new HashSet<>();

    public LandHandView(PseudoPlayer player) {
        super(player.getLandHand());
        this.player = player;

        titleLabel = new Label();
        titleLabel.setStyle("-fx-text-fill: #8fbc8f; -fx-font-size: 11; -fx-font-weight: bold;");

        cardsBox = new HBox(8);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(4, 8, 4, 8));
        HBox.setHgrow(cardsBox, Priority.ALWAYS);

        // Compact pile indicators at the panel edges
        CompactPileView drawIndicator    = new CompactPileView(
                player.getLandDrawPile(),    true,  "Добор",  "#0b3020");
        CompactPileView discardIndicator = new CompactPileView(
                player.getLandDiscardPile(), false, "Сброс",  "#0b3020");

        HBox row = new HBox(0, drawIndicator, cardsBox, discardIndicator);
        row.setAlignment(Pos.CENTER_LEFT);

        setAlignment(Pos.TOP_LEFT);
        setSpacing(2);
        setPadding(new Insets(6, 0, 2, 0));
        setMaxWidth(Double.MAX_VALUE);
        setStyle("-fx-background-color: rgba(0,60,0,0.15);");
        getChildren().addAll(titleLabel, row);

        // Also refresh when land draw/discard piles change (for total count label)
        player.getLandDrawPile().getCards().addListener(
            (ListChangeListener<Card>) c -> updateTitle()
        );
        player.getLandDiscardPile().getCards().addListener(
            (ListChangeListener<Card>) c -> updateTitle()
        );

        refresh();
    }

    @Override
    protected void refresh() {
        updateTitle();
        cardsBox.getChildren().clear();

        DiscardPile landHand = player.getLandHand();
        Set<String> currentIds = landHand.getCards().stream()
                .map(Card::getId).collect(Collectors.toSet());

        if (landHand.isEmpty()) {
            Label empty = new Label("Нет активных земель");
            empty.setStyle("-fx-text-fill: rgba(143,188,143,0.4); -fx-font-size: 10;");
            empty.setPadding(new Insets(0, 0, 0, 4));
            cardsBox.getChildren().add(empty);
            prevCardIds = currentIds;
            return;
        }

        int delay = 0;
        for (Card card : landHand.getCards()) {
            CardView cv = new CardView(card);
            cv.update();
            cardsBox.getChildren().add(cv);

            if (!prevCardIds.contains(card.getId())) {
                CardAnimator.animateEntrance(cv, delay);
                delay += 40;
            }
        }
        prevCardIds = currentIds;
    }

    private void updateTitle() {
        int active = player.getLandHand().size();
        int total  = player.getLandCount();
        titleLabel.setText("Земли (" + active + " активно / " + total + " всего)");
    }
}
