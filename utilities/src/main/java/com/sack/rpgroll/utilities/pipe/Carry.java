package com.sack.rpgroll.utilities.pipe;

import java.util.Locale;

/** Lo que puede llevar un conducto; cada cosa tiene su propia red. La experiencia es un fluido por dentro, pero va aparte. */
public enum Carry {
    ITEM, FLUID, EXPERIENCE, ENERGY;

    /** Su nombre en {@code carries}, o null. */
    public static Carry of(Object name) {
        for (Carry c : values()) if (c.id().equals(name)) return c;
        return null;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
