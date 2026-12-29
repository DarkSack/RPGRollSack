package com.sack.rpgroll.utilities.api;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Un tipo de dispositivo; lo registra una expansión con {@link UtilitiesApi#registerDevice}. */
public interface DeviceType {
    String id();                         // [a-z0-9_]+, sin namespace
    int tier();                          // 0 = sin nivel, 1..5
    /**
     * Bloque sólido, sin inventario ni gravedad, y que deje pasar la luz: el display toma la de dentro del bloque, y en
     * uno opaco es 0 y el modelo sale negro. La rejilla encerada no se oxida, y el modelo la tapa.
     */
    default Material carrier() { return Material.WAXED_COPPER_GRATE; }
    default String model(DeviceState s) { return null; } // null = itemModel()
    /** El modelo del ítem y del bloque cuando {@link #model} es null; una clave con namespace. */
    default String itemModel() { return "rpgroll_utilities:" + id(); }
    default int tickInterval() { return 0; }             // 0 = no se tickea
    default int inventorySize() { return 0; }            // múltiplo de 9, máx. 54
    /** Las capacidades de sus compartimentos, para guardar más de una pila de un mismo objeto; vacío = no tiene. */
    default java.util.List<Long> bins() { return java.util.List.of(); }
    default void tick(DeviceView device, long elapsedTicks) {}
    default boolean essential() { return true; }         // false = se pausa en DegradeLevel.PAUSE
    default EnergySpec energy() { return null; }          // null = sin energía
    default EnergyRole energyRole(DeviceView d) { return energy().role(); } // solo con energy() != null
    default boolean accepts(ItemStack item) { return true; }   // filtro de entrada del inventario (insert y menú)
    default boolean accepts(int slot, ItemStack item) { return accepts(item); } // el mismo filtro, por ranura
    /** El que se usa de verdad: además de la ranura, ve el dispositivo. */
    default boolean accepts(DeviceView device, int slot, ItemStack item) { return accepts(slot, item); }
    default boolean plainDrop() { return false; }         // true = al romperlo sale create(type,1) y se borra la fila
    /** Con qué límite cuenta al colocarlo. */
    default LimitGroup limitGroup() { return plainDrop() ? LimitGroup.CABLE : LimitGroup.MACHINE; }
    default float displayScale() { return 1.002f; }       // tamaño del display; 1.002 no parpadea contra el portador
    /** Sus depósitos de fluido, con índices fijos; vacío = sin fluidos. */
    default java.util.List<TankSpec> tanks() { return java.util.List.of(); }
    /** Si un depósito admite ese fluido (además de su papel y su capacidad). */
    default boolean acceptsFluid(DeviceView device, int tank, String fluid) { return true; }
    /** Si alguno de sus depósitos da o recibe ese fluido: de eso depende que un conducto se una a él. */
    default boolean usesFluid(DeviceView device, String fluid) {
        for (int i = 0; i < tanks().size(); i++) if (tanks().get(i).capacity() > 0 && acceptsFluid(device, i, fluid)) return true;
        return false;
    }
}
