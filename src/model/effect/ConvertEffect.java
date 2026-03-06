package model.effect;

import model.ResourcePool;
import model.ResourceType;

/**
 * Conversion effect: consumes batches of {@code per} units of {@code from}
 * and produces {@code produce} units of {@code to} per batch.
 *
 * Example — Продавец: every 2 Еды in the pool → 1 Золото.
 *   {@code new ConvertEffect(FOOD, 2, GOLD, 1)}
 *
 * Only whole batches are converted; remainder is left in the pool.
 */
public class ConvertEffect implements CardEffect {

    private final ResourceType from;
    private final int per;
    private final ResourceType to;
    private final int produce;

    public ConvertEffect(ResourceType from, int per, ResourceType to, int produce) {
        this.from    = from;
        this.per     = per;
        this.to      = to;
        this.produce = produce;
    }

    public ResourceType getFrom()    { return from; }
    public int          getPer()     { return per; }
    public ResourceType getTo()      { return to; }
    public int          getProduce() { return produce; }

    public void applyBatches(ResourcePool pool, int batches) {
        if (batches > 0) {
            pool.add(from, -(batches * per));
            pool.add(to,    batches * produce);
        }
    }

    @Override
    public void apply(ResourcePool pool) {
        int batches = pool.get(from) / per;
        if (batches > 0) {
            pool.add(from, -(batches * per));
            pool.add(to,    batches * produce);
        }
    }

    @Override
    public String describe() {
        return "Каждые " + per + " " + from.getDisplayName()
             + " → " + produce + " " + to.getDisplayName();
    }
}
