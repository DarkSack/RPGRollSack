package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import org.bukkit.inventory.ItemStack;

/** Lo que hace una máquina de zona en cada pasada; {@link ZoneType} pone la energía, las mejoras y las paradas. */
public interface ZoneWork {
    /** @param stop por qué no hizo nada; solo cuenta con {@code done} a 0 */
    record Pass(int done, DeviceState stop) { }

    /** Hace hasta {@code max} cosas. El dueño está conectado y {@code max} es al menos 1. */
    Pass pass(DeviceView d, int max);

    /** Si {@code item} puede entrar en esa entrada. */
    default boolean accepts(DeviceView d, int slot, ItemStack item) { return false; }
}
