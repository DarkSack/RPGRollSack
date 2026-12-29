package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

/** A quién le llega lo que se saca de un contenedor sin cargar. */
public interface FarTaker {
    /** Uno a la vez por cada uno. */
    Object who();

    /** Si sigue ahí y puede. */
    boolean valid();

    /** Cuánto de eso le cabe. */
    int room(ItemStack what);

    /** Saca de ese, que ya está cargado, y se lo da. */
    Withdraw.Result take(BlockPos chest, ItemStack what, int amount);

    /** Si lo que recibió ya está guardado. */
    boolean saved();
}
