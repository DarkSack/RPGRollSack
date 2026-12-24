package com.sack.rpgroll.utilities.block;

import java.util.Set;

/**
 * Las cifras de una máquina que no hace recetas ({@code repairer}, {@code enchanter}, {@code disenchanter}, {@code crafter}
 * y {@code sorter}). Cada tipo usa las suyas; las demás van con su valor por defecto.
 *
 * @param ticks        lo que tarda una operación
 * @param energy       RE de una operación; en un clasificador, de cada ítem
 * @param xpPerLevel   puntos de experiencia por nivel al encantar
 * @param deny         encantamientos prohibidos, con su namespace
 * @param namespaces   de qué namespaces hace recetas un fabricador
 * @param mending      si un reparador admite ítems con Reparación
 * @param foreignItems si admite ítems con datos de otros plugins
 * @param rate         ítems que mueve un clasificador en cada pasada
 */
public record WorkSpec(int ticks, long energy, int xpPerLevel, Set<String> deny, Set<String> namespaces, boolean mending,
                       boolean foreignItems, int rate) {
    public WorkSpec {
        deny = Set.copyOf(deny);
        namespaces = Set.copyOf(namespaces);
    }

    /** Con los multiplicadores de config.yml; la energía, sin pasar de {@code cap}. */
    WorkSpec scaled(double energyBy, double timeBy, long cap) {
        int t = ticks == 0 ? 0 : (int) Math.clamp(Math.round(ticks * timeBy), 5, 72_000);
        long e = (long) Math.ceil(energy * energyBy - 1e-9);
        return new WorkSpec(t, Math.min(e, cap * Math.max(1, t)), xpPerLevel, deny, namespaces, mending, foreignItems, rate);
    }
}
