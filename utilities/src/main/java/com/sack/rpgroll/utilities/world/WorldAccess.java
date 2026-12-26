package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Lo que toda máquina que toca el mundo pregunta antes de hacer nada; aparte para probarlas sin servidor. Solo hilo principal. */
public interface WorldAccess {
    /** El tick del servidor. */
    long now();

    boolean loaded(BlockPos p);

    boolean online(UUID owner);

    /** Si le llega señal de redstone. */
    boolean powered(BlockPos p);

    /** Si el dueño puede romper ahí según las protecciones; falso si no está conectado. */
    boolean mayBreak(UUID owner, BlockPos p);

    /** Si el dueño puede meter y sacar del contenedor de ahí; falso si no está conectado. */
    default boolean mayUse(UUID owner, BlockPos p) {
        return mayBreak(owner, p);
    }

    /** Si el dueño puede poner {@code item} ahí según las protecciones; falso si no está conectado. */
    boolean mayPlace(UUID owner, BlockPos p, ItemStack item);
}
