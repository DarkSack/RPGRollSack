package com.sack.rpgroll.cooking.model;

import java.util.List;

/** Un ingrediente de una receta: vale cualquiera de {@code options}. */
public record Part(List<ItemRef> options, int amount) {

    public Part {
        options = List.copyOf(options);
        if (options.isEmpty() || amount < 1 || amount > 64) {
            throw new IllegalArgumentException("ingrediente no válido: " + options + " x" + amount);
        }
    }

    public boolean accepts(ItemRef ref) {
        return options.contains(ref);
    }
}
