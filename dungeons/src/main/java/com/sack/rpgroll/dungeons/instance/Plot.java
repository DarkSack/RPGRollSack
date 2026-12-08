package com.sack.rpgroll.dungeons.instance;

import java.util.UUID;

/**
 * Una parcela del mundo de instancias. Guarda lo que mide la mazmorra que tiene y, aparte, la caja de todo lo que se
 * ha pegado alguna vez en ella: al volver a pegar se escribe aire en esa caja, así no quedan restos de una mazmorra
 * más grande.
 *
 * @param sessionId corrida que la ocupa o la tiene reservada; nula si está libre
 */
public record Plot(int index, String dungeonId, PlotState state, UUID sessionId, int sizeX, int sizeY, int sizeZ,
        int minY, int dirtyX, int dirtyY, int dirtyZ, int dirtyMinY) {

    public int originX(int spacing) {
        return index * spacing;
    }

    public int originZ() {
        return 0;
    }

    /** Ancho, alto, largo y Y mínima de la mazmorra actual. */
    public int[] box() {
        return new int[] { sizeX, sizeY, sizeZ, minY };
    }

    /** Lo mismo para todo lo pegado alguna vez, la mazmorra actual incluida. */
    public int[] dirtyBox() {
        return new int[] { dirtyX, dirtyY, dirtyZ, dirtyMinY };
    }

    Plot with(PlotState newState, UUID newSession) {
        return new Plot(index, dungeonId, newState, newSession, sizeX, sizeY, sizeZ, minY, dirtyX, dirtyY, dirtyZ,
                dirtyMinY);
    }

    /** La misma parcela con otra mazmorra: la caja sucia crece para abarcar las dos. */
    Plot rebuiltFor(String newDungeon, int[] size, int newMinY) {
        int low = Math.min(dirtyMinY, newMinY);
        int high = Math.max(dirtyMinY + dirtyY, newMinY + size[1]);
        return new Plot(index, newDungeon, PlotState.BUILDING, null, size[0], size[1], size[2], newMinY,
                Math.max(dirtyX, size[0]), high - low, Math.max(dirtyZ, size[2]), low);
    }

    static Plot fresh(int index, String dungeonId, int[] size, int minY) {
        return new Plot(index, dungeonId, PlotState.BUILDING, null, size[0], size[1], size[2], minY, size[0], size[1],
                size[2], minY);
    }
}
