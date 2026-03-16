package core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.Card;
import model.CardRef;
import model.CardTemplate;
import model.PseudoPlayerTemplate;
import model.ResourceType;
import model.WinScenario;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Loads cards from JSON files.
 *
 * <p>Typical usage with a separate library and deck-list files:
 * <pre>
 *   Map&lt;String, CardTemplate&gt; lib = CardLoader.loadLibrary("resources/cards.json");
 *   List&lt;Card&gt; deck = CardLoader.loadFromRefs("resources/base_deck.json", lib);
 *   List&lt;Card&gt; shop = CardLoader.loadFromRefs("resources/base_shop.json", lib);
 * </pre>
 *
 * <p>Legacy single-file format (card definitions with inline count) is still
 * supported via {@link #loadDeck(String)}.
 */
public class CardLoader {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // ── Resource type loading ────────────────────────────────────────────────

    /**
     * Load resource type display properties from a JSON file (e.g. resource_types.json).
     * Must be called before any ResourceType display methods are used.
     */
    public static void loadResourceTypes(String path) throws IOException {
        ResourceType.loadFromJson(path);
    }

    // ── Library + reference loading (preferred) ───────────────────────────────

    /**
     * Load the card library from a definitions file.
     * Returns an ordered map from card id → template.
     * The JSON file must be an array of full card-definition objects.
     */
    public static Map<String, CardTemplate> loadLibrary(String path) throws IOException {
        List<CardTemplate> list = MAPPER.readValue(
            new File(path),
            new TypeReference<List<CardTemplate>>() {}
        );
        Map<String, CardTemplate> map = new LinkedHashMap<>();
        for (CardTemplate t : list) {
            map.put(t.id, t);
        }
        return map;
    }

    /**
     * Expand a deck-reference file into Card instances using the given library.
     *
     * The reference file format is: {@code [{"id": "kholop", "count": 2}, ...]}
     *
     * @throws IllegalArgumentException if a referenced id is absent from the library
     */
    public static List<Card> loadFromRefs(String refsPath,
                                          Map<String, CardTemplate> library)
            throws IOException {
        List<CardRef> refs = MAPPER.readValue(
            new File(refsPath),
            new TypeReference<List<CardRef>>() {}
        );
        return loadFromRefs(refs, library);
    }

    /**
     * Expand an already-parsed list of {@link CardRef}s into Card instances.
     * Used internally and by {@link #addPlayerById} in DeckManager.
     *
     * @throws IllegalArgumentException if a referenced id is absent from the library
     */
    public static List<Card> loadFromRefs(List<CardRef> refs,
                                          Map<String, CardTemplate> library) {
        List<Card> deck = new ArrayList<>();
        for (CardRef ref : refs) {
            CardTemplate template = library.get(ref.id);
            if (template == null) {
                throw new IllegalArgumentException(
                    "Unknown card id \"" + ref.id + "\". Available ids: " + library.keySet());
            }
            int copies = Math.max(1, ref.count);
            for (int i = 0; i < copies; i++) {
                deck.add(template.toCard(i));
            }
        }
        return deck;
    }

    // ── Pseudo-player template loading ────────────────────────────────────────

    /**
     * Load pseudo-player templates from a definitions file (e.g. pseudoplayers.json).
     * Returns an ordered map from player id → template.
     */
    public static Map<String, PseudoPlayerTemplate> loadPseudoPlayers(String path)
            throws IOException {
        List<PseudoPlayerTemplate> list = MAPPER.readValue(
            new File(path),
            new TypeReference<List<PseudoPlayerTemplate>>() {}
        );
        Map<String, PseudoPlayerTemplate> map = new LinkedHashMap<>();
        for (PseudoPlayerTemplate t : list) {
            map.put(t.id, t);
        }
        return map;
    }

    // ── Land template loading ─────────────────────────────────────────────────

    /**
     * Load land card templates from a definitions file (e.g. lands.json).
     * Returns a list of templates that can be used to create Card instances on demand.
     */
    public static List<CardTemplate> loadLandTemplates(String path) throws IOException {
        return MAPPER.readValue(
            new File(path),
            new TypeReference<List<CardTemplate>>() {}
        );
    }

    // ── Win scenario loading ──────────────────────────────────────────────

    /**
     * Load a {@link WinScenario} from a JSON file (e.g. win_scenario.json).
     */
    public static WinScenario loadWinScenario(String path) throws IOException {
        return MAPPER.readValue(new File(path), WinScenario.class);
    }

    // ── Legacy single-file loading ────────────────────────────────────────────

    /**
     * Load a deck from a single file that contains full card definitions
     * with an inline {@code count} field.
     * Kept for backward compatibility.
     */
    public static List<Card> loadDeck(String path) throws IOException {
        List<CardTemplate> templates = MAPPER.readValue(
            new File(path),
            new TypeReference<List<CardTemplate>>() {}
        );
        List<Card> deck = new ArrayList<>();
        for (CardTemplate t : templates) {
            int copies = Math.max(1, t.count);
            for (int i = 0; i < copies; i++) {
                deck.add(t.toCard(i));
            }
        }
        return deck;
    }
}
