package ui;

import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import model.Card;
import zones.DiscardPile;
import zones.Zone;

import java.util.ArrayList;

/**
 * A compact (80 × 110 px card area) pile indicator used inside
 * {@link LandHandView} and {@link BuildingHandView}.
 *
 * <ul>
 *   <li><b>Draw mode</b> ({@code isDrawPile=true}):  three staggered face-down
 *       layers with a card-count label — mirrors {@link DrawPileView} at 2/3
 *       the size.</li>
 *   <li><b>Discard mode</b> ({@code isDrawPile=false}): dashed placeholder slot
 *       that shows the top card's name and a total-count badge.</li>
 * </ul>
 *
 * The {@code accentColor} CSS colour string (e.g. {@code "#2a5a2a"}) is used
 * for the face-down layer background so land and building piles look distinct.
 */
public class CompactPileView extends VBox {

    private static final double W = 80;
    private static final double H = 110;

    private final Zone    zone;
    private final boolean isDrawPile;
    private final String  accentColor;

    // Draw-mode widgets
    private final StackPane stack      = new StackPane();
    private final Label     countLabel = new Label("0");

    // Discard-mode widgets
    private final StackPane slot       = new StackPane();
    private final Label     topLabel   = new Label();
    private final Label     countBadge = new Label("0");

    public CompactPileView(Zone zone, boolean isDrawPile, String name, String accentColor) {
        this.zone        = zone;
        this.isDrawPile  = isDrawPile;
        this.accentColor = accentColor;

        Label title = new Label(name);
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 9;");

        if (isDrawPile) {
            buildDrawMode();
        } else {
            buildDiscardMode();
        }

        setAlignment(Pos.CENTER);
        setSpacing(4);
        setPadding(new Insets(4, 6, 4, 6));
        getChildren().addAll(title, isDrawPile ? stack : slot);

        zone.getCards().addListener((ListChangeListener<Card>) c -> refresh());

        Node clickTarget = isDrawPile ? stack : slot;
        clickTarget.setCursor(Cursor.HAND);
        clickTarget.setOnMouseClicked(e -> CardTooltip.showPileBrowser(
            new ArrayList<>(zone.getCards()), name));

        refresh();
    }

    // ── Build UI ──────────────────────────────────────────────────────────────

    private void buildDrawMode() {
        String border = accentColor.replace("#", "").length() == 6
            ? lighten(accentColor) : "#1a4a8a";

        for (int i = 2; i >= 0; i--) {
            Region layer = new Region();
            layer.setPrefSize(W, H);
            layer.setTranslateX(i * 2);
            layer.setTranslateY(i * 2);
            layer.setStyle(
                "-fx-background-color: " + accentColor + ";"
              + "-fx-background-radius: 6;"
              + "-fx-border-color: " + border + ";"
              + "-fx-border-radius: 6;"
              + "-fx-border-width: 1;"
            );
            stack.getChildren().add(layer);
        }

        countLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.85);"
          + "-fx-font-size: 22;"
          + "-fx-font-weight: bold;"
        );
        stack.getChildren().add(countLabel);
        stack.setMaxSize(W + 6, H + 6);
    }

    private void buildDiscardMode() {
        slot.setPrefSize(W, H);
        slot.setStyle(
            "-fx-background-color: rgba(255,255,255,0.03);"
          + "-fx-background-radius: 6;"
          + "-fx-border-color: rgba(255,255,255,0.18);"
          + "-fx-border-radius: 6;"
          + "-fx-border-style: dashed;"
          + "-fx-border-width: 1.5;"
        );

        topLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.70);"
          + "-fx-font-size: 9;"
          + "-fx-text-alignment: center;"
          + "-fx-wrap-text: true;"
        );
        topLabel.setMaxWidth(W - 8);
        topLabel.setWrapText(true);
        StackPane.setAlignment(topLabel, Pos.CENTER);

        countBadge.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.5);"
          + "-fx-font-size: 9;"
          + "-fx-background-color: rgba(0,0,0,0.5);"
          + "-fx-background-radius: 3;"
          + "-fx-padding: 1 3;"
        );
        StackPane.setAlignment(countBadge, Pos.BOTTOM_RIGHT);
        countBadge.setTranslateX(-3);
        countBadge.setTranslateY(-3);
    }

    // ── Refresh ───────────────────────────────────────────────────────────────

    private void refresh() {
        if (isDrawPile) {
            countLabel.setText(String.valueOf(zone.size()));
            stack.setOpacity(zone.isEmpty() ? 0.25 : 1.0);
        } else {
            slot.getChildren().clear();

            Card top = null;
            if (zone instanceof DiscardPile dp) {
                top = dp.topCard();
            }

            if (top != null) {
                topLabel.setText(top.getName());
                slot.getChildren().add(topLabel);
            } else {
                Label empty = new Label("Пусто");
                empty.setStyle("-fx-text-fill: rgba(255,255,255,0.22); -fx-font-size: 9;");
                slot.getChildren().add(empty);
            }

            countBadge.setText(zone.size() + " шт.");
            slot.getChildren().add(countBadge);
        }
    }

    // ── Util ──────────────────────────────────────────────────────────────────

    /** Naively lighten a hex colour by shifting each channel toward 0xFF. */
    private static String lighten(String hex) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            int r = Math.min(255, Integer.parseInt(h.substring(0, 2), 16) + 50);
            int g = Math.min(255, Integer.parseInt(h.substring(2, 4), 16) + 50);
            int b = Math.min(255, Integer.parseInt(h.substring(4, 6), 16) + 50);
            return String.format("#%02x%02x%02x", r, g, b);
        } catch (Exception e) {
            return "#2a6a9a";
        }
    }
}
