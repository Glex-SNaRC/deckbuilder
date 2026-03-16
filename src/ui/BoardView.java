package ui;

import core.DeckManager;
import core.GameLogger;
import core.PseudoPlayer;
import javafx.collections.ListChangeListener;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import model.ResourcePool;
import model.ResourceType;
import model.WinCondition;
import model.WinScenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Root view of the application.
 *
 * Layout:
 * ┌──────────────────────────────────────────────────────────────────┐
 * │  TOP BAR  title │ Еда:0 Золото:0 Атака:0 Труд:0                 │
 * │           Добор / Сброс / Изгнание / Магазин counters            │
 * ├──────────────────────────────────────────────────────────────────┤
 * │  TAB: [Магазин] [Мир]                                            │
 * │  Магазин → TradingRowView                                        │
 * │  Мир     → NpcPanelView per non-human player                     │
 * ├──────────────────────────────────────────────────────────────────┤
 * │  LAND HAND  (auto-played lands this turn)                         │
 * ├──────────────────────────────────────────────────────────────────┤
 * │  HAND  (scrollable fan)                                           │
 * ├──────────────────────────────────────────────────────────────────┤
 * │  BOTTOM  zone views + action buttons                              │
 * └──────────────────────────────────────────────────────────────────┘
 */
public class BoardView extends BorderPane {

    private Stage    ownerStage;
    private Runnable winConditionRefresher = () -> {};
    private HBox     resourcePanel;
    private Runnable onVictory;
    private Runnable onDefeat;

    public void setOnVictory(Runnable r) { this.onVictory = r; }
    public void setOnDefeat(Runnable r)  { this.onDefeat = r; }

    public BoardView(DeckManager manager) {
        setStyle("-fx-background-color: #1a1a2e;");

        setTop(buildTopBar(manager));
        setCenter(buildCenterSection(manager));
        setBottom(buildPlayArea(manager));
        setRight(new LogView(manager.getLogger()));
    }

    /** Called by MainApp after the Stage is available so dialogs can use it as owner. */
    public void setOwnerStage(Stage stage) {
        this.ownerStage = stage;
    }

    // ── Top bar ───────────────────────────────────────────────────────────────

    private VBox buildTopBar(DeckManager manager) {
        VBox top = new VBox(0);
        top.setStyle("-fx-background-color: #0d0d1a;");

        // Row 1: title + resource pool
        HBox row1 = new HBox(16);
        row1.setPadding(new Insets(10, 20, 6, 20));
        row1.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("Deckbuilder Engine");
        title.setStyle("-fx-text-fill: #ffd700; -fx-font-size: 15; -fx-font-weight: bold;");

        row1.getChildren().add(title);

        // Win conditions block (right side of row1)
        WinScenario scenario = manager.getWinScenario();
        if (scenario != null && !scenario.conditions.isEmpty()) {
            PseudoPlayer human = manager.getHumanPlayer();
            List<PseudoPlayer> allPlayers = manager.getTurnManager().getPlayers();

            VBox condBox = new VBox(2);
            condBox.setAlignment(Pos.CENTER_RIGHT);
            condBox.setPadding(new Insets(0, 4, 0, 4));

            Label scenTitle = new Label(scenario.name);
            scenTitle.setStyle("-fx-text-fill: rgba(255,255,255,0.4); -fx-font-size: 10;");
            condBox.getChildren().add(scenTitle);

            List<Label> condLabels = new ArrayList<>();
            for (WinCondition cond : scenario.conditions) {
                Label lbl = new Label(cond.description);
                condLabels.add(lbl);
                condBox.getChildren().add(lbl);
            }

            Runnable refreshConds = () -> {
                for (int i = 0; i < scenario.conditions.size(); i++) {
                    boolean met = scenario.conditions.get(i).evaluate(human, allPlayers);
                    condLabels.get(i).setStyle(met
                        ? "-fx-text-fill: #55cc55; -fx-font-size: 11; -fx-strikethrough: true;"
                        : "-fx-text-fill: rgba(255,255,255,0.7); -fx-font-size: 11;");
                }
            };
            refreshConds.run();
            this.winConditionRefresher = refreshConds;

            ListChangeListener<model.Card> landListener = c -> refreshConds.run();
            human.getLandDrawPile().getCards().addListener(landListener);
            human.getLandHand().getCards().addListener(landListener);
            human.getLandDiscardPile().getCards().addListener(landListener);

            Region hSpacer = new Region();
            HBox.setHgrow(hSpacer, Priority.ALWAYS);
            row1.getChildren().addAll(hSpacer, condBox);
        }

        // Row 2: zone counters (including shop deck)
        HBox row2 = new HBox(20);
        row2.setPadding(new Insets(0, 20, 8, 20));
        row2.setAlignment(Pos.CENTER_LEFT);
        row2.getChildren().addAll(
            makeZoneLabel("Добор: ",     manager.getDrawPile()),
            makeZoneLabel("Сброс: ",     manager.getDiscardPile()),
            makeZoneLabel("Изгнание: ",  manager.getExilePile()),
            makeZoneLabel("Магазин: ",   manager.getShopDeck())
        );

        top.getChildren().addAll(row1, row2);
        return top;
    }

    private HBox buildResourcePanel(ResourcePool pool, PseudoPlayer human) {
        HBox panel = new HBox(14);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(4, 10, 4, 10));
        panel.setStyle(
            "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 8;"
        );
        Label hpLabel = new Label(hpText(human));
        hpLabel.setStyle("-fx-text-fill: #e05050; -fx-font-size: 13; -fx-font-weight: bold;");
        human.addHitPointsListener(() -> hpLabel.setText(hpText(human)));
        panel.getChildren().add(hpLabel);
        for (ResourceType rt : ResourceType.values()) {
            if (rt == ResourceType.CONTROL) continue; // shown on expansion button instead
            Label lbl = new Label(rt.getDisplayName() + ": " + pool.get(rt));
            lbl.setStyle(
                "-fx-text-fill: " + rt.getColor() + ";"
              + "-fx-font-size: 12;"
              + "-fx-font-weight: bold;"
            );
            pool.getObservable().addListener(
                (MapChangeListener<ResourceType, Integer>) c ->
                    lbl.setText(rt.getDisplayName() + ": " + pool.get(rt))
            );
            panel.getChildren().add(lbl);
        }
        return panel;
    }

    private static final String[][] MILITARY_CLASSES = {
        {"Infantry", "Пехота",   "#8B3A3A"},
        {"Cavalry",  "Конница",  "#3A5A8B"},
        {"Archery",  "Стрелки",  "#3A7A3A"},
    };

    private HBox buildVulnerabilityPanel(PseudoPlayer player) {
        HBox panel = new HBox(10);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(4, 10, 4, 10));
        panel.setStyle(
            "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 8;"
        );

        Label title = new Label("Метки:");
        title.setStyle("-fx-text-fill: rgba(255,255,255,0.45); -fx-font-size: 11;");
        panel.getChildren().add(title);

        javafx.collections.ObservableMap<String, Integer> tags = player.getVulnerabilityTags();
        for (String[] cls : MILITARY_CLASSES) {
            String key = cls[0], display = cls[1], color = cls[2];
            Label lbl = new Label(display + ": " + tags.getOrDefault(key, 0));
            lbl.setStyle(
                "-fx-text-fill: " + color + ";"
              + "-fx-font-size: 12;"
              + "-fx-font-weight: bold;"
            );
            tags.addListener(
                (MapChangeListener<String, Integer>) c ->
                    lbl.setText(display + ": " + tags.getOrDefault(key, 0))
            );
            panel.getChildren().add(lbl);
        }
        return panel;
    }

    private Label makeZoneLabel(String prefix, zones.Zone zone) {
        Label lbl = new Label(prefix + zone.size());
        lbl.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 11;");
        zone.getCards().addListener(
            (javafx.collections.ListChangeListener<model.Card>) c ->
                lbl.setText(prefix + zone.size())
        );
        return lbl;
    }

    // ── Center section: tab pane only ─────────────────────────────────────────

    private TabPane buildCenterSection(DeckManager manager) {
        return buildTabPane(manager);
    }

    private TabPane buildTabPane(DeckManager manager) {
        VBox shopContent = new VBox(0, new TradingRowView(manager), new Separator(), new BuildingRowView(manager));
        shopContent.setStyle("-fx-background-color: #141428;");
        Tab shopTab = new Tab("Магазин", shopContent);
        shopTab.setClosable(false);

        Tab worldTab = new Tab("Мир", buildWorldView(manager));
        worldTab.setClosable(false);

        TabPane tabPane = new TabPane(shopTab, worldTab);
        tabPane.setStyle(
            "-fx-background-color: #141428;"
          + "-fx-tab-header-background: #0d0d1a;"
        );
        return tabPane;
    }

    /** Horizontal list of NpcPanelViews for every non-human player. */
    private Node buildWorldView(DeckManager manager) {
        List<PseudoPlayer> players = manager.getTurnManager().getPlayers();

        HBox row = new HBox(0);
        row.setStyle("-fx-background-color: #141428;");

        PseudoPlayer human = manager.getHumanPlayer();
        // Recheck win when human's own vassal status changes (military conquest)
        human.addVassalListener(() -> checkAndShowVictory(manager));

        for (int i = 1; i < players.size(); i++) {
            PseudoPlayer npc = players.get(i);
            NpcPanelView npcView = new NpcPanelView(npc, human);
            // Recheck win when this NPC's vassal status changes (its lands may now count toward human)
            npc.addVassalListener(() -> checkAndShowVictory(manager));

            ContextMenu menu = new ContextMenu();
            MenuItem attackItem = new MenuItem("Атаковать");
            attackItem.setOnAction(e -> new AttackDialog(ownerStage, manager, npc).show());
            MenuItem stealItem = new MenuItem("Украсть");
            stealItem.setOnAction(e -> new TheftDialog(ownerStage, manager, npc).show());
            MenuItem giftItem = new MenuItem("Подарить...");
            giftItem.setOnAction(e -> new GiftDialog(ownerStage, manager, human, npc).show());
            menu.getItems().addAll(attackItem, stealItem, giftItem);

            npcView.setOnMouseClicked(e -> {
                attackItem.setDisable(
                    human.getPool().get(ResourceType.ATTACK) == 0
                    || !manager.canHumanAttack(npc)
                );
                stealItem.setDisable(
                    human.getPool().get(ResourceType.THEFT) == 0
                );
                giftItem.setDisable(npc.isVassal() || npc.isEliminated());
                menu.show(npcView, e.getScreenX(), e.getScreenY());
            });
            npcView.setStyle(npcView.getStyle() + "-fx-cursor: hand;");

            row.getChildren().add(npcView);
        }

        if (row.getChildren().isEmpty()) {
            Label none = new Label("Нет других игроков");
            none.setStyle(
                "-fx-text-fill: rgba(255,255,255,0.35);"
              + "-fx-font-size: 12;"
              + "-fx-padding: 20;"
            );
            row.getChildren().add(none);
        }

        ScrollPane scroll = new ScrollPane(row);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background-color: #141428; -fx-background: #141428;");
        return scroll;
    }

    // ── Play area: hands centred + piles floating in corners ─────────────────

    private VBox buildPlayArea(DeckManager manager) {
        // ── Buttons ───────────────────────────────────────────────────────────
        // Action set after HandView is created so it can call animateDiscardAll
        Button endTurnBtn = btn("Конец хода", "#1a5c4a", e -> {});
        endTurnBtn.setPrefWidth(160);

        Button landBtn = buildLandButton(manager);
        landBtn.setPrefWidth(180);

        Button expandBtn = buildExpandButton(manager);
        expandBtn.setPrefWidth(180);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        resourcePanel = buildResourcePanel(manager.getPool(), manager.getHumanPlayer());

        HBox buttons = new HBox(12, resourcePanel,
                buildVulnerabilityPanel(manager.getHumanPlayer()), spacer, landBtn, expandBtn, endTurnBtn);
        buttons.setAlignment(Pos.CENTER_LEFT);
        buttons.setPadding(new Insets(8, 20, 6, 20));
        buttons.setStyle("-fx-background-color: #0d0d1a;");

        // ── Hands (centred in the play field) ─────────────────────────────────
        LandHandView     lhv = new LandHandView(manager.getHumanPlayer());
        BuildingHandView bhv = new BuildingHandView(manager);
        HandView         hv  = new HandView(manager.getHand(), manager);

        // Register AI callback for floating text on cross-player resource changes
        manager.getTurnManager().setHumanResourceCallback((aiPlayer, delta) ->
            javafx.application.Platform.runLater(() ->
                ResourceFloater.floatAbovePanel(resourcePanel, aiPlayer.getDisplayName(), delta)
            )
        );

        // End-turn: animate hand to discard, then run the actual turn logic
        endTurnBtn.setOnAction(e -> {
            endTurnBtn.setDisable(true);
            landBtn.setDisable(true);
            expandBtn.setDisable(true);
            hv.animateDiscardAll(() -> {
                Map<ResourceType, Integer> before = GameLogger.snapshotPool(manager.getPool());
                manager.endTurn();

                // Check if human was eliminated during AI turns
                if (manager.getHumanPlayer().isEliminated()) {
                    if (onDefeat != null) onDefeat.run();
                    return;
                }

                Map<ResourceType, Integer> delta = ResourceFloater.computeDelta(before, manager.getPool());
                if (!delta.isEmpty()) {
                    ResourceFloater.floatAbovePanel(resourcePanel, null, delta);
                }
                endTurnBtn.setDisable(false);
                landBtn.setDisable(false);
                expandBtn.setDisable(false);
            });
        });

        HBox.setHgrow(lhv, Priority.ALWAYS);
        HBox.setHgrow(bhv, Priority.ALWAYS);
        HBox landAndBuildingsRow = new HBox(0, lhv, bhv);

        VBox handsBox = new VBox(0, landAndBuildingsRow, hv);
        handsBox.setAlignment(Pos.BOTTOM_CENTER);

        // ── Draw pile – bottom-left corner ────────────────────────────────────
        DrawPileView drawView = new DrawPileView(manager.getDrawPile());

        // ── Discard pile – bottom-right corner ────────────────────────────────
        DiscardPileView discardView = new DiscardPileView(manager.getDiscardPile());

        // Register animation targets + shuffle callback once scene is available
        discardView.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                CardAnimator.registerDiscardTargets(discardView, bhv.getBuildingDiscardView());
                CardAnimator.registerDrawPile(drawView);
                manager.getHumanPlayer().setOnReshuffle(CardAnimator::animateShuffle);
            }
        });

        // ── AnchorPane: hands fill the field, piles anchored to corners ───────
        AnchorPane playField = new AnchorPane(handsBox, drawView, discardView);
        playField.setStyle("-fx-background-color: #1a1a2e;");

        AnchorPane.setTopAnchor(handsBox,    0.0);
        AnchorPane.setBottomAnchor(handsBox, 0.0);
        AnchorPane.setLeftAnchor(handsBox,   0.0);
        AnchorPane.setRightAnchor(handsBox,  0.0);

        AnchorPane.setBottomAnchor(drawView, 0.0);
        AnchorPane.setLeftAnchor(drawView,   0.0);

        AnchorPane.setBottomAnchor(discardView, 0.0);
        AnchorPane.setRightAnchor(discardView,  0.0);

        VBox result = new VBox(0, buttons, playField);
        VBox.setVgrow(playField, Priority.ALWAYS);
        return result;
    }

    private Button buildLandButton(DeckManager manager) {
        Button btn = new Button(landBtnLabel(manager));
        btn.setStyle(
            "-fx-background-color: #6b2f00;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 13;"
          + "-fx-font-size: 11;"
          + "-fx-cursor: hand;"
        );
        btn.setOnMouseEntered(e -> btn.setOpacity(0.75));
        btn.setOnMouseExited(e  -> btn.setOpacity(1.0));

        Runnable refreshLand = () -> {
            btn.setText(landBtnLabel(manager));
            boolean canAfford = manager.getPool().get(ResourceType.ATTACK)
                                >= manager.getLandPurchaseCost();
            btn.setOpacity(canAfford ? 1.0 : 0.55);
        };
        // Update when ATTACK pool changes OR when land purchase cost increments
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refreshLand.run()
        );
        manager.getHumanPlayer().addLandCostListener(refreshLand);

        btn.setOnAction(e -> openLandShop(manager));
        return btn;
    }

    private Button buildExpandButton(DeckManager manager) {
        Button btn = new Button(expandBtnLabel(manager));
        btn.setStyle(
            "-fx-background-color: #2e1a5c;"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 13;"
          + "-fx-font-size: 11;"
          + "-fx-cursor: hand;"
        );
        btn.setOnMouseEntered(e -> btn.setOpacity(0.75));
        btn.setOnMouseExited(e  -> btn.setOpacity(1.0));

        Runnable refresh = () -> {
            btn.setText(expandBtnLabel(manager));
            boolean canExpand = manager.getPool().get(ResourceType.CONTROL)
                                >= manager.getExpansionCost();
            btn.setOpacity(canExpand ? 1.0 : 0.55);
            btn.setStyle(
                (canExpand
                    ? "-fx-background-color: #7B68EE;"
                    : "-fx-background-color: #2e1a5c;")
              + "-fx-text-fill: white;"
              + "-fx-background-radius: 6;"
              + "-fx-padding: 7 13;"
              + "-fx-font-size: 11;"
              + "-fx-cursor: hand;"
            );
        };
        manager.getPool().getObservable().addListener(
            (MapChangeListener<ResourceType, Integer>) c -> refresh.run()
        );
        // Also refresh when expansion cost increments (fires after the increment)
        manager.getHumanPlayer().addExpansionCostListener(refresh);

        btn.setOnAction(e -> {
            boolean canExpand = manager.getPool().get(ResourceType.CONTROL)
                                >= manager.getExpansionCost();
            if (!canExpand) return;
            new ExpandDialog(ownerStage, manager).show();
        });
        return btn;
    }

    private String expandBtnLabel(DeckManager manager) {
        return "Расширение " + manager.getPool().get(ResourceType.CONTROL)
               + " / " + manager.getExpansionCost();
    }

    private String landBtnLabel(DeckManager manager) {
        return "Новые земли (" + manager.getLandPurchaseCost() + " Атаки)";
    }

    private void openLandShop(DeckManager manager) {
        LandShopDialog dialog = new LandShopDialog(
            ownerStage,
            manager,
            boughtLand -> checkAndShowConditionMet(manager)
        );
        dialog.show();
    }

    /** Called when a land is purchased — triggers victory if win condition met. */
    private void checkAndShowConditionMet(DeckManager manager) {
        winConditionRefresher.run();
        if (manager.checkWin() && onVictory != null) {
            onVictory.run();
        }
    }

    /** Called when vassal status changes — triggers victory if win condition met. */
    private void checkAndShowVictory(DeckManager manager) {
        winConditionRefresher.run();
        if (manager.checkWin() && onVictory != null) {
            onVictory.run();
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String hpText(PseudoPlayer p) {
        return "\u2665 " + p.getHitPoints() + " / " + p.getMaxHitPoints();
    }

    private Button btn(String text, String color,
                       javafx.event.EventHandler<javafx.event.ActionEvent> handler) {
        Button b = new Button(text);
        b.setStyle(
            "-fx-background-color: " + color + ";"
          + "-fx-text-fill: white;"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 7 13;"
          + "-fx-font-size: 11;"
          + "-fx-cursor: hand;"
        );
        b.setOnMouseEntered(e -> b.setOpacity(0.75));
        b.setOnMouseExited(e  -> b.setOpacity(1.0));
        b.setOnAction(handler);
        return b;
    }

}

