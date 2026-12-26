package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Set;

/** Los cofres, barriles y shulkers del juego y los contenedores de otros plugins; aparte para probar lo demás sin servidor. Solo hilo principal y chunks cargados. */
public interface ChestWorld {
    /** LOCKED: con llave. LOOT: de botín, sin abrir. */
    enum Kind { NONE, CHEST, LOCKED, LOOT }

    boolean loaded(ChunkKey k);

    /** Si ese mundo se guarda solo cada poco. */
    boolean autosaves(String world);

    Kind kind(BlockPos p);

    /** Las mitades de ese cofre, una o dos, en el orden de sus ranuras; de uno de otro plugin, su bloque principal. */
    List<BlockPos> halves(BlockPos p);

    /** Las ranuras de esa mitad; las pilas no se cambian, se sustituyen con {@link #write}. */
    ItemStack[] read(BlockPos half);

    void write(BlockPos half, int slot, ItemStack s);

    /** Lo apuntado en los datos del propio cofre, que se guardan con su contenido; null si nada. */
    String mark(BlockPos half);

    void mark(BlockPos half, String s);

    /** Los cofres marcados de un chunk, apuntados en los datos del chunk. */
    Set<BlockPos> marked(ChunkKey k);

    void marked(ChunkKey k, Set<BlockPos> all);

    void drop(BlockPos at, ItemStack s);

    /** Si es de otro plugin: aparece después que su chunk, y sus objetos se meten con {@link #push} y se sacan con {@link #pull}. */
    default boolean custom(BlockPos p) { return false; }

    /** Si puede llevar la marca; si no, no se le lleva la cuenta. */
    default boolean marks(BlockPos p) { return true; }

    /** Si admite ese objeto. */
    default boolean takes(BlockPos p, ItemStack s) { return true; }

    default int push(BlockPos p, ItemStack s, boolean simulate) { throw new UnsupportedOperationException(); }

    default int pull(BlockPos p, int slot, int amount) { throw new UnsupportedOperationException(); }
}
