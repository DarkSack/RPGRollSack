package com.sack.rpgroll.utilities.api;

import org.bukkit.Location;

import java.util.UUID;

/** Lo que ve una expansión de un dispositivo colocado. */
public interface DeviceView {
    UUID id(); DeviceType type(); UUID owner(); Location location();
    DeviceState state(); void setState(DeviceState s);
    String data(String key); void data(String key, String value);   // estado propio, persistido como JSON; null lo borra
    ItemHandler items();                                              // vacío si inventorySize() == 0
    default FluidHandler fluids() { return FluidHandler.EMPTY; }      // vacío si tanks() está vacío
    void markDirty();
}
