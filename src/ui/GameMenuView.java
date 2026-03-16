package ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Full-screen overlay for the start menu, victory, and defeat screens.
 */
public class GameMenuView extends StackPane {

    public enum MenuMode { START, VICTORY, DEFEAT }

    public GameMenuView(MenuMode mode, String message, Runnable onNewGame) {
        setStyle("-fx-background-color: #1a1a2e;");

        VBox content = new VBox(24);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(40));

        // Title
        Label title = new Label("Deckbuilder Engine");
        title.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 36;"
          + "-fx-font-weight: bold;"
        );
        content.getChildren().add(title);

        // Subtitle (victory/defeat message)
        if (mode != MenuMode.START && message != null && !message.isEmpty()) {
            Label subtitle = new Label(message);
            String color = (mode == MenuMode.VICTORY) ? "#55cc55" : "#e05050";
            subtitle.setStyle(
                "-fx-text-fill: " + color + ";"
              + "-fx-font-size: 18;"
              + "-fx-font-weight: bold;"
              + "-fx-wrap-text: true;"
              + "-fx-text-alignment: center;"
            );
            subtitle.setMaxWidth(600);
            content.getChildren().add(subtitle);
        }

        // New Game button
        Button newGameBtn = new Button("Новая игра");
        newGameBtn.setStyle(
            "-fx-background-color: #1a5c4a;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 8;"
          + "-fx-padding: 12 32;"
          + "-fx-font-size: 16;"
          + "-fx-cursor: hand;"
        );
        newGameBtn.setOnMouseEntered(e -> newGameBtn.setOpacity(0.75));
        newGameBtn.setOnMouseExited(e  -> newGameBtn.setOpacity(1.0));
        newGameBtn.setOnAction(e -> onNewGame.run());
        content.getChildren().add(newGameBtn);

        setAlignment(Pos.CENTER);
        getChildren().add(content);
    }
}
