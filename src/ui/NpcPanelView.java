package ui;

import core.PseudoPlayer;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.layout.*;
import model.Card;
import model.ResourceType;

/**
 * Right-side panel showing NPC status:
 *   name, HP, face-down draw pile, resource pool, last played cards.
 *
 * All labels update reactively — HP via a listener on PseudoPlayer,
 * resource counters via MapChangeListener on ResourcePool, last played
 * cards via a listener on PseudoPlayer.
 */
public class NpcPanelView extends VBox {

    public NpcPanelView(PseudoPlayer npc, PseudoPlayer human) {
        super(10);
        setPadding(new Insets(14, 14, 14, 14));
        setPrefWidth(180);
        setMaxWidth(180);
        setStyle(
            "-fx-background-color: #0d0d1a;"
          + "-fx-border-color: rgba(255,255,255,0.08);"
          + "-fx-border-width: 0 0 0 1;"
        );

        // ── Name ──────────────────────────────────────────────────────────────
        String displayName = npc.getUniqueName() != null
            ? npc.getName() + " " + npc.getUniqueName()
            : npc.getName();
        Label nameLabel = new Label(displayName);
        nameLabel.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 13;"
          + "-fx-font-weight: bold;"
        );
        nameLabel.setMaxWidth(Double.MAX_VALUE);
        nameLabel.setAlignment(Pos.CENTER);

        // ── HP ────────────────────────────────────────────────────────────────
        Label hpLabel = new Label(hpText(npc));
        hpLabel.setStyle(
            "-fx-text-fill: #e05050;"
          + "-fx-font-size: 12;"
          + "-fx-font-weight: bold;"
        );
        hpLabel.setMaxWidth(Double.MAX_VALUE);
        hpLabel.setAlignment(Pos.CENTER);
        npc.addHitPointsListener(() -> hpLabel.setText(hpText(npc)));

        // ── Vassal status ─────────────────────────────────────────────────────
        Label vassalLabel = new Label(vassalText(npc));
        vassalLabel.setStyle(
            "-fx-text-fill: #b8860b;"
          + "-fx-font-size: 10;"
        );
        vassalLabel.setMaxWidth(Double.MAX_VALUE);
        vassalLabel.setAlignment(Pos.CENTER);
        npc.addVassalListener(() -> vassalLabel.setText(vassalText(npc)));

        // ── Influence (diplomacy) ──────────────────────────────────────────────
        String donorId = String.valueOf(human.getId());
        Label influenceLabel = new Label(influenceText(npc, donorId));
        influenceLabel.setStyle(
            "-fx-text-fill: #7ec8e3;"
          + "-fx-font-size: 10;"
        );
        influenceLabel.setMaxWidth(Double.MAX_VALUE);
        influenceLabel.setAlignment(Pos.CENTER);
        Runnable refreshInfluence = () -> {
            if (!npc.isVassal() && !npc.isEliminated()) {
                influenceLabel.setText(influenceText(npc, donorId));
                influenceLabel.setVisible(true);
                influenceLabel.setManaged(true);
            } else {
                influenceLabel.setVisible(false);
                influenceLabel.setManaged(false);
            }
        };
        npc.addInfluenceListener(refreshInfluence);
        npc.addVassalListener(refreshInfluence);
        refreshInfluence.run();

        // ── Deck pair: character cards + land cards ───────────────────────────
        HBox miniDeck = buildDecksRow(npc);

        // ── Resources ─────────────────────────────────────────────────────────
        Label resTitle = sectionLabel("Ресурсы:");
        VBox resBox = new VBox(3);
        for (ResourceType rt : ResourceType.values()) {
            Label lbl = new Label(rt.getDisplayName() + ": " + npc.getPool().get(rt));
            lbl.setStyle(
                "-fx-text-fill: " + rt.getColor() + ";"
              + "-fx-font-size: 11;"
            );
            npc.getPool().getObservable().addListener(
                (MapChangeListener<ResourceType, Integer>) c ->
                    lbl.setText(rt.getDisplayName() + ": " + npc.getPool().get(rt))
            );
            resBox.getChildren().add(lbl);
        }

        // ── Last played cards ─────────────────────────────────────────────────
        Label lastTitle = sectionLabel("Последние карты:");
        FlowPane lastCardsPane = new FlowPane(4, 4);
        lastCardsPane.setPrefWrapLength(152);
        refreshLastCards(lastCardsPane, npc);
        npc.addLastPlayedListener(() -> refreshLastCards(lastCardsPane, npc));

        getChildren().addAll(
            nameLabel,
            hpLabel,
            vassalLabel,
            influenceLabel,
            sep(),
            miniDeck,
            sep(),
            resTitle,
            resBox,
            sep(),
            lastTitle,
            lastCardsPane
        );
    }

    // ── Builders ──────────────────────────────────────────────────────────────

    private HBox buildDecksRow(PseudoPlayer npc) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER);
        row.setMaxWidth(Double.MAX_VALUE);
        row.getChildren().addAll(
            buildMiniStack(npc, false),
            buildMiniStack(npc, true)
        );
        return row;
    }

    /** @param land true = land deck (green), false = character deck (blue) */
    private VBox buildMiniStack(PseudoPlayer npc, boolean land) {
        StackPane card = new StackPane();
        card.setPrefSize(60, 80);
        card.setMaxSize(60, 80);
        card.setStyle(land
            ? "-fx-background-color: #1a3a0f; -fx-background-radius: 5;"
            + "-fx-border-color: #2e6b1a; -fx-border-radius: 5; -fx-border-width: 2;"
            : "-fx-background-color: #0f3460; -fx-background-radius: 5;"
            + "-fx-border-color: #1a4a8a; -fx-border-radius: 5; -fx-border-width: 2;"
        );

        Label count = new Label();
        count.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 17; -fx-font-weight: bold;");
        card.getChildren().add(count);

        Runnable refresh = () -> count.setText(String.valueOf(land
            ? npc.getLandCount()
            : npc.getDrawPile().size() + npc.getDiscardPile().size() + npc.getHand().size()
        ));
        refresh.run();

        if (land) {
            npc.getLandDrawPile().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
            npc.getLandHand().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
            npc.getLandDiscardPile().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
        } else {
            npc.getDrawPile().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
            npc.getDiscardPile().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
            npc.getHand().getCards().addListener((ListChangeListener<Card>) c -> refresh.run());
        }

        Label caption = new Label(land ? "Земли" : "Карты");
        caption.setStyle("-fx-text-fill: rgba(255,255,255,0.35); -fx-font-size: 9;");

        VBox box = new VBox(3, card, caption);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private void refreshLastCards(FlowPane pane, PseudoPlayer npc) {
        pane.getChildren().clear();
        if (npc.getLastPlayedCards().isEmpty()) {
            Label none = new Label("—");
            none.setStyle("-fx-text-fill: rgba(255,255,255,0.3); -fx-font-size: 11;");
            pane.getChildren().add(none);
            return;
        }
        for (Card card : npc.getLastPlayedCards()) {
            Label lbl = new Label(card.getName());
            lbl.setWrapText(false);
            lbl.setStyle(
                "-fx-text-fill: white;"
              + "-fx-font-size: 9;"
              + "-fx-background-color: #16213e;"
              + "-fx-background-radius: 4;"
              + "-fx-border-color: rgba(255,255,255,0.15);"
              + "-fx-border-radius: 4;"
              + "-fx-border-width: 1;"
              + "-fx-padding: 3 5;"
            );
            pane.getChildren().add(lbl);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String hpText(PseudoPlayer npc) {
        return "\u2665 HP: " + npc.getHitPoints() + " / " + npc.getMaxHitPoints();
    }

    private String influenceText(PseudoPlayer npc, String donorId) {
        return "\u29c6 \u0412\u043b\u0438\u044f\u043d\u0438\u0435: " + npc.getInfluenceFrom(donorId)
             + " / " + npc.getAutonomy();
    }

    private String vassalText(PseudoPlayer npc) {
        if (npc.isEliminated()) return "\u2620 Выбыл";
        if (npc.isVassal())     return "\u2691 Вассал: " + npc.getSuzerain().getDisplayName();
        if (!npc.getVassals().isEmpty()) return "\u2691 Вассалов: " + npc.getVassals().size();
        return "";
    }

    private Label sectionLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: rgba(255,255,255,0.45); -fx-font-size: 10;");
        return lbl;
    }

    private Separator sep() {
        Separator s = new Separator(Orientation.HORIZONTAL);
        s.setStyle("-fx-background-color: rgba(255,255,255,0.07);");
        return s;
    }
}
