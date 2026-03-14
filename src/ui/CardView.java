package ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextFlow;
import model.Card;
import model.Cost;
import model.ResourceType;

import java.io.File;
import java.util.Map;

/**
 * Visual representation of a single card.
 *
 * Front face shows:
 *   [BuyCost badge]  Card Name  [PlayCost badge]
 *   ── divider ──
 *   Type (italic)
 *   Description (wrapping)
 *
 * Back face shows a plain face-down pattern.
 *
 * Call {@link #update()} to sync front/back with {@link Card#isFaceUp()}.
 * Call {@link #setSelected(boolean)} to toggle the selection glow.
 */
public class CardView extends StackPane {

    public static final double CARD_W = 120;
    public static final double CARD_H = 160;

    private final Card card;
    private boolean selected = false;

    private final Pane frontPane;
    private final Pane backPane;

    public CardView(Card card) {
        this.card = card;

        setPrefSize(CARD_W, CARD_H);
        setMaxSize(CARD_W, CARD_H);
        setMinSize(CARD_W, CARD_H);

        frontPane = buildFront();
        backPane  = buildBack();

        getChildren().addAll(backPane, frontPane);

        // Tooltip event filters (fire before setOnMouse* in parent views)
        addEventFilter(MouseEvent.MOUSE_ENTERED, e ->
            CardTooltip.showTooltip(card, e.getSceneX(), e.getSceneY()));
        addEventFilter(MouseEvent.MOUSE_MOVED, e ->
            CardTooltip.moveTooltip(e.getSceneX(), e.getSceneY()));
        addEventFilter(MouseEvent.MOUSE_EXITED, e ->
            CardTooltip.hideTooltip());

        update();
    }

    // ── Build face panes ──────────────────────────────────────────────────────

    private Pane buildFront() {
        VBox box = new VBox(4);
        box.setPadding(new Insets(6));
        box.setPrefSize(CARD_W, CARD_H);

        // ── Top row: buy cost (left) + name (right) ───────────────────────
        Label nameLabel = new Label(card.getName());
        nameLabel.setStyle(
            "-fx-text-fill: white;"
          + "-fx-font-weight: bold;"
          + "-fx-font-size: 10;"
          + "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 5;"
          + "-fx-padding: 3 5 3 5;"
        );
        nameLabel.setWrapText(true);
        nameLabel.setMaxWidth(CARD_W - 50);

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        HBox topRow = new HBox(4);
        topRow.setAlignment(Pos.TOP_LEFT);
        topRow.getChildren().addAll(
            costBadge(card.getBuyCost(), "#7a5a0a", "Купить"),
            topSpacer,
            nameLabel
        );

        // ── Image area (grows) with play cost badge at bottom-right ───────
        StackPane imageArea = new StackPane();
        VBox.setVgrow(imageArea, Priority.ALWAYS);

        Region imagePlaceholder = new Region();
        imagePlaceholder.setMaxWidth(Double.MAX_VALUE);
        imagePlaceholder.setMaxHeight(Double.MAX_VALUE);
        imagePlaceholder.setStyle(
            "-fx-background-color: rgba(0,0,0,0.25);"
          + "-fx-background-radius: 5;"
          + "-fx-border-color: rgba(255,255,255,0.12);"
          + "-fx-border-radius: 5;"
          + "-fx-border-width: 1;"
        );
        imageArea.getChildren().add(imagePlaceholder);

        // Show image if path is set
        if (card.getImagePath() != null && !card.getImagePath().isBlank()) {
            try {
                File imgFile = new File(card.getImagePath());
                String uri = imgFile.exists()
                        ? imgFile.toURI().toString()
                        : card.getImagePath();
                ImageView imgView = new ImageView(new Image(uri, true));
                imgView.setPreserveRatio(true);
                imgView.setFitWidth(CARD_W - 12);
                imgView.setFitHeight(CARD_H - 80);
                imageArea.getChildren().add(imgView);
            } catch (Exception ignored) { }
        }

        StackPane playCostBadge = costBadge(card.getPlayCost(), "#0a5a5a", "Сыграть");
        StackPane.setAlignment(playCostBadge, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(playCostBadge, new Insets(0, 3, 3, 0));
        imageArea.getChildren().add(playCostBadge);

        // ── Description box (resource names colored) ────────────────────
        TextFlow descFlow = CardTooltip.buildColoredDescription(
            card.getDescription(), CARD_W - 16, 9);
        descFlow.setStyle(
            "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 5;"
          + "-fx-padding: 4;"
        );
        descFlow.setMaxWidth(CARD_W - 12);
        descFlow.setPrefHeight(38);
        descFlow.setMinHeight(38);
        descFlow.setMaxHeight(38);

        box.getChildren().addAll(topRow, imageArea, descFlow);

        String bg = (card.getColor() != null && !card.getColor().isEmpty())
                ? card.getColor() : "#16213e";
        box.setStyle(
            "-fx-background-color: " + bg + ";"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: rgba(255,255,255,0.18);"
          + "-fx-border-radius: 8;"
          + "-fx-border-width: 1;"
        );
        return box;
    }

    /**
     * Builds a small cost badge showing the resource amount.
     * Free costs show a dash. Coloured border matches the badge role.
     */
    private StackPane costBadge(Cost cost, String borderColor, String tooltip) {
        StackPane badge = new StackPane();
        badge.setMinSize(26, 26);
        badge.setMaxSize(26, 26);

        Rectangle bg = new Rectangle(26, 26);
        bg.setArcWidth(6);
        bg.setArcHeight(6);
        bg.setStyle(
            "-fx-fill: #0d0d1a;"
          + "-fx-stroke: " + borderColor + ";"
          + "-fx-stroke-width: 1.5;"
        );

        VBox content = new VBox(0);
        content.setAlignment(Pos.CENTER);

        if (cost.isEmpty()) {
            Label dash = new Label("—");
            dash.setStyle("-fx-text-fill: rgba(255,255,255,0.4); -fx-font-size: 9;");
            content.getChildren().add(dash);
        } else {
            for (Map.Entry<ResourceType, Integer> entry : cost.getAmounts().entrySet()) {
                ResourceType rt = entry.getKey();
                int amount = entry.getValue();

                Label amountLbl = new Label(String.valueOf(amount));
                amountLbl.setStyle(
                    "-fx-text-fill: " + rt.getColor() + ";"
                  + "-fx-font-weight: bold;"
                  + "-fx-font-size: 10;"
                );
                // Single letter abbreviation of the resource
                Label resLbl = new Label(rt.getDisplayName().substring(0, 1));
                resLbl.setStyle(
                    "-fx-text-fill: " + rt.getColor() + ";"
                  + "-fx-font-size: 7;"
                );
                content.getChildren().addAll(amountLbl, resLbl);
            }
        }

        badge.getChildren().addAll(bg, content);
        return badge;
    }

    private Pane buildBack() {
        StackPane back = new StackPane();
        back.setPrefSize(CARD_W, CARD_H);
        back.setStyle(
            "-fx-background-color: #0f3460;"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: #1a4a8a;"
          + "-fx-border-radius: 8;"
          + "-fx-border-width: 2;"
        );

        Region inner = new Region();
        inner.setPrefSize(CARD_W - 20, CARD_H - 20);
        inner.setStyle(
            "-fx-border-color: rgba(255,255,255,0.12);"
          + "-fx-border-width: 1;"
          + "-fx-border-radius: 4;"
        );

        Label symbol = new Label("?");
        symbol.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.2);"
          + "-fx-font-size: 42;"
          + "-fx-font-weight: bold;"
        );

        back.getChildren().addAll(inner, symbol);
        return back;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Sync front/back visibility with the card's faceUp and blocked flags. */
    public void update() {
        boolean showFront = card.isFaceUp() && !card.isBlocked();
        frontPane.setVisible(showFront);
        backPane.setVisible(!showFront);
    }

    /** Highlight with a golden glow and lift the card. */
    public void setSelected(boolean selected) {
        this.selected = selected;
        if (selected) {
            setStyle("-fx-effect: dropshadow(gaussian, #ffd700, 14, 0.75, 0, 0);");
            setTranslateY(-14);
        } else {
            setStyle("");
            setTranslateY(0);
        }
    }

    /** Force front face visible regardless of model faceUp/blocked state. */
    public void showFront() {
        frontPane.setVisible(true);
        backPane.setVisible(false);
    }

    public boolean isSelected() { return selected; }
    public Card    getCard()    { return card; }
}
