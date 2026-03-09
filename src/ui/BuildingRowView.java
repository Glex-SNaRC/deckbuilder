package ui;

import core.DeckManager;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.*;
import model.Card;
import model.ResourceType;
import zones.TradingRow;

import java.util.List;
import java.util.Map;

/**
 * Displays the building trading row.
 *
 * Affordability considers both resource cost (buyCost) and land hand requirements
 * (landBuyCost). Both are re-evaluated whenever the resource pool or land hand changes.
 */
public class BuildingRowView extends ZoneView {

    private final DeckManager manager;
    private final HBox        cardsBox;
    private final Label       shopCountLabel;

    public BuildingRowView(DeckManager manager) {
        super(manager.getBuildingTradingRow());
        this.manager = manager;

        Label title = new Label("Строения");
        title.setStyle(
            "-fx-text-fill: #9370DB;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
        );

        shopCountLabel = new Label();
        shopCountLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.5);"
          + "-fx-font-size: 11;"
        );
        updateShopCount();

        manager.getBuildingShopDeck().getCards().addListener(
            (ListChangeListener<Card>) c -> updateShopCount()
        );

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox titleRow = new HBox(spacer, shopCountLabel);
        titleRow.getChildren().add(0, title);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.setPadding(new Insets(0, 4, 6, 4));

        cardsBox = new HBox(16);
        cardsBox.setAlignment(Pos.CENTER_LEFT);
        cardsBox.setPadding(new Insets(4, 4, 8, 4));

        // Rebuild on pool changes
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refresh()
        );
        // Rebuild when land hand changes (land requirements may be met or lost)
        manager.getHumanPlayer().getLandHand().getCards().addListener(
            (ListChangeListener<Card>) c -> refresh()
        );

        setSpacing(0);
        setStyle("-fx-background-color: #141428; -fx-padding: 10 16 6 16;");
        getChildren().addAll(titleRow, cardsBox);

        refresh();
    }

    @Override
    protected void refresh() {
        cardsBox.getChildren().clear();
        TradingRow row = manager.getBuildingTradingRow();

        for (Card card : row.getCards()) {
            CardView cv = new CardView(card);
            cv.update();

            boolean canBuy = canAffordBuilding(card);
            if (canBuy) {
                cv.setOpacity(1.0);
                cv.setCursor(Cursor.HAND);
                cv.setOnMouseEntered(e -> cv.setTranslateY(-8));
                cv.setOnMouseExited(e  -> cv.setTranslateY(0));
                cv.setOnMouseClicked(e -> manager.buyBuilding(card));
            } else {
                cv.setOpacity(0.45);
                cv.setCursor(Cursor.DEFAULT);
            }

            cardsBox.getChildren().add(cv);
        }

        int empty = row.getMaxSize() - row.size();
        for (int i = 0; i < empty; i++) {
            cardsBox.getChildren().add(emptySlot());
        }
    }

    private boolean canAffordBuilding(Card card) {
        if (!manager.getPool().canAfford(card.getBuyCost())) return false;
        Map<String, Integer> landReq = card.getLandBuyCost();
        if (landReq == null || landReq.isEmpty()) return true;
        for (Map.Entry<String, Integer> req : landReq.entrySet()) {
            long have = countLandsOfType(req.getKey());
            if (have < req.getValue()) return false;
        }
        return true;
    }

    private long countLandsOfType(String landType) {
        List<Card> lands = manager.getHumanPlayer().getLandHand().getCards();
        return lands.stream().filter(c -> matchesLandType(c, landType)).count();
    }

    private static boolean matchesLandType(Card c, String landType) {
        if ("any".equalsIgnoreCase(landType)) return true;
        String id = c.getId();
        int u = id.lastIndexOf('_');
        String base = (u >= 0) ? id.substring(0, u) : id;
        return base.equalsIgnoreCase(landType);
    }

    private Region emptySlot() {
        Region slot = new Region();
        slot.setPrefSize(CardView.CARD_W, CardView.CARD_H);
        slot.setStyle(
            "-fx-background-color: rgba(255,255,255,0.03);"
          + "-fx-background-radius: 8;"
          + "-fx-border-color: rgba(147,112,219,0.15);"
          + "-fx-border-radius: 8;"
          + "-fx-border-style: dashed;"
          + "-fx-border-width: 1;"
        );
        return slot;
    }

    private void updateShopCount() {
        int n = manager.getBuildingShopDeck().size();
        shopCountLabel.setText("Колода: " + n + " " + cardWord(n));
    }

    private static String cardWord(int n) {
        int mod100 = n % 100;
        int mod10  = n % 10;
        if (mod100 >= 11 && mod100 <= 14) return "карт";
        if (mod10 == 1)  return "карта";
        if (mod10 >= 2 && mod10 <= 4) return "карты";
        return "карт";
    }
}
