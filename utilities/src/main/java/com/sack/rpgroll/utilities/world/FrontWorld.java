package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/** Lo que las máquinas con cara de trabajo ven y hacen en su bloque de delante. El chunk siempre está cargado. */
public interface FrontWorld extends WorldAccess {
    /** {@code EMPTY}: aire o líquido. {@code SPECIAL}: lo que ninguna máquina rompe. */
    enum Kind { EMPTY, BLOCK, SPECIAL }

    /**
     * Lo que pasó al romper un bloque.
     *
     * @param natural si suelta lo suyo; falso si otro plugin lo cambió por {@code extra}
     * @param extra   lo que cayó además: lo de otros plugins y lo que se sostenía en él
     */
    record Broken(boolean natural, List<ItemStack> extra) { }

    /** Especial es lo irrompible, lo que guarda datos propios y lo que con {@code tool} no soltaría nada. */
    Kind kind(BlockPos p, String tool);

    String material(BlockPos p);

    /** Lo que soltaría con esa herramienta; la suerte se echa en cada llamada. */
    List<ItemStack> drops(UUID owner, BlockPos p, String tool);

    /** Lo rompe a nombre del dueño; null, sin tocar nada, si otro plugin lo cancela. */
    Broken breakBlock(UUID owner, BlockPos p, String tool);

    void spill(BlockPos p, List<ItemStack> left);

    /** Si es un bloque de una pieza y sin datos propios: ni cofres, ni carteles, ni cabezas, ni puertas. */
    boolean placeable(String material);

    /** Si hay hueco, se sostiene ahí y no hay nadie dentro. */
    boolean fits(BlockPos p, String material);

    /** Lo pone a nombre del dueño, apoyado en {@code against}; falso, sin tocar nada, si otro plugin lo cancela. */
    boolean place(UUID owner, BlockPos p, BlockPos against, ItemStack item);

    boolean airAbove(BlockPos p);

    /** El nivel de miel; 0 si no es una colmena. */
    int honey(BlockPos p);

    /** Cambia su material y conserva giro y forma; falso, sin tocar nada, si otro plugin lo cancela. */
    boolean change(UUID owner, BlockPos p, String to);

    /** Vacía la colmena; falso, sin tocar nada, si otro plugin lo cancela. */
    boolean emptyHive(UUID owner, BlockPos p);

    /** Falso si no hizo nada. */
    boolean boneMeal(BlockPos p);

    /** Si es una fuente de agua. */
    boolean water(BlockPos p);
}
