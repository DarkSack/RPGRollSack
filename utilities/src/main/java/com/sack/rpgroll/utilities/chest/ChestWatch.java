package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.block.Block;

/** Quien quiere saber de los cofres que aparecen y desaparecen. */
public interface ChestWatch {
    /** Ese bloque se pone o se quita; al quitarse aún está. Puede no ser un cofre. */
    void changed(Block b);

    void loaded(ChunkKey k);
}
