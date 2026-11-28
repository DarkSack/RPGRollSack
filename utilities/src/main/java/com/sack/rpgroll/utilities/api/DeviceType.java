package com.sack.rpgroll.utilities.api;

import org.bukkit.Material;

/** Un tipo de dispositivo; lo registra una expansión con {@link UtilitiesApi#registerDevice}. */
public interface DeviceType {
    String id();                         // [a-z0-9_]+, sin namespace
    int tier();                          // 0 = sin nivel, 1..5
    Material carrier();                  // bloque sólido, sin inventario, sin gravedad
    default String model(DeviceState s) { return null; } // null = modelo base rpgroll_utilities:<id>
    default int tickInterval() { return 0; }             // 0 = no se tickea
    default int inventorySize() { return 0; }            // múltiplo de 9, máx. 54
    default void tick(DeviceView device, long elapsedTicks) {}
    default boolean essential() { return true; }         // false = se pausa en DegradeLevel.PAUSE
}
