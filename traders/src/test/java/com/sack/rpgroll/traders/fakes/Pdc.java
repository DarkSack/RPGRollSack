package com.sack.rpgroll.traders.fakes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.HashMap;
import java.util.Map;

/** Datos persistentes de una entidad simulada, guardados en un mapa. */
public final class Pdc {

    private Pdc() {
    }

    public static <E extends Entity> E on(E entity) {
        Map<NamespacedKey, Object> data = new HashMap<>();
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(NamespacedKey.class), any(), any());
        when(pdc.get(any(NamespacedKey.class), any())).thenAnswer(i -> data.get(i.<NamespacedKey>getArgument(0)));
        when(pdc.has(any(NamespacedKey.class))).thenAnswer(i -> data.containsKey(i.<NamespacedKey>getArgument(0)));
        doAnswer(i -> data.remove(i.<NamespacedKey>getArgument(0))).when(pdc).remove(any(NamespacedKey.class));
        when(entity.getPersistentDataContainer()).thenReturn(pdc);
        return entity;
    }
}
