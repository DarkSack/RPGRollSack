package com.sack.rpgroll.cooking.crop;

import org.bukkit.block.Block;

/** Cómo se ve una planta en el mundo. */
public interface CropSkin {

    void show(Block block, String look);

    /** Si se ve ese dibujo y nada lo ha cambiado. */
    boolean shows(Block block, String look);

    /** Si el bloque sigue siendo el de una planta, aunque se vea mal. */
    boolean carries(Block block);

    /** Si solo este módulo pudo poner ese bloque: sin planta registrada, es el resto de una copia o de un deshacer. */
    default boolean onlyOurs(Block block) {
        return false;
    }

    /** Si el juego lo rompe en cuanto cambia un vecino, aunque a la planta no le falte nada. */
    default boolean fragile(Block block) {
        return false;
    }

    /** Quita la planta y deja aire. */
    void clear(Block block);

    /** Otro ocupó el bloque o se descarga el chunk: quita lo suyo sin tocar el bloque. */
    void forget(Block block);
}
