package com.sack.rpgroll.utilities.block;

import java.util.Set;

/**
 * Las cifras de una máquina que toca el mundo ({@code miner}, {@code placer}, {@code user}, {@code fisher},
 * {@code collector}, {@code feeder} y {@code detector}). Cada tipo usa las suyas; las demás van con su valor por defecto.
 *
 * @param radius       bloques a cada lado de una máquina de zona
 * @param ticks        lo que tarda una operación; 0 en las de zona
 * @param energy       RE de una operación; en las de zona, de cada cosa que hacen, y en un detector, de cada pasada
 * @param rate         cuántas cosas hace una de zona por pasada, como mucho
 * @param tool         el material de la herramienta de un minero
 * @param deny         materiales que un minero no rompe o un colocador no pone
 * @param actions      lo que sabe hacer un usuario mecánico, de {@link #ACTIONS}
 * @param minWater     fuentes de agua que pide un pescador
 * @param loot         null si no es un pescador
 * @param maxAnimals   con cuántos animales en su zona deja de criar un alimentador
 * @param experience   si un recolector coge orbes en vez de ítems
 * @param foreignItems si un usuario mecánico admite herramientas con datos de otros plugins
 */
public record WorldSpec(int radius, int ticks, long energy, int rate, String tool, Set<String> deny, Set<String> actions,
                        int minWater, LootTable loot, int maxAnimals, boolean experience, boolean foreignItems) {
    public static final Set<String> ACTIONS = Set.of("bone_meal", "till", "path", "strip", "scrape", "wax", "harvest_hive");

    public WorldSpec {
        deny = Set.copyOf(deny);
        actions = Set.copyOf(actions);
    }

    /** Con los multiplicadores de config.yml; la energía, sin pasar de {@code cap}. */
    WorldSpec scaled(double energyBy, double timeBy, long cap) {
        int t = ticks == 0 ? 0 : (int) Math.clamp(Math.round(ticks * timeBy), 5, 72_000);
        long e = (long) Math.ceil(energy * energyBy - 1e-9);
        return new WorldSpec(radius, t, Math.min(e, cap * Math.max(1, t)), rate, tool, deny, actions, minWater, loot, maxAnimals,
                experience, foreignItems);
    }
}
