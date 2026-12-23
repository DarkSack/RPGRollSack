package com.sack.rpgroll.cooking.crop;

import java.util.HashMap;
import java.util.Map;

/** Lo que hay plantado en un chunk, y su tierra. */
public final class Field {

    public final Map<Cell, Plant> plants = new HashMap<>();
    /** Por el bloque de tierra. Falta la que nadie ha trabajado. */
    public final Map<Cell, Soil> soils = new HashMap<>();
    /** Sus datos no se entienden: ni se toca ni se siembra, para no pisarlos. */
    public final boolean locked;

    public Field() {
        this(false);
    }

    Field(boolean locked) {
        this.locked = locked;
    }
}
