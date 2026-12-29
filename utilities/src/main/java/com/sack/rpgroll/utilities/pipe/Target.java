package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;

/** A dónde puede ir algo por una red: una máquina, o el cofre de un insertador. */
public interface Target {
    Device device();

    PipeRoutes.Priority priority();

    /** Si ahora puede recibir. Se pregunta solo cuando le toca, y antes que lo de abajo. */
    default boolean open() { return true; }

    /** Cuánto entra; con {@code simulate}, cuánto entraría. */
    int insert(ItemStack s, boolean simulate);

    /** Cuánto tiene ya de eso. */
    int has(ItemStack s);

    /** Si es un almacén que ya guarda eso: a igual prioridad, va antes que los demás. */
    default boolean holds(ItemStack s) { return false; }

    /** Su cofre (de uno doble, siempre la misma mitad), o null. */
    BlockPos chest();
}
