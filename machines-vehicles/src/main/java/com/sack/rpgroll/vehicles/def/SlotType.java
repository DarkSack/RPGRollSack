package com.sack.rpgroll.vehicles.def;

import java.util.Locale;

/** Dónde va un módulo. */
public enum SlotType {
    FRONT, MOTION, BOOST, STORAGE;

    /** Como se escribe en los YAML y en los idiomas. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Sin este módulo el vehículo no hace nada: se cambia por otro, no se quita. */
    public boolean required() {
        return this == FRONT || this == MOTION;
    }

    public static SlotType of(String key) {
        for (SlotType t : values()) if (t.key().equals(key)) return t;
        return null;
    }
}
