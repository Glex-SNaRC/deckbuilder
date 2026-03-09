package model.effect;

import model.ResourcePool;
import model.ResourceType;

/**
 * Land card threshold effect: contributes a resource bonus when the count of
 * this land type drawn this turn meets or exceeds {@code threshold}.
 *
 * <p>IMPORTANT: {@link #apply(ResourcePool)} is intentionally a no-op.
 * Threshold logic is driven by {@code PseudoPlayer.autoPlayLands()} which
 * counts each type and calls {@code pool.add()} directly based on these fields.
 * This effect class is data-only — do NOT call apply() on it.
 */
public class ThresholdEffect implements CardEffect {

    private final int          threshold;
    private final ResourceType resource;
    private final int          amount;

    public ThresholdEffect(int threshold, ResourceType resource, int amount) {
        this.threshold = threshold;
        this.resource  = resource;
        this.amount    = amount;
    }

    public int          getThreshold() { return threshold; }
    public ResourceType getResource()  { return resource; }
    public int          getAmount()    { return amount; }

    /** No-op — see class javadoc. */
    @Override
    public void apply(ResourcePool pool) { /* intentional no-op */ }

    @Override
    public String describe() {
        return threshold + "+: +" + amount + " " + resource.getDisplayName();
    }
}
