package com.sack.rpgroll.traders.item;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;

/** {@code nexo:<id>}. Comprobado con la API publicada 1.31.0, no con el plugin. */
public final class NexoBridge {

    private NexoBridge() {
    }

    public static ExternalItems open() {
        return new ExternalItems("nexo", NexoItems::itemNames, id -> {
            ItemBuilder item = NexoItems.itemFromId(id);
            return item == null ? null : item.build();
        }, NexoItems::idFromItem);
    }
}
