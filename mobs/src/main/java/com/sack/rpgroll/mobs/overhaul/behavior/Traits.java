package com.sack.rpgroll.mobs.overhaul.behavior;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/** Lectura y propiedades de los {@link Trait} (sin Bukkit). */
public final class Traits {

    private static final EnumSet<Trait> PERIODIC = EnumSet.of(Trait.BURROW, Trait.SPORE_TRAIL, Trait.SILENT_FUSE,
            Trait.REGEN_IN_TAG, Trait.LEAP_OBSTACLE);

    private Traits() {
    }

    /** Rasgos conocidos de la lista; los desconocidos se ignoran (el validador avisa). */
    public static EnumSet<Trait> parse(Collection<String> raw) {

        EnumSet<Trait> traits = EnumSet.noneOf(Trait.class);
        for (String name : raw) {
            try {
                traits.add(Trait.valueOf(name.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // Desconocido: fuera.
            }
        }
        return traits;
    }

    /** Efectos de poción permanentes que implica cada rasgo. */
    public static List<String> permanentEffects(EnumSet<Trait> traits) {

        List<String> effects = new ArrayList<>();
        if (traits.contains(Trait.FIRE_IMMUNE)) {
            effects.add("FIRE_RESISTANCE");
        }
        if (traits.contains(Trait.WATER_BREATHING)) {
            effects.add("WATER_BREATHING");
        }
        return effects;
    }

    /** Una cura por segundo: el ticker pasa cada 10 ticks y solo una de cada dos pasadas cae en la ventana. */
    public static boolean regenDue(int ticksLived) {
        return ticksLived % 20 < 10;
    }

    /** ¿Necesita pasar por el ticker? */
    public static boolean periodic(EnumSet<Trait> traits) {
        return traits.stream().anyMatch(PERIODIC::contains);
    }

}
