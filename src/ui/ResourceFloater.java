package ui;

import javafx.animation.*;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.text.Text;
import javafx.util.Duration;
import model.ResourcePool;
import model.ResourceType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Static utility for floating resource-change text animations.
 * Creates colored "+2 Еда" / "-1 Золото" labels that float upward
 * and fade out, positioned above a source node (card or resource panel).
 */
public class ResourceFloater {

    private static Pane glassPane;

    /** Stagger counter — increments per text, resets after a pause. */
    private static int staggerIndex = 0;
    private static PauseTransition staggerReset;

    private static final int STAGGER_MS   = 150;
    private static final int FLOAT_MS     = 800;
    private static final double FLOAT_DY  = -60;
    private static final double FONT_SIZE = 16;

    public static void init(Pane glass) {
        glassPane = glass;
    }

    // ── Delta computation ───────────────────────────────────────────────────

    /**
     * Compute non-zero resource deltas between a before-snapshot and current pool state.
     * Returns only entries where delta != 0.
     */
    public static Map<ResourceType, Integer> computeDelta(
            Map<ResourceType, Integer> before, ResourcePool after) {
        Map<ResourceType, Integer> delta = new EnumMap<>(ResourceType.class);
        for (ResourceType rt : ResourceType.values()) {
            int diff = after.get(rt) - before.getOrDefault(rt, 0);
            if (diff != 0) delta.put(rt, diff);
        }
        return delta;
    }

    // ── Float above a card or node ──────────────────────────────────────────

    /**
     * Show floating resource texts above {@code anchor} (typically a CardView).
     * Each non-zero delta creates a colored label that floats up and fades.
     */
    public static void floatAbove(Node anchor, Map<ResourceType, Integer> deltas) {
        if (glassPane == null || anchor == null || deltas.isEmpty()) return;
        if (anchor.getScene() == null) return;

        Bounds bounds = anchor.localToScene(anchor.getBoundsInLocal());
        if (bounds == null) return;

        double centerX = bounds.getMinX() + bounds.getWidth() / 2;
        double topY = bounds.getMinY();

        for (Map.Entry<ResourceType, Integer> entry : deltas.entrySet()) {
            int delay = staggerIndex * STAGGER_MS;
            createFloatingText(entry.getKey(), entry.getValue(), null, centerX, topY, delay);
            staggerIndex++;
        }
        scheduleStaggerReset();
    }

    /**
     * Show floating resource texts above {@code panel} (resource panel HBox),
     * prefixed with a player name for cross-player effects.
     */
    public static void floatAbovePanel(Node panel, String playerName,
                                       Map<ResourceType, Integer> deltas) {
        if (glassPane == null || panel == null || deltas.isEmpty()) return;
        if (panel.getScene() == null) return;

        Bounds bounds = panel.localToScene(panel.getBoundsInLocal());
        if (bounds == null) return;

        double centerX = bounds.getMinX() + bounds.getWidth() / 2;
        double topY = bounds.getMinY();

        for (Map.Entry<ResourceType, Integer> entry : deltas.entrySet()) {
            int delay = staggerIndex * STAGGER_MS;
            createFloatingText(entry.getKey(), entry.getValue(), playerName, centerX, topY, delay);
            staggerIndex++;
        }
        scheduleStaggerReset();
    }

    // ── Internal ────────────────────────────────────────────────────────────

    private static void createFloatingText(ResourceType rt, int amount, String prefix,
                                           double centerX, double topY, int delayMs) {
        String sign = amount > 0 ? "+" : "";
        String label = sign + amount + " " + rt.getDisplayName();
        if (prefix != null && !prefix.isEmpty()) {
            label = prefix + ": " + label;
        }

        Text text = new Text(label);
        text.setStyle(
            "-fx-fill: " + rt.getColor() + ";"
          + "-fx-font-size: " + FONT_SIZE + ";"
          + "-fx-font-weight: bold;"
          + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.8), 3, 0, 0, 1);"
        );

        // Center the text horizontally, start well above the card's top edge
        double textWidth = text.getLayoutBounds().getWidth();
        text.setLayoutX(centerX - textWidth / 2);
        text.setLayoutY(topY - 10 - (staggerIndex * 20));
        text.setOpacity(0);

        glassPane.getChildren().add(text);
        text.toFront();

        PauseTransition wait = new PauseTransition(Duration.millis(delayMs));
        wait.setOnFinished(e -> {
            text.setOpacity(1.0);

            TranslateTransition move = new TranslateTransition(Duration.millis(FLOAT_MS), text);
            move.setByY(FLOAT_DY);
            move.setInterpolator(Interpolator.EASE_OUT);

            FadeTransition fade = new FadeTransition(Duration.millis(FLOAT_MS), text);
            fade.setFromValue(1.0);
            fade.setToValue(0.0);
            fade.setDelay(Duration.millis(200));  // stay visible briefly before fading

            ParallelTransition anim = new ParallelTransition(move, fade);
            anim.setOnFinished(ev -> glassPane.getChildren().remove(text));
            anim.play();
        });
        wait.play();
    }

    private static void scheduleStaggerReset() {
        if (staggerReset != null) staggerReset.stop();
        staggerReset = new PauseTransition(Duration.millis(1200));
        staggerReset.setOnFinished(e -> staggerIndex = 0);
        staggerReset.play();
    }
}
