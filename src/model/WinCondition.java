package model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import core.PseudoPlayer;

import java.util.List;

/**
 * A single win condition that can be evaluated against the current game state.
 * Deserialised from the {@code conditions} array in win_scenario.json.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class WinCondition {

    public String type        = "";
    public int    threshold   = 0;
    public String description = "";

    /**
     * Evaluate this condition for the given human player and full player list.
     *
     * <p>Supported types:
     * <ul>
     *   <li>{@code TOTAL_LANDS}   — human's total land count (own + vassals) &ge; threshold
     *   <li>{@code OWN_LANDS}     — human's own land count &ge; threshold
     *   <li>{@code VASSALS}       — human's vassal count &ge; threshold
     *   <li>{@code ELIMINATE_ALL} — every non-human player is eliminated or a human vassal
     * </ul>
     */
    public boolean evaluate(PseudoPlayer human, List<PseudoPlayer> allPlayers) {
        return switch (type) {
            case "TOTAL_LANDS"   -> human.getTotalLandCount() >= threshold;
            case "OWN_LANDS"     -> human.getLandCount()      >= threshold;
            case "VASSALS"       -> human.getVassals().size() >= threshold;
            case "ELIMINATE_ALL" -> allPlayers.stream()
                .filter(p -> !p.isHuman())
                .allMatch(p -> p.isEliminated()
                           || (p.isVassal() && p.getSuzerain() == human));
            default -> false;
        };
    }
}
