package ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import model.effect.ConvertEffect;

import java.util.function.IntConsumer;

/**
 * Modal dialog for a ConvertEffect card (e.g. "Продавец").
 *
 * Shows a slider letting the player choose how many units of the source
 * resource to convert. The step size and minimum are taken directly from
 * the effect's {@code per} field — nothing is hardcoded.
 *
 * If the player has fewer than {@code per} units available the dialog
 * must not be opened (enforced by the caller in HandView).
 */
public class ConvertDialog {

    private final Stage dialog;

    /**
     * @param effect    the ConvertEffect whose parameters drive the slider
     * @param available current amount of the source resource in the pool
     * @param owner     parent window (for modality)
     * @param onConfirm called with the chosen batch count when the player confirms
     */
    public ConvertDialog(ConvertEffect effect, int available, Window owner, IntConsumer onConfirm) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Конвертация " + effect.getFrom().getDisplayName());
        dialog.setResizable(false);

        int per        = effect.getPer();
        int maxBatches = available / per;
        int maxUnits   = maxBatches * per;

        // ── Root layout ───────────────────────────────────────────────────────
        VBox root = new VBox(18);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28, 32, 24, 32));
        root.setStyle("-fx-background-color: #1a1a2e;");

        // ── Header ────────────────────────────────────────────────────────────
        Label header = new Label(
            effect.getFrom().getDisplayName() + " → " + effect.getTo().getDisplayName());
        header.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 15;"
          + "-fx-font-weight: bold;"
        );

        Label availableLabel = new Label(
            "Доступно: " + available + " " + effect.getFrom().getDisplayName());
        availableLabel.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 11;");

        // ── Slider ────────────────────────────────────────────────────────────
        Slider slider = new Slider(0, maxUnits, maxUnits);
        slider.setBlockIncrement(per);
        slider.setMajorTickUnit(per);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(true);
        slider.setShowTickMarks(maxBatches <= 10);
        slider.setShowTickLabels(maxBatches <= 10);
        slider.setPrefWidth(280);
        slider.setStyle("-fx-padding: 4 0;");

        // ── Live preview label ─────────────────────────────────────────────
        Label previewLabel = new Label();
        previewLabel.setStyle(
            "-fx-font-size: 16;"
          + "-fx-font-weight: bold;"
          + "-fx-text-fill: white;"
        );

        Runnable updatePreview = () -> {
            int units   = (int) Math.round(slider.getValue() / per) * per;
            int batches = units / per;
            int gained  = batches * effect.getProduce();
            previewLabel.setText(
                units  + " " + effect.getFrom().getDisplayName()
              + "  →  "
              + gained + " " + effect.getTo().getDisplayName());
        };
        updatePreview.run();
        slider.valueProperty().addListener((obs, oldVal, newVal) -> updatePreview.run());

        // ── Buttons ───────────────────────────────────────────────────────────
        Button confirmBtn = new Button("Применить");
        confirmBtn.setStyle(
            "-fx-background-color: #2e7d32;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 8 28;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
          + "-fx-cursor: hand;"
        );
        confirmBtn.setOnMouseEntered(e -> confirmBtn.setOpacity(0.82));
        confirmBtn.setOnMouseExited(e  -> confirmBtn.setOpacity(1.0));
        confirmBtn.setOnAction(e -> {
            int units   = (int) Math.round(slider.getValue() / per) * per;
            int batches = units / per;
            dialog.close();
            onConfirm.accept(batches);
        });

        Button cancelBtn = new Button("Отмена");
        cancelBtn.setStyle(
            "-fx-background-color: #444;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 8 20;"
          + "-fx-font-size: 12;"
          + "-fx-cursor: hand;"
        );
        cancelBtn.setOnMouseEntered(e -> cancelBtn.setOpacity(0.75));
        cancelBtn.setOnMouseExited(e  -> cancelBtn.setOpacity(1.0));
        cancelBtn.setOnAction(e -> dialog.close());

        HBox buttons = new HBox(12, confirmBtn, cancelBtn);
        buttons.setAlignment(Pos.CENTER);

        root.getChildren().addAll(header, availableLabel, slider, previewLabel, buttons);

        Scene scene = new Scene(root);
        dialog.setScene(scene);
    }

    public void show() {
        dialog.showAndWait();
    }
}
