package ui;

import core.CardLoader;
import core.DeckManager;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import model.Card;
import model.CardTemplate;
import model.PseudoPlayerTemplate;

import java.util.List;
import java.util.Map;

/**
 * JavaFX application entry point.
 *
 * JSON files loaded at startup:
 * <ol>
 *   <li>{@code cards.json}          — card library (pure definitions, no counts)
 *   <li>{@code pseudoplayers.json}  — pseudo-player templates (human + NPCs)
 *   <li>{@code base.shop}           — shop supply [{id, count}]
 *   <li>{@code lands.json}          — land card templates
 * </ol>
 * The human player's deck, hand size, and costs are all read from the
 * {@code "BasicDeck"} template in pseudoplayers.json.
 * Each path can be overridden via a same-named system property.
 */
public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        // 1. Load card library
        String libraryPath = System.getProperty("cards.json", "resources/cards.json");
        Map<String, CardTemplate> library = CardLoader.loadLibrary(libraryPath);

        // 2. Load pseudo-player templates
        String ppPath = System.getProperty("pseudoplayers.json", "resources/pseudoplayers.json");
        Map<String, PseudoPlayerTemplate> ppTemplates = CardLoader.loadPseudoPlayers(ppPath);

        // 3. Create DeckManager — human player is built entirely from the "BasicDeck" template
        DeckManager manager = new DeckManager(ppTemplates, library, "BasicDeck");
        manager.getHumanPlayer().initHitPoints(20);

        // 4. Load and setup shop
        String shopPath = System.getProperty("base.shop", "resources/base_shop.json");
        List<Card> shopCards = CardLoader.loadFromRefs(shopPath, library);
        manager.setupShop(shopCards);

        // 5. Load land templates
        String landsPath = System.getProperty("lands.json", "resources/lands.json");
        manager.setupLands(CardLoader.loadLandTemplates(landsPath));

        // 5b. Load buildings
        String buildingsLibPath = System.getProperty("buildings.json", "resources/buildings.json");
        Map<String, CardTemplate> buildingLibrary = CardLoader.loadLibrary(buildingsLibPath);
        String buildingsShopPath = System.getProperty("base_buildings.json", "resources/base_buildings.json");
        List<Card> buildingShopCards = CardLoader.loadFromRefs(buildingsShopPath, buildingLibrary);
        manager.setupBuildings(buildingShopCards);

        // 5c. Setup starting buildings from human player template
        model.PseudoPlayerTemplate humanTmpl = ppTemplates.get("BasicDeck");
        if (humanTmpl.startBuildingRefs != null && !humanTmpl.startBuildingRefs.isEmpty()) {
            List<Card> startBuildings = CardLoader.loadFromRefs(humanTmpl.startBuildingRefs, buildingLibrary);
            manager.getHumanPlayer().setupBuildings(startBuildings);
        }

        // 6. Load win scenario
        String scenarioPath = System.getProperty("win_scenario.json", "resources/win_scenario.json");
        try {
            manager.setWinScenario(CardLoader.loadWinScenario(scenarioPath));
        } catch (Exception e) {
            System.err.println("Win scenario not loaded, using default: " + e.getMessage());
        }

        // 7. Load name predictor (pre-built dictionary)
        try {
            manager.setNamePredictor(util.WordPredictor.loadFromJson("resources/name_predictor.json"));
        } catch (Exception e) {
            System.err.println("Name predictor not loaded: " + e.getMessage());
        }

        // 8. Add NPCs
        manager.addPlayerById("Village");
        manager.addPlayerById("Village");
        manager.addPlayerById("Village");
        manager.addPlayerById("Town");
        manager.addPlayerById("Town");
        manager.addPlayerById("Gang");
        manager.addPlayerById("SmallTribe");

        // Build scene
        BoardView board = new BoardView(manager);
        Scene scene = new Scene(board, 1120, 760);

        stage.setTitle("Deckbuilder Engine");
        stage.setScene(scene);
        stage.setMinWidth(960);
        stage.setMinHeight(660);
        stage.setMaximized(true);
        stage.show();
        board.setOwnerStage(stage);

        // Draw opening hand according to player's hand size
        manager.drawCards(manager.getHumanPlayer().getHandSize());
        manager.getHumanPlayer().drawBuildings();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
