package model.effect;

import model.PlayContext;
import model.ResourcePool;

/**
 * Sets the weaponsmith buff flag on the owning player.
 * The next unit played that deals ATTACK and hasn't been upgraded yet
 * will permanently gain +1 to its first AddEffect(ATTACK).
 */
public class WeaponsmithEffect implements CardEffect {

    @Override
    public void apply(ResourcePool pool) { /* needs context */ }

    @Override
    public void applyWithContext(PlayContext ctx) {
        if (ctx.owner() != null) {
            try {
                var player = (core.PseudoPlayer) ctx.owner();
                player.setWeaponsmithBuffActive(true);
            } catch (ClassCastException ignored) { }
        }
    }

    @Override
    public String describe() {
        return "Следующий боец: +1 Атака навсегда";
    }
}
