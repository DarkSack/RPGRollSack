package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.event.DeviceBreakEvent;
import com.sack.rpgroll.utilities.pipe.Pipes;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Un indexador, una terminal o un monitor rotos olvidan sus cofres. Si la rotura falla, vuelve a mirarlos. */
public final class IndexerListener implements Listener {
    private final FarChests far;

    public IndexerListener(FarChests far) {
        this.far = far;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(DeviceBreakEvent e) {
        if (Pipes.sees(e.getDevice().type())) far.removed(e.getDevice().id());
    }
}
