package com.sack.rpgroll.vehicles.def;

import java.util.Locale;

/** Dónde va un módulo. {@code TOOL} es lo que lleva un brazo en la punta: cucharón, martillo, garra. */
public enum SlotType {
    FRONT, REAR, TOOL, ENGINE, BATTERY, MOTION, BOOST, COOLING, STORAGE, LIGHTS_FRONT, LIGHTS_REAR, TOP, SIDE, CHASSIS, ACCESSORY;

    /** Como se escribe en los YAML y en los idiomas. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Sin este módulo la máquina no hace nada: se cambia por otro, no se quita. */
    public boolean required() {
        return tool() || this == MOTION;
    }

    /** Si lo que va ahí trabaja: su archivo lleva {@code work}. */
    public boolean tool() {
        return this == FRONT || this == REAR || this == TOOL;
    }

    public static SlotType of(String key) {
        for (SlotType t : values()) if (t.key().equals(key)) return t;
        return null;
    }
}
