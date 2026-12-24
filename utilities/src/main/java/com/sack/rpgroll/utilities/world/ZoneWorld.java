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

    /**
     * Un animal del juego, de los que se crían.
     *
     * @param age     negativa en una cría, positiva mientras descansa de criar y 0 en los demás
     * @param ready   si puede ponerse en celo ahora
     * @param foreign si es de otro plugin o está sin domar
     */
    record Animal(UUID id, BlockPos at, String species, int age, boolean ready, boolean foreign) { }

    List<Animal> animals(BlockPos center, int radius);

    /** Si ese material es comida de algún animal. */
    boolean food(String material);

    boolean eats(UUID animal, ItemStack food);

    /** Lo pone en celo a nombre del dueño; falso, sin tocar nada, si otro plugin lo cancela. */
    boolean love(UUID animal, UUID owner);

    /** Le quita a una cría un 10 % de lo que le falta, como en la mano. */
    void grow(UUID animal);

    enum Counted { PLAYERS, MONSTERS, ANIMALS, ITEMS }

    /** Cuántos hay; de los jugadores, sin contar a los que {@code owner} no puede ver ni a los espectadores. */
    int count(Counted what, BlockPos center, int radius, UUID owner);

    /** La potencia de redstone que da el bloque de un detector. */
    int power(BlockPos p);

    void power(BlockPos p, int level);
}
