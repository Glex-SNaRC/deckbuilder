package ui;

import core.GameLogger;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Right-side panel that displays all game log entries in real time.
 * Fixed width 220px; auto-scrolls to the newest entry.
 */
public class LogView extends VBox {

    private static final double PANEL_WIDTH = 220.0;

    public LogView(GameLogger logger) {
        setPrefWidth(PANEL_WIDTH);
        setMaxWidth(PANEL_WIDTH);
        setMinWidth(PANEL_WIDTH);
        setStyle(
            "-fx-background-color: #0d0d1a;"
          + "-fx-border-color: rgba(255,255,255,0.10);"
          + "-fx-border-width: 0 0 0 1;"
        );

        // ── Header ───────────────────────────────────────────────────────────
        Label header = new Label("Журнал событий");
        header.setMaxWidth(Double.MAX_VALUE);
        header.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 11;"
          + "-fx-font-weight: bold;"
          + "-fx-padding: 9 10 7 10;"
          + "-fx-background-color: #0a0a14;"
          + "-fx-border-color: rgba(255,255,255,0.10);"
          + "-fx-border-width: 0 0 1 0;"
        );

        // ── Entries container inside a scroll pane ───────────────────────────
        VBox entriesBox = new VBox(3);
        entriesBox.setPadding(new Insets(6, 8, 6, 8));

        ScrollPane scroll = new ScrollPane(entriesBox);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setStyle("-fx-background: #0d0d1a; -fx-background-color: #0d0d1a;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        getChildren().addAll(header, scroll);

        // ── Populate existing entries then listen for changes ─────────────────
        for (String entry : logger.getEntries()) {
            entriesBox.getChildren().add(makeLabel(entry));
        }

        logger.getEntries().addListener((ListChangeListener<String>) change -> {
            while (change.next()) {
                if (change.wasAdded()) {
                    for (String msg : change.getAddedSubList()) {
                        entriesBox.getChildren().add(makeLabel(msg));
                    }
                }
                if (change.wasRemoved()) {
                    int count = Math.min(change.getRemovedSize(), entriesBox.getChildren().size());
                    if (count > 0) entriesBox.getChildren().remove(0, count);
                }
            }
            scroll.layout();
            scroll.setVvalue(1.0);
        });
    }

    private Label makeLabel(String text) {
        Label lbl = new Label(text);
        lbl.setWrapText(true);
        lbl.setMaxWidth(PANEL_WIDTH - 20);
        lbl.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.78);"
          + "-fx-font-size: 10;"
          + "-fx-padding: 1 0;"
        );
        return lbl;
    }
}
