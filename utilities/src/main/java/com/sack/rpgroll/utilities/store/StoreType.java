package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import org.bukkit.inventory.ItemStack;

/**
 * Una pieza que guarda objetos y se une a las tuberías: recibe sin insertador, y el indexador la ve como un cofre. Cada cambio lo
 * apunta ella misma para que se guarde junto con el otro lado. Solo hilo principal.
 */
public interface StoreType extends DeviceType {
    int slots(Device d);

    /** Una unidad de lo que hay en ese hueco; vacío si nada. */
    ItemStack item(Device d, int slot);

    long amount(Device d, int slot);

    /** Cuánto tiene de eso en total. */
    long count(Device d, ItemStack s);

    /** Si ya es de eso, aunque esté a cero. */
    boolean holds(Device d, ItemStack s);

    /** Lo que llega por una tubería o de una máquina pegada: cuánto entró. */
    int insert(Device d, ItemStack s, boolean simulate);

    /** Cuánto salió. */
    int take(Device d, int slot, int amount);

    /** De lo que no cupo en ningún sitio de la red, cuánto tira. */
    default int discard(Device d, ItemStack s) { return 0; }

    /** Distinta cada vez que cambia lo que guarda; -1 si no se sabe y hay que leerla siempre. */
    default long version(Device d) { return -1; }

    default Priority priority(Device d) { return StorePriority.of(d); }
}
