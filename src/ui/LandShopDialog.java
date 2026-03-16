package ui;

import core.DeckManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import model.Card;

import java.util.List;
import java.util.function.Consumer;

/**
 * Modal dialog for purchasing a land card.
 *
 * Shows 3 randomly offered land cards. The player clicks one to buy it
 * (spending ATTACK equal to the current land purchase cost) or clicks
 * Cancel to close without buying.
 *
 * The {@code onPurchased} callback is fired if a land was successfully bought.
 */
public class LandShopDialog {

    private final Stage dialog;

    public LandShopDialog(Window owner, DeckManager manager, Consumer<Card> onPurchased) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Выбор Земли");
        dialog.setResizable(false);

        VBox root = new VBox(16);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #1a1a2e;");

        // ── Cost label ────────────────────────────────────────────────────────
        int cost = manager.getLandPurchaseCost();
        Label costLabel = new Label("Выберите Землю  (Стоимость: " + cost + " Атаки)");
        costLabel.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 14;"
          + "-fx-font-weight: bold;"
        );

        // ── Offered cards ─────────────────────────────────────────────────────
        List<Card> offered = manager.offerLandCards();
        HBox cardsRow = new HBox(24);
        cardsRow.setAlignment(Pos.CENTER);

        boolean canAfford = manager.getPool().get(model.ResourceType.ATTACK) >= cost;

        for (Card land : offered) {
            land.setFaceUp(true);
            CardView cv = new CardView(land);
            cv.update();

            if (canAfford) {
                cv.setCursor(Cursor.HAND);
                cv.setOnMouseEntered(e -> cv.setTranslateY(-8));
                cv.setOnMouseExited(e  -> cv.setTranslateY(0));
                cv.setOnMouseClicked(e -> {
                    if (manager.buyLand(land)) {
                        onPurchased.accept(land);
                        dialog.close();
                    }
                });
            } else {
                cv.setOpacity(0.45);
            }

            cardsRow.getChildren().add(cv);
        }

        if (offered.isEmpty()) {
            Label noLands = new Label("Нет доступных карт Земли.");
            noLands.setStyle("-fx-text-fill: rgba(255,255,255,0.6);");
            cardsRow.getChildren().add(noLands);
        }

        // ── Status / hint ─────────────────────────────────────────────────────
        Label hint = canAfford
            ? new Label("Нажмите на карту, чтобы выбрать её.")
            : new Label("Недостаточно Атаки для покупки.");
        hint.setStyle("-fx-text-fill: rgba(255,255,255,0.5); -fx-font-size: 11;");

        // ── Cancel button ─────────────────────────────────────────────────────
        Button cancelBtn = new Button("Отмена");
        cancelBtn.setStyle(
            "-fx-background-color: #444;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 20;"
          + "-fx-font-size: 11;"
          + "-fx-cursor: hand;"
        );
        cancelBtn.setOnMouseEntered(e -> cancelBtn.setOpacity(0.75));
        cancelBtn.setOnMouseExited(e  -> cancelBtn.setOpacity(1.0));
        cancelBtn.setOnAction(e -> dialog.close());

        root.getChildren().addAll(costLabel, cardsRow, hint, cancelBtn);

        Scene scene = new Scene(root);
        dialog.setScene(scene);
    }

    public void show() {
        dialog.showAndWait();
    }
}
