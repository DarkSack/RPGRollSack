package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.event.DeviceBreakEvent;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Un indexador roto olvida sus cofres. Si la rotura falla, vuelve a mirarlos. */
public final class IndexerListener implements Listener {
    private final FarChests far;

    public IndexerListener(FarChests far) {
        this.far = far;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(DeviceBreakEvent e) {
        if (e.getDevice().type() instanceof IndexerType) far.removed(e.getDevice().id());
    }
}
