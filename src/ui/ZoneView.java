package ui;

import javafx.collections.ListChangeListener;
import javafx.scene.layout.VBox;
import zones.Zone;

/**
 * Abstract base for all zone views.
 * Subscribes to the zone's observable list and calls {@link #refresh()}
 * on any change. Subclasses implement {@code refresh()} to rebuild
 * their visual contents.
 */
public abstract class ZoneView extends VBox {

    protected final Zone zone;

    protected ZoneView(Zone zone) {
        this.zone = zone;
        zone.getCards().addListener(
            (ListChangeListener<model.Card>) change -> refresh()
        );
    }

    /** Rebuild the UI to match the current zone state. */
    protected abstract void refresh();
}
