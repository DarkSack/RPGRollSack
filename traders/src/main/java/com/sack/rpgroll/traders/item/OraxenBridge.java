package com.sack.rpgroll.traders.item;

import io.th0rgal.oraxen.api.OraxenItems;
import io.th0rgal.oraxen.items.ItemBuilder;

import java.util.List;

/** {@code oraxen:<id>}. Comprobado con la API publicada 1.222.1, no con el plugin. */
public final class OraxenBridge {

    private OraxenBridge() {
    }

    public static ExternalItems open() {
        return new ExternalItems("oraxen", () -> List.of(OraxenItems.getItemNames()), id -> {
            ItemBuilder item = OraxenItems.getItemById(id);
            return item == null ? null : item.build();
        }, OraxenItems::getIdByItem);
    }
}
