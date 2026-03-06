package model.effect;

import model.PlayContext;
import model.ResourcePool;

/**
 * A card's on-play effect.
 * Implementations mutate the {@link ResourcePool} when the card is played.
 */
public interface CardEffect {

    /** Execute the effect, modifying {@code pool} as defined by this effect. */
    void apply(ResourcePool pool);

    /**
     * Execute the effect with full turn context (played cards, vulnerability tags).
     * Default delegates to {@link #apply(ResourcePool)} so existing effects need
     * no changes; context-aware effects override this method instead.
     */
    default void applyWithContext(PlayContext ctx) {
        apply(ctx.pool());
    }

    /** Human-readable description of the effect (used for tooltips / logs). */
    String describe();
}
