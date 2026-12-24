package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/** Lo que las máquinas de zona ven y hacen a su alrededor: un cubo de {@code radius} bloques a cada lado, sin cargar chunks. */
public interface ZoneWorld extends WorldAccess {
    /**
     * Un ítem en el suelo.
     *
     * @param delay     ticks que faltan para poder cogerlo
     * @param age       ticks que lleva
     * @param owner     el único que puede cogerlo, o null
     * @param thrower   quien lo soltó, o null
     * @param mobPickup si lo pueden coger los mobs: los de adorno, no
     * @param foreign   si es de otro plugin: lleva sus datos o no caduca
     */
    record Loose(UUID id, BlockPos at, ItemStack stack, int delay, int age, UUID owner, UUID thrower, boolean mobPickup,
                 boolean foreign) { }

    /** Un orbe de experiencia; {@code points} cuenta los que lleva juntos. */
    record Orb(UUID id, BlockPos at, long points, boolean foreign) { }

    List<Loose> items(BlockPos center, int radius);

    List<Orb> orbs(BlockPos center, int radius);

    /** Quita esa entidad del mundo y devuelve su UUID y los de las que se tragó; vacío si ya no está. */
    List<UUID> take(UUID entity);
}
