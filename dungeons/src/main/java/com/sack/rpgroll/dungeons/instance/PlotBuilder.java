package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.core.DungeonDefinition;

import java.util.function.IntConsumer;

/** Deja una parcela lista para jugar: pega la plantilla, limpia lo que sobraba y crea las entidades. */
@FunctionalInterface
public interface PlotBuilder {

    /**
     * @param percent avance de 0 a 100
     * @param done    al terminar, en el hilo principal
     */
    void build(Plot plot, DungeonDefinition definition, IntConsumer percent, Runnable done);
}
