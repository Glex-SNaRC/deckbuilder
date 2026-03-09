package ui;

import core.DeckManager;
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

/**
 * Modal dialog for spending CONTROL to expand hand sizes.
 *
 * Shows two options: increase the character hand size by 1,
 * or increase the land hand size by 1.
 * The chosen option raises the expansion cost by 1.
 */
public class ExpandDialog {

    private final Stage dialog;

    public ExpandDialog(Window owner, DeckManager manager) {
        dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(owner);
        dialog.setTitle("Расширение");
        dialog.setResizable(false);

        VBox root = new VBox(20);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28));
        root.setStyle("-fx-background-color: #1a1a2e;");

        Label title = new Label("Выберите расширение");
        title.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 14;"
          + "-fx-font-weight: bold;"
        );

        Label subtitle = new Label("Стоимость расширения возрастёт на 1");
        subtitle.setStyle("-fx-text-fill: rgba(255,255,255,0.5); -fx-font-size: 11;");

        VBox handOption = makeOption(
            "Рука персонажей +1",
            "Текущий размер: " + manager.getHumanPlayer().getHandSize(),
            () -> { manager.expandHandSize(); dialog.close(); }
        );

        VBox landOption = makeOption(
            "Рука земель +1",
            "Текущий размер: " + manager.getHumanPlayer().getLandHandSize(),
            () -> { manager.expandLandHandSize(); dialog.close(); }
        );

        VBox buildingOption = makeOption(
            "Рука построек +1",
            "Текущий размер: " + manager.getHumanPlayer().getBuildingHandSize(),
            () -> { manager.expandBuildingHandSize(); dialog.close(); }
        );

        HBox options = new HBox(20, handOption, landOption, buildingOption);
        options.setAlignment(Pos.CENTER);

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

        root.getChildren().addAll(title, subtitle, options, cancelBtn);
        dialog.setScene(new Scene(root));
    }

    private VBox makeOption(String label, String description, Runnable action) {
        VBox box = new VBox(8);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(16, 24, 16, 24));
        box.setMinWidth(160);
        box.setStyle("-fx-background-color: #2a2a4e; -fx-background-radius: 8; -fx-cursor: hand;");

        Label lbl = new Label(label);
        lbl.setStyle(
            "-fx-text-fill: #7B68EE;"
          + "-fx-font-size: 13;"
          + "-fx-font-weight: bold;"
        );

        Label desc = new Label(description);
        desc.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 11;");

        box.getChildren().addAll(lbl, desc);

        box.setOnMouseEntered(e ->
            box.setStyle("-fx-background-color: #3a3a6e; -fx-background-radius: 8; -fx-cursor: hand;")
        );
        box.setOnMouseExited(e ->
            box.setStyle("-fx-background-color: #2a2a4e; -fx-background-radius: 8; -fx-cursor: hand;")
        );
        box.setOnMouseClicked(e -> action.run());

        return box;
    }

    public void show() {
        dialog.showAndWait();
    }
}
