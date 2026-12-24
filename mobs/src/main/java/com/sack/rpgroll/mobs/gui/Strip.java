package com.sack.rpgroll.mobs.gui;

/**
 * Una fila corta de casillas para una lista que puede no caber: si se queda corta, la última pasa a los siguientes y,
 * al acabar, vuelve al principio. Antes lo que no cabía ni se veía ni se podía quitar.
 */
public final class Strip {

    private final int start;
    private final int width;
    private int from;

    public Strip(int start, int width) {
        this.start = start;
        this.width = width;
    }

    /** El elemento que va en {@code slot}, o -1: casilla ajena, vacía o la de pasar. */
    public int index(int slot, int size) {
        if (from >= size || size <= width) {
            from = 0; // se quitó el último que se veía, o ya caben todos
        }
        int offset = slot - start;
        if (offset < 0 || offset >= shown(size) || from + offset >= size) {
            return -1;
        }
        return from + offset;
    }

    /** Si {@code slot} es la casilla de pasar a los siguientes. */
    public boolean isMore(int slot, int size) {
        return size > width && slot == start + width - 1;
    }

    public void more(int size) {
        from += shown(size);
        if (from >= size) {
            from = 0;
        }
    }

    private int shown(int size) {
        return size > width ? width - 1 : width;
    }
}
