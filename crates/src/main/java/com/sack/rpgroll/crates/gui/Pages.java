package com.sack.rpgroll.crates.gui;

import java.util.List;

/** Una lista repartida en páginas de {@code size}. */
final class Pages<T> {

    private final int size;
    private List<T> items = List.of();
    private int page;

    Pages(int size) {
        this.size = size;
    }

    /** Si la lista encoge y la página se queda vacía, pasa a la última. */
    void show(List<T> all) {
        items = List.copyOf(all);
        page = Math.min(page, last());
    }

    /** Lo que se ve en la página actual. */
    List<T> visible() {
        return items.subList(first(), Math.min(items.size(), first() + size));
    }

    /** En qué posición de la lista completa empieza la página. */
    int first() {
        return page * size;
    }

    boolean hasPrevious() {
        return page > 0;
    }

    boolean hasNext() {
        return page < last();
    }

    void previous() {
        page = Math.max(0, page - 1);
    }

    void next() {
        page = Math.min(last(), page + 1);
    }

    private int last() {
        return Math.max(0, (items.size() - 1) / size);
    }
}
