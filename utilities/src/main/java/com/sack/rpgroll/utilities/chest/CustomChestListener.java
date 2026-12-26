package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.common.block.ItemContainerEvent;
import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** Avisa a {@link ChestStore} de los contenedores de otros plugins. Aparte: con una Lib anterior a la 1.1.19 no se registra. */
public final class CustomChestListener implements Listener {
    private final ChestStore store;
    private final ChestWatch watch;

    public CustomChestListener(ChestStore store, ChestWatch watch) {
        this.watch = watch;
        this.store = store;
    }

    @EventHandler
    public void onChange(ItemContainerEvent e) {
        BlockPos anchor = BlockPos.of(e.container().anchor());
        switch (e.change()) {
            case APPEARED -> store.onBox(anchor);
            case UNLOADED -> store.onBoxUnload(anchor);
            case REMOVED -> store.onGone(anchor);
        }
        if (e.change() != ItemContainerEvent.Change.UNLOADED) e.container().cells().forEach(watch::changed);
    }
}
