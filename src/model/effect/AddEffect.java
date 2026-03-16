package model.effect;

import model.ResourcePool;
import model.ResourceType;

/**
 * Simple effect: adds a fixed amount of one resource to the pool.
 * Example: "+1 Еда", "+2 Атака".
 */
public class AddEffect implements CardEffect {

    private final ResourceType resource;
    private int amount;

    public AddEffect(ResourceType resource, int amount) {
        this.resource = resource;
        this.amount   = amount;
    }

    public ResourceType getResource() { return resource; }
    public int          getAmount()   { return amount; }
    public void         incrementAmount(int delta) { this.amount += delta; }

    @Override
    public void apply(ResourcePool pool) {
        pool.add(resource, amount);
    }

    @Override
    public String describe() {
        return (amount > 0 ? "+" : "") + amount + " " + resource.getDisplayName();
    }
}
