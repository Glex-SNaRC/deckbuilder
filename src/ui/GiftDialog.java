package ui;

import core.DeckManager;
import core.PseudoPlayer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import model.ResourceType;

/**
 * Modal dialog for gifting resources to an NPC, raising the donor's diplomatic
 * influence over the target. When influence reaches the target's autonomy, the
 * target becomes the donor's vassal.
 *
 * Each resource button shows the full gift cost:
 *   internal base cost (per resource, rises after each gift) + donor's vassal count.
 */
public class GiftDialog {

    private static final ResourceType[] GIFT_RESOURCES = {
        ResourceType.FOOD, ResourceType.GOLD, ResourceType.LABOR
    };

    private final Stage dialog;

    public GiftDialog(Window owner, DeckManager manager, PseudoPlayer donor, PseudoPlayer target) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Подарить — " + target.getDisplayName());
        dialog.setResizable(false);

        String donorId = String.valueOf(donor.getId());

        VBox root = new VBox(18);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #1a1a2e;");

        // ── Title ─────────────────────────────────────────────────────────────
        Label titleLabel = new Label("Дипломатический подарок");
        titleLabel.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 14;"
          + "-fx-font-weight: bold;"
        );

        // ── Influence status ──────────────────────────────────────────────────
        Label influenceLabel = new Label(influenceText(target, donorId));
        influenceLabel.setStyle(
            "-fx-text-fill: #b0c4de;"
          + "-fx-font-size: 12;"
        );

        // ── Gift buttons ──────────────────────────────────────────────────────
        HBox buttonsRow = new HBox(16);
        buttonsRow.setAlignment(Pos.CENTER);

        Button[] giftBtns = new Button[GIFT_RESOURCES.length];
        for (int i = 0; i < GIFT_RESOURCES.length; i++) {
            ResourceType resource = GIFT_RESOURCES[i];
            Button btn = new Button(giftBtnLabel(manager, donor, target, resource));
            btn.setStyle(giftBtnStyle(false));
            btn.setOnMouseEntered(e -> btn.setOpacity(0.75));
            btn.setOnMouseExited(e  -> btn.setOpacity(1.0));
            btn.setOnAction(e -> {
                if (manager.giftToPlayer(donor, target, resource)) {
                    // Refresh all buttons and influence label
                    refreshButtons(giftBtns, manager, donor, target);
                    influenceLabel.setText(influenceText(target, donorId));
                    // If target just became a vassal, notify and close
                    if (target.isVassal() && target.getSuzerain() == donor) {
                        influenceLabel.setText(target.getDisplayName()
                            + " стал(а) вашим вассалом!");
                        influenceLabel.setStyle(
                            "-fx-text-fill: #ffd700;"
                          + "-fx-font-size: 13;"
                          + "-fx-font-weight: bold;"
                        );
                        for (Button b : giftBtns) b.setDisable(true);
                        javafx.animation.PauseTransition pause =
                            new javafx.animation.PauseTransition(
                                javafx.util.Duration.seconds(1.5));
                        pause.setOnFinished(ev -> dialog.close());
                        pause.play();
                    }
                }
            });
            giftBtns[i] = btn;
            buttonsRow.getChildren().add(btn);
        }
        refreshButtons(giftBtns, manager, donor, target);

        // ── Hint ──────────────────────────────────────────────────────────────
        Label hint = new Label("Стоимость = базовая цена + ваши вассалы");
        hint.setStyle("-fx-text-fill: rgba(255,255,255,0.4); -fx-font-size: 10;");

        // ── Close button ──────────────────────────────────────────────────────
        Button closeBtn = new Button("Закрыть");
        closeBtn.setStyle(
            "-fx-background-color: #444;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 20;"
          + "-fx-font-size: 11;"
          + "-fx-cursor: hand;"
        );
        closeBtn.setOnMouseEntered(e -> closeBtn.setOpacity(0.75));
        closeBtn.setOnMouseExited(e  -> closeBtn.setOpacity(1.0));
        closeBtn.setOnAction(e -> dialog.close());

        root.getChildren().addAll(titleLabel, influenceLabel, buttonsRow, hint, closeBtn);

        Scene scene = new Scene(root);
        dialog.setScene(scene);
    }

    public void show() {
        dialog.showAndWait();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String influenceText(PseudoPlayer target, String donorId) {
        return "Автономия: " + target.getAutonomy()
             + "  |  Ваше влияние: " + target.getInfluenceFrom(donorId)
             + " / " + target.getAutonomy();
    }

    private String giftBtnLabel(DeckManager manager, PseudoPlayer donor,
                                 PseudoPlayer target, ResourceType resource) {
        int cost = manager.getGiftCost(donor, target, resource);
        return resource.getDisplayName() + "  \u00d7" + cost;
    }

    private String giftBtnStyle(boolean disabled) {
        return "-fx-background-color: " + (disabled ? "#333" : "#1a4a6b") + ";"
             + "-fx-text-fill: " + (disabled ? "rgba(255,255,255,0.3)" : "white") + ";"
             + "-fx-background-radius: 6;"
             + "-fx-padding: 9 18;"
             + "-fx-font-size: 12;"
             + "-fx-cursor: " + (disabled ? "default" : "hand") + ";";
    }

    private void refreshButtons(Button[] btns, DeckManager manager,
                                 PseudoPlayer donor, PseudoPlayer target) {
        for (int i = 0; i < GIFT_RESOURCES.length; i++) {
            ResourceType resource = GIFT_RESOURCES[i];
            int cost = manager.getGiftCost(donor, target, resource);
            boolean canAfford = donor.getPool().get(resource) >= cost;
            btns[i].setText(giftBtnLabel(manager, donor, target, resource));
            btns[i].setDisable(!canAfford);
            btns[i].setStyle(giftBtnStyle(!canAfford));
        }
    }
}
