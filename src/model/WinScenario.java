package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import core.PseudoPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Top-level win scenario loaded from win_scenario.json.
 * Contains a list of {@link WinCondition}s and a mode (ANY / ALL).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class WinScenario {

    public String           name        = "";
    public String           description = "";
    /** {@code "ANY"} — victory if at least one condition is met; {@code "ALL"} — all must be met. */
    public String           mode        = "ANY";
    public List<WinCondition> conditions = new ArrayList<>();

    /**
     * Evaluate the scenario for the given human player and full player list.
     * Returns {@code false} (no win) if the conditions list is empty.
     */
    public boolean evaluate(PseudoPlayer human, List<PseudoPlayer> allPlayers) {
        if (conditions.isEmpty()) return false;
        boolean anyMode = !"ALL".equalsIgnoreCase(mode);
        for (WinCondition c : conditions) {
            boolean met = c.evaluate(human, allPlayers);
            if (anyMode  &&  met) return true;
            if (!anyMode && !met) return false;
        }
        return !anyMode; // ANY: none matched → false; ALL: all matched → true
    }

    /** Returns the first condition that caused victory, or {@code null} if none met. */
    public WinCondition getMatchedCondition(PseudoPlayer human, List<PseudoPlayer> allPlayers) {
        if (conditions.isEmpty()) return null;
        boolean anyMode = !"ALL".equalsIgnoreCase(mode);
        if (anyMode) {
            for (WinCondition c : conditions)
                if (c.evaluate(human, allPlayers)) return c;
            return null;
        } else {
            for (WinCondition c : conditions)
                if (!c.evaluate(human, allPlayers)) return null;
            return conditions.get(0);
        }
    }
}
