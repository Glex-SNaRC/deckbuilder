package ui;

import core.DeckManager;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import model.Card;
import model.ResourceType;
import zones.TradingRow;

/**
 * Displays the trading row: up to {@link TradingRow#DEFAULT_SIZE} face-up shop cards.
 *
 * <ul>
 *   <li>Affordable cards: full opacity, hand cursor, hover-lift, click = buy.</li>
 *   <li>Unaffordable cards: 45% opacity, default cursor, no interaction.</li>
 *   <li>Blocked cards: shown face-down, click opens unlock dialog (costs 1 CONTROL).</li>
 *   <li>Empty slots (shop exhausted): dashed placeholder rectangle.</li>
 * </ul>
 *
 * The view rebuilds whenever the zone list changes OR the resource pool changes
 * (so affordability indicators update immediately after playing cards).
 */
public class TradingRowView extends ZoneView {

    private final DeckManager manager;
    private final HBox        cardsBox;
    private final Label       shopCountLabel;

    public TradingRowView(DeckManager manager) {
        super(manager.getTradingRow());
        this.manager = manager;

        // ── Title row ────────────────────────────────────────────────────────
        Label title = new Label("Торговый ряд");
        title.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
        );

        shopCountLabel = new Label();
        shopCountLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.5);"
          + "-fx-font-size: 11;"
        );
        updateShopCount();

        // Update shop count when shop deck changes
        manager.getShopDeck().getCards().addListener(
            (javafx.collections.ListChangeListener<Card>) c -> updateShopCount()
        );

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox titleRow = new HBox(spacer, shopCountLabel);
        titleRow.getChildren().add(0, title);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.setPadding(new Insets(0, 4, 6, 4));

        // ── Cards row ─────────────────────────────────────────────────────────
        cardsBox = new HBox(16);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(4, 4, 8, 4));

        // Re-render when pool changes (affordability may change)
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refresh()
        );

        // Re-render when a card's blocked state changes in-place
        manager.getTradingRow().setOnCardStateChanged(this::refresh);

        setSpacing(0);
        setStyle("-fx-background-color: #141428; -fx-padding: 10 16 6 16;");
        getChildren().addAll(titleRow, cardsBox);

        refresh();
    }

    // ── ZoneView ──────────────────────────────────────────────────────────────

    @Override
    protected void refresh() {
        cardsBox.getChildren().clear();
        TradingRow row = manager.getTradingRow();

        for (Card card : row.getCards()) {
            CardView cv = new CardView(card);
            cv.update();

            if (card.isBlocked()) {
                // Заблокированная карта: рубашкой вверх, клик — диалог разблокировки
                cv.setOpacity(0.85);
                cv.setCursor(Cursor.HAND);
                cv.setStyle("-fx-effect: dropshadow(gaussian, #8B0000, 10, 0.5, 0, 0);");
                cv.setOnMouseClicked(e -> handleBlockedCardClick(card));
            } else {
                boolean canBuy = manager.getPool().canAfford(card.getBuyCost());
                if (canBuy) {
                    cv.setOpacity(1.0);
                    cv.setCursor(Cursor.HAND);
                    cv.setOnMouseEntered(e -> cv.setTranslateY(-8));
                    cv.setOnMouseExited(e  -> cv.setTranslateY(0));
                    cv.setOnMouseClicked(e -> manager.buyCard(card));
                } else {
                    cv.setOpacity(0.45);
                    cv.setCursor(Cursor.DEFAULT);
                }
            }

            cardsBox.getChildren().add(cv);
        }

        // Empty placeholder slots
        int empty = row.getMaxSize() - row.size();
        for (int i = 0; i < empty; i++) {
            cardsBox.getChildren().add(emptySlot());
        }
    }

    // ── Blocked card interaction ───────────────────────────────────────────────

    private void handleBlockedCardClick(Card card) {
        int control = manager.getPool().get(ResourceType.CONTROL);
        if (control <= 0) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Разблокировка");
            alert.setHeaderText(null);
            alert.setContentText("Вы не можете сейчас разблокировать эту карту.");
            alert.showAndWait();
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Разблокировка карты");
        confirm.setHeaderText(null);
        confirm.setContentText(
            "Разблокировать карту \"" + card.getName() + "\" за 1 Контроль?"
        );
        confirm.getButtonTypes().setAll(
            new ButtonType("Да"),
            new ButtonType("Нет")
        );

        confirm.showAndWait().ifPresent(bt -> {
            if ("Да".equals(bt.getText())) {
                manager.getPool().add(ResourceType.CONTROL, -1);
                card.setBlocked(false);
                manager.getTradingRow().notifyCardStateChanged();
            }
        });
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Region emptySlot() {
        Region slot = new Region();
        slot.setPrefSize(CardView.CARD_W, CardView.CARD_H);
        slot.setStyle(
            "-fx-background-color: rgba(255,255,255,0.03);"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: rgba(255,255,255,0.1);"
          + "-fx-border-radius: 8;"
          + "-fx-border-style: dashed;"
          + "-fx-border-width: 1;"
        );
        return slot;
    }

    private void updateShopCount() {
        int n = manager.getShopDeck().size();
        shopCountLabel.setText("Магазин: " + n + " " + cardWord(n));
    }

    /** Russian pluralisation: 1 карта, 2 карты, 5 карт */
    private static String cardWord(int n) {
        int mod100 = n % 100;
        int mod10  = n % 10;
        if (mod100 >= 11 && mod100 <= 14) return "карт";
        if (mod10 == 1)  return "карта";
        if (mod10 >= 2 && mod10 <= 4) return "карты";
        return "карт";
    }
}
