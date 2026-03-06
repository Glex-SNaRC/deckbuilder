package ui;

import core.DeckManager;
import core.PseudoPlayer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import model.ResourceType;

/**
 * Modal dialog for stealing from a target pseudo-player.
 *
 * Shows a slider from 0 to the human player's current THEFT.
 * Confirms spend of THEFT; target's DEFENSE absorbs first, remainder steals GOLD.
 */
public class TheftDialog {

    private final Stage dialog;

    public TheftDialog(Window owner, DeckManager manager, PseudoPlayer target) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Кража");
        dialog.setResizable(false);

        PseudoPlayer human = manager.getHumanPlayer();
        int maxTheft  = human.getPool().get(ResourceType.THEFT);
        int targetDef = target.getPool().get(ResourceType.DEFENSE);
        int targetGold = target.getPool().get(ResourceType.GOLD);

        VBox root = new VBox(14);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #1a1a2e;");
        root.setPrefWidth(360);

        Label title = new Label("Кража у " + target.getName());
        title.setStyle(
            "-fx-text-fill: #c07c22;"
          + "-fx-font-size: 14;"
          + "-fx-font-weight: bold;"
        );

        Label defLabel = new Label("Защита цели: " + targetDef);
        defLabel.setStyle("-fx-text-fill: #4169E1; -fx-font-size: 12;");

        Label goldLabel = new Label("Золото цели: " + targetGold);
        goldLabel.setStyle("-fx-text-fill: #DAA520; -fx-font-size: 12;");

        Label availLabel = new Label("Доступная Кража: " + maxTheft);
        availLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 12;");

        // ── Slider ────────────────────────────────────────────────────────────
        int sliderMax = Math.max(maxTheft, 1);
        Slider slider = new Slider(0, sliderMax, 0);
        slider.setMajorTickUnit(sliderMax);
        slider.setMinorTickCount(Math.max(sliderMax - 1, 0));
        slider.setShowTickMarks(true);
        slider.setShowTickLabels(true);
        slider.setSnapToTicks(false);
        slider.setDisable(maxTheft == 0);

        Label valueLabel = new Label("Сила кражи: 0");
        valueLabel.setStyle("-fx-text-fill: white; -fx-font-size: 13; -fx-font-weight: bold;");

        Label effectLabel = new Label(effectText(0, targetDef, targetGold));
        effectLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 11;");

        slider.valueProperty().addListener((obs, oldVal, newVal) -> {
            int val = newVal.intValue();
            valueLabel.setText("Сила кражи: " + val);
            effectLabel.setText(effectText(val, targetDef, targetGold));
        });

        // ── Buttons ───────────────────────────────────────────────────────────
        Button stealBtn = new Button("Украсть!");
        stealBtn.setStyle(
            "-fx-background-color: #c07c22;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 20;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
          + "-fx-cursor: hand;"
        );
        stealBtn.setDisable(maxTheft == 0);
        stealBtn.setOnMouseEntered(e -> stealBtn.setOpacity(0.8));
        stealBtn.setOnMouseExited(e  -> stealBtn.setOpacity(1.0));
        stealBtn.setOnAction(e -> {
            manager.stealFromPlayer(target, (int) slider.getValue());
            dialog.close();
        });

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

        HBox btnRow = new HBox(12, stealBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER);

        root.getChildren().addAll(
            title, defLabel, goldLabel, availLabel,
            slider, valueLabel, effectLabel,
            btnRow
        );
        dialog.setScene(new Scene(root));
    }

    private String effectText(int theft, int defense, int targetGold) {
        if (theft == 0) return "Без кражи";
        int absorbed  = Math.min(theft, defense);
        int remaining = theft - absorbed;
        int stolen    = Math.min(remaining, targetGold);
        if (absorbed > 0 && remaining == 0) return "Полностью поглощено Защитой (" + defense + ")";
        if (absorbed > 0) return "Поглощено: " + absorbed + "  |  Украдено Золота: " + stolen;
        return "Украдено Золота: " + stolen;
    }

    public void show() {
        dialog.showAndWait();
    }
}
