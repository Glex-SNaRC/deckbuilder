package ui;

import javafx.animation.*;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/**
 * Static utility for card movement animations.
 *
 * A transparent glass pane (set via {@link #setGlassPane}) sits on top of the
 * entire scene. Animations use ghost nodes placed on the glass pane so they
 * remain visible even after the source card is removed from the scene graph.
 */
public class CardAnimator {

    private static Pane glassPane;
    private static Node characterDiscardTarget;
    private static Node buildingDiscardTarget;
    private static Node drawPileTarget;

    // ── Initialisation ────────────────────────────────────────────────────────

    public static void setGlassPane(Pane p)            { glassPane = p; }
    public static Pane getGlassPane()                  { return glassPane; }

    public static void registerDiscardTargets(Node characterDiscard, Node buildingDiscard) {
        characterDiscardTarget = characterDiscard;
        buildingDiscardTarget  = buildingDiscard;
    }

    public static void registerDrawPile(Node n)        { drawPileTarget = n; }

    // ── One-shot card play (from Hand) ────────────────────────────────────────

    /** Animate a character card flying to the character discard pile. */
    public static void flyToCharacterDiscard(Node source) {
        flySnapshot(source, characterDiscardTarget);
    }

    /** Animate a building card flying to the building discard pile. */
    public static void flyToBuildingDiscard(Node source) {
        flySnapshot(source, buildingDiscardTarget);
    }

    // ── Batch hand discard (called by HandView.animateDiscardAll) ─────────────

    /**
     * Fly a pre-created ghost ImageView to the character discard pile.
     * The ghost is already positioned on the glass pane at its source location.
     * Calls {@code onFinished} when the animation completes.
     */
    public static void flyGhostToCharacterDiscard(ImageView ghost, int delayMs, Runnable onFinished) {
        flyGhost(ghost, characterDiscardTarget, delayMs, onFinished);
    }

    // ── Draw animation (cards fly from draw pile to hand) ─────────────────────

    /**
     * Animate a card appearing from the draw pile.
     * Uses a brief PauseTransition so that the JavaFX layout pass can complete
     * before positions are queried.
     */
    public static void animateDrawFromPile(Node card, int delayMs) {
        card.setOpacity(0);
        int effectiveDelay = Math.max(60, delayMs);  // ensure layout has settled

        PauseTransition wait = new PauseTransition(Duration.millis(effectiveDelay));
        wait.setOnFinished(e -> {
            if (drawPileTarget == null || drawPileTarget.getScene() == null
                    || card.getScene() == null) {
                fallbackEntrance(card);
                return;
            }

            Bounds drawB = drawPileTarget.localToScene(drawPileTarget.getBoundsInLocal());
            Bounds cardB = card.localToScene(card.getBoundsInLocal());
            if (drawB == null || cardB == null) { fallbackEntrance(card); return; }

            // Start card at draw pile's scene position, then move to its final spot
            double startX = drawB.getCenterX() - cardB.getCenterX();
            double startY = drawB.getCenterY() - cardB.getCenterY();

            card.setTranslateX(startX);
            card.setTranslateY(startY);

            TranslateTransition move = new TranslateTransition(Duration.millis(320), card);
            move.setToX(0);
            move.setToY(0);
            move.setInterpolator(Interpolator.EASE_OUT);

            FadeTransition fade = new FadeTransition(Duration.millis(200), card);
            fade.setFromValue(0.0);
            fade.setToValue(1.0);
            fade.setDelay(Duration.millis(80));  // appear slightly after starting to move

            new ParallelTransition(move, fade).play();
        });
        wait.play();
    }

    // ── Shuffle animation (discard → draw pile, background) ───────────────────

    /**
     * Show face-down ghost cards flying from the character discard pile to the
     * draw pile — triggered when the draw pile is reshuffled from the discard.
     * Runs in the background (non-blocking).
     */
    public static void animateShuffle() {
        if (glassPane == null || characterDiscardTarget == null || drawPileTarget == null) return;

        Bounds src = characterDiscardTarget.localToScene(characterDiscardTarget.getBoundsInLocal());
        Bounds dst = drawPileTarget.localToScene(drawPileTarget.getBoundsInLocal());
        if (src == null || dst == null) return;

        final double dx = dst.getCenterX() - src.getCenterX();
        final double dy = dst.getCenterY() - src.getCenterY();

        int count = 7;
        for (int i = 0; i < count; i++) {
            final int idx = i;
            double jitterX = (Math.random() - 0.5) * 10;
            double jitterY = (Math.random() - 0.5) * 10;

            // Face-down card shape (styled like the draw pile layers)
            Region ghost = new Region();
            ghost.setPrefSize(CardView.CARD_W * 0.68, CardView.CARD_H * 0.68);
            ghost.setStyle(
                "-fx-background-color: #0b2a50;"
              + "-fx-background-radius: 6;"
              + "-fx-border-color: #1a4a8a;"
              + "-fx-border-radius: 6;"
              + "-fx-border-width: 1.5;"
            );
            ghost.setLayoutX(src.getMinX() + jitterX);
            ghost.setLayoutY(src.getMinY() + jitterY);
            ghost.setOpacity(0);
            glassPane.getChildren().add(ghost);

            PauseTransition delay = new PauseTransition(Duration.millis(idx * 55));
            delay.setOnFinished(ev -> {
                FadeTransition fadeIn  = new FadeTransition(Duration.millis(70),  ghost);
                fadeIn.setToValue(0.85);

                TranslateTransition move = new TranslateTransition(Duration.millis(380), ghost);
                move.setByX(dx);
                move.setByY(dy);
                move.setInterpolator(Interpolator.EASE_IN);

                FadeTransition fadeOut = new FadeTransition(Duration.millis(160), ghost);
                fadeOut.setFromValue(0.85);
                fadeOut.setToValue(0.0);
                fadeOut.setDelay(Duration.millis(220));

                ParallelTransition anim = new ParallelTransition(fadeIn, move, fadeOut);
                anim.setOnFinished(e2 -> glassPane.getChildren().remove(ghost));
                anim.play();
            });
            delay.play();
        }
    }

    // ── Entrance animation (simple fallback / land / building entrance) ────────

    /**
     * Slide-up + fade-in entrance animation for a newly appearing card.
     * @param node     the card node to animate
     * @param delayMs  milliseconds to wait before starting (for stagger)
     */
    public static void animateEntrance(Node node, int delayMs) {
        node.setOpacity(0);
        node.setTranslateY(20);

        FadeTransition      ft = new FadeTransition(Duration.millis(220), node);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);

        TranslateTransition tt = new TranslateTransition(Duration.millis(220), node);
        tt.setFromY(20);
        tt.setToY(0);

        ParallelTransition pt = new ParallelTransition(ft, tt);
        pt.setDelay(Duration.millis(delayMs));
        pt.play();
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    /** Snapshot {@code source} and fly the ghost to {@code target}. */
    private static void flySnapshot(Node source, Node target) {
        if (glassPane == null || source == null || target == null) return;
        if (!source.isVisible() || source.getScene() == null) return;

        WritableImage snapshot = source.snapshot(null, null);
        ImageView ghost = new ImageView(snapshot);

        Bounds srcScene = source.localToScene(source.getBoundsInLocal());
        ghost.setLayoutX(srcScene.getMinX());
        ghost.setLayoutY(srcScene.getMinY());
        glassPane.getChildren().add(ghost);

        flyGhost(ghost, target, 0, null);
    }

    /** Animate {@code ghost} (already on glass pane) flying to {@code target}. */
    private static void flyGhost(ImageView ghost, Node target, int delayMs, Runnable onFinished) {
        if (target == null) {
            glassPane.getChildren().remove(ghost);
            if (onFinished != null) onFinished.run();
            return;
        }

        PauseTransition wait = new PauseTransition(Duration.millis(delayMs));
        wait.setOnFinished(e -> {
            Bounds dstScene = target.localToScene(target.getBoundsInLocal());
            double dx = dstScene.getMinX() - ghost.getLayoutX();
            double dy = dstScene.getMinY() - ghost.getLayoutY();

            Duration dur = Duration.millis(280);

            TranslateTransition move  = new TranslateTransition(dur, ghost);
            move.setByX(dx);
            move.setByY(dy);
            move.setInterpolator(Interpolator.EASE_IN);

            FadeTransition fade  = new FadeTransition(dur, ghost);
            fade.setToValue(0.0);

            ScaleTransition scale = new ScaleTransition(dur, ghost);
            scale.setToX(0.55);
            scale.setToY(0.55);

            ParallelTransition anim = new ParallelTransition(move, fade, scale);
            anim.setOnFinished(ev -> {
                glassPane.getChildren().remove(ghost);
                if (onFinished != null) onFinished.run();
            });
            anim.play();
        });
        wait.play();
    }

    private static void fallbackEntrance(Node node) {
        node.setTranslateY(20);
        FadeTransition ft = new FadeTransition(Duration.millis(220), node);
        ft.setToValue(1.0);
        TranslateTransition tt = new TranslateTransition(Duration.millis(220), node);
        tt.setToY(0);
        new ParallelTransition(ft, tt).play();
    }
}
