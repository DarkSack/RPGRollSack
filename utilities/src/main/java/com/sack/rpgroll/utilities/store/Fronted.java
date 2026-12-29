package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;

/** Lo que enseña en su frente un objeto y una cantidad por panel. */
public interface Fronted {
    int panels(Device d);

    /** Vacío, nada. */
    ItemStack shown(Device d, int panel);

    /** Negativo si no se sabe todavía. */
    long number(Device d, int panel);
}
