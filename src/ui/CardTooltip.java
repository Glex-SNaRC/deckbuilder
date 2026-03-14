package ui;

import core.PseudoPlayer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import model.Card;
import model.Cost;
import model.ResourceType;
import model.effect.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Static tooltip and overlay utility for card previews and pile browsing.
 * Renders on the glass pane so it always appears above all other content.
 */
public class CardTooltip {

    private static final double TT_W = 240;
    private static final double TT_H = 320;

    private static Pane glassPane;
    private static PseudoPlayer humanPlayer;

    // Tooltip node (recycled)
    private static VBox tooltipBox;
    // Pile browser overlay
    private static StackPane browserOverlay;

    // ── Externalized tooltip data (loaded from JSON) ──
    private static final Map<String, String> resourceDescriptions = new LinkedHashMap<>();
    private static final Map<String, MechanicInfo> mechanicInfos  = new LinkedHashMap<>();

    private record MechanicInfo(String title, String color, String description) {}

    static {
        loadResourceDescriptions();
        loadMechanicInfos();
    }

    private static void loadResourceDescriptions() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(new File("resources/tooltip_resources.json"));
            root.fields().forEachRemaining(e -> resourceDescriptions.put(e.getKey(), e.getValue().asText()));
        } catch (IOException e) {
            System.err.println("tooltip_resources.json not loaded: " + e.getMessage());
        }
    }

    private static void loadMechanicInfos() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode arr = mapper.readTree(new File("resources/tooltip_mechanics.json"));
            for (JsonNode node : arr) {
                String effectType = node.get("effectType").asText();
                mechanicInfos.put(effectType, new MechanicInfo(
                    node.get("title").asText(),
                    node.get("color").asText(),
                    node.get("description").asText()
                ));
            }
        } catch (IOException e) {
            System.err.println("tooltip_mechanics.json not loaded: " + e.getMessage());
        }
    }

    // Resource name regex for coloring (Russian declension forms)
    private static final Map<Pattern, ResourceType> RESOURCE_PATTERNS = new LinkedHashMap<>();
    static {
        RESOURCE_PATTERNS.put(Pattern.compile("Еда|Еды|Еду|Едой|Еде"), ResourceType.FOOD);
        RESOURCE_PATTERNS.put(Pattern.compile("Золото|Золота|Золоту|Золотом|Золоте"), ResourceType.GOLD);
        RESOURCE_PATTERNS.put(Pattern.compile("Атака|Атаки|Атаку|Атакой|Атаке"), ResourceType.ATTACK);
        RESOURCE_PATTERNS.put(Pattern.compile("Труд|Труда|Труду|Трудом|Труде"), ResourceType.LABOR);
        RESOURCE_PATTERNS.put(Pattern.compile("Кража|Кражи|Кражу|Кражей|Краже"), ResourceType.THEFT);
        RESOURCE_PATTERNS.put(Pattern.compile("Контроль|Контроля|Контролю|Контролем|Контроле"), ResourceType.CONTROL);
        RESOURCE_PATTERNS.put(Pattern.compile("Защита|Защиты|Защиту|Защитой|Защите"), ResourceType.DEFENSE);
    }

    // Combined regex for splitting
    private static final Pattern COMBINED_PATTERN;
    static {
        StringBuilder sb = new StringBuilder("(");
        boolean first = true;
        for (Pattern p : RESOURCE_PATTERNS.keySet()) {
            if (!first) sb.append("|");
            sb.append(p.pattern());
            first = false;
        }
        sb.append(")");
        COMBINED_PATTERN = Pattern.compile(sb.toString());
    }

    // ── Initialization ──────────────────────────────────────────────────────

    public static void init(Pane glass, PseudoPlayer human) {
        glassPane = glass;
        humanPlayer = human;

        tooltipBox = new VBox(4);
        tooltipBox.setVisible(false);
        tooltipBox.setMouseTransparent(true);
        tooltipBox.setStyle(
            "-fx-background-color: #1a1a2e;"
          + "-fx-background-radius: 10;"
          + "-fx-border-color: rgba(255,255,255,0.25);"
          + "-fx-border-radius: 10;"
          + "-fx-border-width: 1.5;"
          + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.7), 16, 0, 0, 4);"
        );
        tooltipBox.setPadding(new Insets(0));
        tooltipBox.setMaxWidth(TT_W + 20);

        glassPane.getChildren().add(tooltipBox);
    }

    // ── Tooltip Show / Move / Hide ──────────────────────────────────────────

    public static void showTooltip(Card card, double sceneX, double sceneY) {
        if (glassPane == null || card == null || tooltipBox == null) return;
        if (browserOverlay != null && browserOverlay.isVisible()) {
            // inside pile browser — still show tooltip but ensure it's on top
        }

        rebuildTooltipContent(card);
        tooltipBox.setVisible(true);
        tooltipBox.toFront();
        positionTooltip(sceneX, sceneY);
    }

    public static void moveTooltip(double sceneX, double sceneY) {
        if (tooltipBox != null && tooltipBox.isVisible()) {
            positionTooltip(sceneX, sceneY);
        }
    }

    public static void hideTooltip() {
        if (tooltipBox != null) {
            tooltipBox.setVisible(false);
        }
    }

    private static void positionTooltip(double sceneX, double sceneY) {
        double offsetX = 20;
        double offsetY = 20;

        double sceneW = glassPane.getScene() != null ? glassPane.getScene().getWidth() : 1120;
        double sceneH = glassPane.getScene() != null ? glassPane.getScene().getHeight() : 760;

        // Measure actual tooltip height after rebuild
        tooltipBox.applyCss();
        tooltipBox.layout();
        double ttW = tooltipBox.prefWidth(-1);
        double ttH = tooltipBox.prefHeight(ttW);
        if (ttW <= 0) ttW = TT_W + 20;
        if (ttH <= 0) ttH = TT_H;

        double x = sceneX + offsetX;
        double y = sceneY + offsetY;

        if (x + ttW > sceneW) x = sceneX - ttW - 10;
        if (y + ttH > sceneH) y = sceneY - ttH - 10;
        if (x < 0) x = 4;
        if (y < 0) y = 4;

        tooltipBox.setLayoutX(x);
        tooltipBox.setLayoutY(y);
    }

    // ── Tooltip Content Builder ─────────────────────────────────────────────

    private static void rebuildTooltipContent(Card card) {
        tooltipBox.getChildren().clear();

        // Card background wrapper
        VBox inner = new VBox(5);
        inner.setPadding(new Insets(10));

        String bg = (card.getColor() != null && !card.getColor().isEmpty())
                ? card.getColor() : "#16213e";
        inner.setStyle(
            "-fx-background-color: " + bg + ";"
          + "-fx-background-radius: 10;"
        );

        // ── Name row ──
        Label nameLabel = new Label(card.getName());
        nameLabel.setStyle(
            "-fx-text-fill: white;"
          + "-fx-font-weight: bold;"
          + "-fx-font-size: 16;"
          + "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 4 8 4 8;"
        );
        nameLabel.setWrapText(true);
        nameLabel.setMaxWidth(TT_W - 20);

        // ── Cost row ──
        HBox costRow = new HBox(8);
        costRow.setAlignment(Pos.CENTER_LEFT);
        costRow.getChildren().addAll(
            tooltipCostBadge(card.getBuyCost(), "#7a5a0a", "Купить"),
            tooltipCostBadge(card.getPlayCost(), "#0a5a5a", "Сыграть")
        );

        // ── Type label ──
        Label typeLabel = new Label(typeDisplayName(card.getType()));
        typeLabel.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.7);"
          + "-fx-font-size: 11;"
          + "-fx-font-style: italic;"
        );

        // ── Image area ──
        StackPane imageArea = new StackPane();
        imageArea.setPrefHeight(100);
        imageArea.setMaxHeight(100);
        imageArea.setStyle(
            "-fx-background-color: rgba(0,0,0,0.25);"
          + "-fx-background-radius: 6;"
          + "-fx-border-color: rgba(255,255,255,0.12);"
          + "-fx-border-radius: 6;"
          + "-fx-border-width: 1;"
        );
        if (card.getImagePath() != null && !card.getImagePath().isBlank()) {
            try {
                File imgFile = new File(card.getImagePath());
                String uri = imgFile.exists() ? imgFile.toURI().toString() : card.getImagePath();
                ImageView imgView = new ImageView(new Image(uri, true));
                imgView.setPreserveRatio(true);
                imgView.setFitWidth(TT_W - 30);
                imgView.setFitHeight(90);
                imageArea.getChildren().add(imgView);
            } catch (Exception ignored) { }
        }

        // ── Description with colored resources ──
        TextFlow descFlow = buildColoredDescription(card.getDescription(), TT_W - 24, 13);
        descFlow.setStyle(
            "-fx-background-color: rgba(0,0,0,0.35);"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 6;"
        );
        descFlow.setMaxWidth(TT_W - 20);

        inner.getChildren().addAll(nameLabel, costRow, typeLabel, imageArea, descFlow);

        // ── Mechanic explanation blocks ──
        VBox mechanicBlocks = buildMechanicBlocks(card);
        if (mechanicBlocks != null) {
            inner.getChildren().add(mechanicBlocks);
        }

        // ── Resource info blocks ──
        Set<ResourceType> mentionedResources = collectResourceTypes(card);
        if (!mentionedResources.isEmpty()) {
            VBox resInfo = buildResourceInfoBlocks(mentionedResources);
            inner.getChildren().add(resInfo);
        }

        // ── Land threshold table (Feature 4) ──
        if ("Land".equals(card.getType())) {
            VBox thresholdTable = buildThresholdTable(card);
            if (thresholdTable != null) {
                inner.getChildren().add(thresholdTable);
            }
        }

        // ── Land buy cost (for buildings) ──
        if (card.getLandBuyCost() != null && !card.getLandBuyCost().isEmpty()) {
            Label landCostLabel = new Label("Земли: " + formatLandCost(card.getLandBuyCost()));
            landCostLabel.setStyle(
                "-fx-text-fill: #8fbc8f;"
              + "-fx-font-size: 11;"
              + "-fx-background-color: rgba(0,60,0,0.25);"
              + "-fx-background-radius: 4;"
              + "-fx-padding: 3 6;"
            );
            landCostLabel.setWrapText(true);
            landCostLabel.setMaxWidth(TT_W - 20);
            inner.getChildren().add(landCostLabel);
        }

        tooltipBox.getChildren().add(inner);
    }

    // ── Resource-Colored Text (Feature 3) ───────────────────────────────────

    public static TextFlow buildColoredDescription(String description, double maxWidth, double fontSize) {
        TextFlow flow = new TextFlow();
        flow.setMaxWidth(maxWidth);
        flow.setPrefWidth(maxWidth);

        if (description == null || description.isEmpty()) {
            return flow;
        }

        Matcher matcher = COMBINED_PATTERN.matcher(description);
        int lastEnd = 0;

        while (matcher.find()) {
            // Text before the match
            if (matcher.start() > lastEnd) {
                Text plain = new Text(description.substring(lastEnd, matcher.start()));
                plain.setStyle("-fx-fill: rgba(255,255,255,0.9); -fx-font-size: " + fontSize + ";");
                flow.getChildren().add(plain);
            }

            // Colored resource name
            String matched = matcher.group();
            ResourceType rt = resolveResourceType(matched);
            Text colored = new Text(matched);
            String color = rt != null ? rt.getColor() : "#ffffff";
            colored.setStyle(
                "-fx-fill: " + color + ";"
              + "-fx-font-size: " + fontSize + ";"
              + "-fx-font-weight: bold;"
            );
            flow.getChildren().add(colored);
            lastEnd = matcher.end();
        }

        // Remaining text
        if (lastEnd < description.length()) {
            Text tail = new Text(description.substring(lastEnd));
            tail.setStyle("-fx-fill: rgba(255,255,255,0.9); -fx-font-size: " + fontSize + ";");
            flow.getChildren().add(tail);
        }

        return flow;
    }

    private static ResourceType resolveResourceType(String word) {
        for (Map.Entry<Pattern, ResourceType> entry : RESOURCE_PATTERNS.entrySet()) {
            if (entry.getKey().matcher(word).matches()) {
                return entry.getValue();
            }
        }
        return null;
    }

    // ── Resource Info Blocks ────────────────────────────────────────────────

    private static Set<ResourceType> collectResourceTypes(Card card) {
        Set<ResourceType> types = new LinkedHashSet<>();
        for (CardEffect effect : card.getEffects()) {
            String desc = effect.describe();
            Matcher m = COMBINED_PATTERN.matcher(desc);
            while (m.find()) {
                ResourceType rt = resolveResourceType(m.group());
                if (rt != null) types.add(rt);
            }
        }
        // Also check cost resources
        for (ResourceType rt : card.getBuyCost().getAmounts().keySet()) types.add(rt);
        for (ResourceType rt : card.getPlayCost().getAmounts().keySet()) types.add(rt);
        return types;
    }

    private static VBox buildResourceInfoBlocks(Set<ResourceType> resources) {
        VBox box = new VBox(3);
        box.setStyle(
            "-fx-background-color: rgba(0,0,0,0.25);"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 5;"
        );

        Label header = new Label("Ресурсы:");
        header.setStyle("-fx-text-fill: rgba(255,255,255,0.6); -fx-font-size: 10;");
        box.getChildren().add(header);

        for (ResourceType rt : resources) {
            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);

            Circle dot = new Circle(4);
            dot.setStyle("-fx-fill: " + rt.getColor() + ";");

            Label name = new Label(rt.getDisplayName());
            name.setStyle(
                "-fx-text-fill: " + rt.getColor() + ";"
              + "-fx-font-size: 11;"
              + "-fx-font-weight: bold;"
            );

            Label info = new Label(getResourceDescription(rt));
            info.setStyle("-fx-text-fill: rgba(255,255,255,0.55); -fx-font-size: 10;");

            row.getChildren().addAll(dot, name, info);
            box.getChildren().add(row);
        }

        return box;
    }

    private static String getResourceDescription(ResourceType rt) {
        return resourceDescriptions.getOrDefault(rt.name(), "");
    }

    // ── Mechanic Explanation Blocks ─────────────────────────────────────────

    /** Map effect class → effectType key used in tooltip_mechanics.json */
    private static final Map<Class<? extends CardEffect>, String> EFFECT_TYPE_KEYS = new LinkedHashMap<>();
    static {
        EFFECT_TYPE_KEYS.put(UnreliableEffect.class,     "UNRELIABLE");
        EFFECT_TYPE_KEYS.put(ClassSynergyEffect.class,   "CLASS_SYNERGY");
        EFFECT_TYPE_KEYS.put(TribalSynergyEffect.class,  "TRIBAL_SYNERGY");
        EFFECT_TYPE_KEYS.put(ConvertEffect.class,        "CONVERT");
        EFFECT_TYPE_KEYS.put(LandSynergyEffect.class,    "LAND_SYNERGY");
    }

    private static VBox buildMechanicBlocks(Card card) {
        // Collect unique mechanic keys present on this card (preserving order)
        Set<String> seenKeys = new LinkedHashSet<>();
        for (CardEffect effect : card.getEffects()) {
            for (var entry : EFFECT_TYPE_KEYS.entrySet()) {
                if (entry.getKey().isInstance(effect)) {
                    seenKeys.add(entry.getValue());
                    break;
                }
            }
        }
        if (seenKeys.isEmpty()) return null;

        VBox container = new VBox(4);

        for (String key : seenKeys) {
            MechanicInfo info = mechanicInfos.get(key);
            if (info == null) continue;

            VBox block = new VBox(2);
            block.setStyle(
                "-fx-background-color: rgba(0,0,0,0.30);"
              + "-fx-background-radius: 6;"
              + "-fx-padding: 5 7;"
              + "-fx-border-color: " + info.color() + "33;"
              + "-fx-border-radius: 6;"
              + "-fx-border-width: 0 0 0 2;"
            );

            Label titleLabel = new Label(info.title());
            titleLabel.setStyle(
                "-fx-text-fill: " + info.color() + ";"
              + "-fx-font-size: 11;"
              + "-fx-font-weight: bold;"
            );

            Label descLabel = new Label(info.description());
            descLabel.setWrapText(true);
            descLabel.setMaxWidth(TT_W - 34);
            descLabel.setStyle(
                "-fx-text-fill: rgba(255,255,255,0.6);"
              + "-fx-font-size: 10;"
            );

            block.getChildren().addAll(titleLabel, descLabel);
            container.getChildren().add(block);
        }

        return container.getChildren().isEmpty() ? null : container;
    }

    // ── Land Threshold Table (Feature 4) ────────────────────────────────────

    private static VBox buildThresholdTable(Card card) {
        List<ThresholdEffect> thresholds = new ArrayList<>();
        for (CardEffect effect : card.getEffects()) {
            if (effect instanceof ThresholdEffect te) {
                thresholds.add(te);
            }
        }
        if (thresholds.isEmpty()) return null;

        // Count current lands of this type
        int currentCount = countLandsOfType(card);

        VBox table = new VBox(2);
        table.setStyle(
            "-fx-background-color: rgba(0,0,0,0.30);"
          + "-fx-background-radius: 6;"
          + "-fx-padding: 6;"
        );

        Label header = new Label("Пороговые эффекты:");
        header.setStyle("-fx-text-fill: rgba(255,255,255,0.65); -fx-font-size: 10;");
        table.getChildren().add(header);

        for (ThresholdEffect te : thresholds) {
            boolean active = currentCount >= te.getThreshold();

            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(2, 6, 2, 6));

            if (active) {
                row.setStyle(
                    "-fx-background-color: rgba(0,100,0,0.3);"
                  + "-fx-background-radius: 4;"
                );
            }

            // Threshold number
            Label threshLabel = new Label(te.getThreshold() + "+");
            threshLabel.setMinWidth(28);
            threshLabel.setStyle(
                "-fx-text-fill: " + (active ? "#ffffff" : "rgba(255,255,255,0.4)") + ";"
              + "-fx-font-size: 12;"
              + "-fx-font-weight: bold;"
            );

            // Resource colored
            Label resLabel = new Label("+" + te.getAmount() + " " + te.getResource().getDisplayName());
            resLabel.setStyle(
                "-fx-text-fill: " + te.getResource().getColor() + ";"
              + "-fx-font-size: 12;"
              + "-fx-font-weight: " + (active ? "bold" : "normal") + ";"
              + (active ? "" : "-fx-opacity: 0.5;")
            );

            // Active indicator
            if (active) {
                Label check = new Label("●");
                check.setStyle("-fx-text-fill: #4CAF50; -fx-font-size: 10;");
                row.getChildren().addAll(threshLabel, resLabel, check);
            } else {
                row.getChildren().addAll(threshLabel, resLabel);
            }

            table.getChildren().add(row);
        }

        // Current count info
        Label countInfo = new Label("Сейчас: " + currentCount + " шт.");
        countInfo.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.5);"
          + "-fx-font-size: 10;"
          + "-fx-padding: 3 0 0 0;"
        );
        table.getChildren().add(countInfo);

        return table;
    }

    private static int countLandsOfType(Card landCard) {
        if (humanPlayer == null) return 0;

        // Extract base type from card id (e.g. "Plain_0" -> "Plain")
        String baseType = landCard.getId();
        int underscoreIdx = baseType.lastIndexOf('_');
        if (underscoreIdx > 0) {
            baseType = baseType.substring(0, underscoreIdx);
        }

        int count = 0;
        for (Card c : humanPlayer.getLandHand().getCards()) {
            String cBase = c.getId();
            int idx = cBase.lastIndexOf('_');
            if (idx > 0) cBase = cBase.substring(0, idx);
            if (cBase.equals(baseType)) count++;
        }
        return count;
    }

    // ── Pile Browser Overlay (Feature 2) ─────────────────────────────────────

    public static void showPileBrowser(List<Card> cards, String title) {
        if (glassPane == null) return;

        // Close any existing overlay
        closePileBrowser();

        browserOverlay = new StackPane();
        browserOverlay.setStyle("-fx-background-color: rgba(0,0,0,0.75);");

        VBox content = new VBox(12);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(24));
        content.setMaxWidth(800);

        // Title
        Label titleLabel = new Label(title + " (" + cards.size() + ")");
        titleLabel.setStyle(
            "-fx-text-fill: #ffd700;"
          + "-fx-font-size: 20;"
          + "-fx-font-weight: bold;"
        );

        // Cards grid
        FlowPane grid = new FlowPane(12, 12);
        grid.setAlignment(Pos.CENTER);
        grid.setPadding(new Insets(12));

        for (Card card : cards) {
            CardView cv = new CardView(card);
            cv.showFront();
            grid.getChildren().add(cv);
        }

        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.setStyle(
            "-fx-background: transparent;"
          + "-fx-background-color: transparent;"
          + "-fx-border-color: transparent;"
        );
        scroll.setPrefHeight(500);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        // Back button
        Button backBtn = new Button("Назад");
        backBtn.setStyle(
            "-fx-background-color: #2a2a4a;"
          + "-fx-text-fill: white;"
          + "-fx-font-size: 14;"
          + "-fx-padding: 8 24;"
          + "-fx-background-radius: 6;"
          + "-fx-border-color: rgba(255,255,255,0.2);"
          + "-fx-border-radius: 6;"
          + "-fx-cursor: hand;"
        );
        backBtn.setOnMouseEntered(e -> backBtn.setStyle(
            "-fx-background-color: #3a3a5a;"
          + "-fx-text-fill: white;"
          + "-fx-font-size: 14;"
          + "-fx-padding: 8 24;"
          + "-fx-background-radius: 6;"
          + "-fx-border-color: rgba(255,255,255,0.35);"
          + "-fx-border-radius: 6;"
          + "-fx-cursor: hand;"
        ));
        backBtn.setOnMouseExited(e -> backBtn.setStyle(
            "-fx-background-color: #2a2a4a;"
          + "-fx-text-fill: white;"
          + "-fx-font-size: 14;"
          + "-fx-padding: 8 24;"
          + "-fx-background-radius: 6;"
          + "-fx-border-color: rgba(255,255,255,0.2);"
          + "-fx-border-radius: 6;"
          + "-fx-cursor: hand;"
        ));
        backBtn.setOnAction(e -> closePileBrowser());

        content.getChildren().addAll(titleLabel, scroll, backBtn);
        browserOverlay.getChildren().add(content);

        // Close on click outside content
        browserOverlay.setOnMouseClicked(e -> {
            if (e.getTarget() == browserOverlay) closePileBrowser();
        });

        glassPane.getChildren().add(browserOverlay);
        // Bring tooltip above overlay
        tooltipBox.toFront();

        // Enable mouse on glass pane for scroll + button clicks
        glassPane.setMouseTransparent(false);

        // Bind overlay to fill the glass pane
        browserOverlay.prefWidthProperty().bind(glassPane.widthProperty());
        browserOverlay.prefHeightProperty().bind(glassPane.heightProperty());
    }

    public static void closePileBrowser() {
        hideTooltip();
        if (browserOverlay != null) {
            browserOverlay.prefWidthProperty().unbind();
            browserOverlay.prefHeightProperty().unbind();
            glassPane.getChildren().remove(browserOverlay);
            browserOverlay = null;
        }
        if (glassPane != null) {
            glassPane.setMouseTransparent(true);
        }
    }

    public static boolean isBrowserOpen() {
        return browserOverlay != null && browserOverlay.isVisible();
    }

    // ── Tooltip Cost Badge ──────────────────────────────────────────────────

    private static StackPane tooltipCostBadge(Cost cost, String borderColor, String label) {
        StackPane badge = new StackPane();
        badge.setMinSize(36, 36);
        badge.setMaxSize(36, 36);

        Rectangle bgRect = new Rectangle(36, 36);
        bgRect.setArcWidth(8);
        bgRect.setArcHeight(8);
        bgRect.setStyle(
            "-fx-fill: #0d0d1a;"
          + "-fx-stroke: " + borderColor + ";"
          + "-fx-stroke-width: 1.5;"
        );

        VBox contentBox = new VBox(0);
        contentBox.setAlignment(Pos.CENTER);

        if (cost.isEmpty()) {
            Label dash = new Label("—");
            dash.setStyle("-fx-text-fill: rgba(255,255,255,0.4); -fx-font-size: 11;");
            contentBox.getChildren().add(dash);
        } else {
            for (Map.Entry<ResourceType, Integer> entry : cost.getAmounts().entrySet()) {
                ResourceType rt = entry.getKey();
                int amount = entry.getValue();

                Label amountLbl = new Label(String.valueOf(amount));
                amountLbl.setStyle(
                    "-fx-text-fill: " + rt.getColor() + ";"
                  + "-fx-font-weight: bold;"
                  + "-fx-font-size: 13;"
                );
                Label resLbl = new Label(rt.getDisplayName().substring(0, 1));
                resLbl.setStyle(
                    "-fx-text-fill: " + rt.getColor() + ";"
                  + "-fx-font-size: 9;"
                );
                contentBox.getChildren().addAll(amountLbl, resLbl);
            }
        }

        // Small label below badge
        Label roleLbl = new Label(label);
        roleLbl.setStyle(
            "-fx-text-fill: rgba(255,255,255,0.45);"
          + "-fx-font-size: 8;"
        );
        StackPane.setAlignment(roleLbl, Pos.BOTTOM_CENTER);
        roleLbl.setTranslateY(10);

        badge.getChildren().addAll(bgRect, contentBox, roleLbl);
        return badge;
    }

    // ── Type display name ────────────────────────────────────────────────────

    private static String typeDisplayName(String type) {
        return switch (type) {
            case "Unit"     -> "Персонаж";
            case "Land"     -> "Земля";
            case "Building" -> "Постройка";
            default         -> type;
        };
    }

    // ── Land Cost Formatter ─────────────────────────────────────────────────

    private static String formatLandCost(Map<String, Integer> landCost) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : landCost.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            String type = e.getKey();
            if ("any".equals(type)) type = "любые";
            sb.append(e.getValue()).append(" ").append(type);
        }
        return sb.toString();
    }
}
