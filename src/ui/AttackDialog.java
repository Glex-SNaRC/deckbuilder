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
 * Modal dialog for attacking a target pseudo-player.
 *
 * Shows a slider from 0 to the human player's current ATTACK.
 * Confirms spend of ATTACK; target's DEFENSE absorbs first, remainder as HP damage.
 */
public class AttackDialog {

    private final Stage dialog;

    public AttackDialog(Window owner, DeckManager manager, PseudoPlayer target) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Атака");
        dialog.setResizable(false);

        PseudoPlayer human = manager.getHumanPlayer();
        int maxAttack    = human.getPool().get(ResourceType.ATTACK);
        int targetDef    = target.getPool().get(ResourceType.DEFENSE);

        VBox root = new VBox(14);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #1a1a2e;");
        root.setPrefWidth(360);

        Label title = new Label("Атака на " + target.getName());
        title.setStyle(
            "-fx-text-fill: #C41E3A;"
          + "-fx-font-size: 14;"
          + "-fx-font-weight: bold;"
        );

        Label defLabel = new Label("Защита цели: " + targetDef);
        defLabel.setStyle("-fx-text-fill: #4169E1; -fx-font-size: 12;");

        Label availLabel = new Label("Доступная Атака: " + maxAttack);
        availLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 12;");

        // ── Slider ────────────────────────────────────────────────────────────
        int sliderMax = Math.max(maxAttack, 1);
        Slider slider = new Slider(0, sliderMax, 0);
        slider.setMajorTickUnit(sliderMax);
        slider.setMinorTickCount(Math.max(sliderMax - 1, 0));
        slider.setShowTickMarks(true);
        slider.setShowTickLabels(true);
        slider.setSnapToTicks(false);
        slider.setDisable(maxAttack == 0);

        Label valueLabel = new Label("Сила атаки: 0");
        valueLabel.setStyle("-fx-text-fill: white; -fx-font-size: 13; -fx-font-weight: bold;");

        Label effectLabel = new Label(effectText(0, targetDef));
        effectLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 11;");

        slider.valueProperty().addListener((obs, oldVal, newVal) -> {
            int val = newVal.intValue();
            valueLabel.setText("Сила атаки: " + val);
            effectLabel.setText(effectText(val, targetDef));
        });

        // ── Buttons ───────────────────────────────────────────────────────────
        Button attackBtn = new Button("Атаковать!");
        attackBtn.setStyle(
            "-fx-background-color: #C41E3A;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 20;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
          + "-fx-cursor: hand;"
        );
        attackBtn.setDisable(maxAttack == 0);
        attackBtn.setOnMouseEntered(e -> attackBtn.setOpacity(0.8));
        attackBtn.setOnMouseExited(e  -> attackBtn.setOpacity(1.0));
        attackBtn.setOnAction(e -> {
            manager.attackPlayer(target, (int) slider.getValue());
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

        HBox btnRow = new HBox(12, attackBtn, cancelBtn);
        btnRow.setAlignment(Pos.CENTER);

        root.getChildren().addAll(
            title, defLabel, availLabel,
            slider, valueLabel, effectLabel,
            btnRow
        );
        dialog.setScene(new Scene(root));
    }

    private String effectText(int attack, int defense) {
        if (attack == 0)       return "Без атаки";
        int absorbed  = Math.min(attack, defense);
        int damage    = attack - absorbed;
        if (absorbed > 0 && damage == 0) return "Полностью поглощено Защитой (" + defense + ")";
        if (absorbed > 0)                return "Поглощено: " + absorbed + "  |  Урон: " + damage;
        return "Урон: " + damage;
    }

    public void show() {
        dialog.showAndWait();
    }
}
