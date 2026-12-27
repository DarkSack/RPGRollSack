package com.sack.rpgroll.vehicles.def;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;

/**
 * Un módulo de {@code modules/<id>.yml}.
 *
 * @param kind    su clase, para las ranuras que solo admiten algunas
 * @param item    modelo del ítem
 * @param work    lo que hace si es una herramienta; null = no lo es
 * @param items   los materiales de los que habla su función: lo que funde, tira o quema
 * @param turns   en qué convierte cada material según entra en la bodega
 * @param fuels   los líquidos del depósito que quema y las RE que da cada mB
 * @param effects efectos de poción para el piloto, con su nivel desde 1
 */
public record ModuleDef(String id, SlotType slot, Size size, int tier, String kind, String item, List<Part> parts, Map<String, Double> stats, Work work,
                        Materials items, Map<Material, Turn> turns, Map<String, Integer> fuels, Map<String, Integer> effects) {
    /** Cada pieza da {@code amount} de {@code to}. */
    public record Turn(Material to, int amount) {}

    public enum Size { SMALL, MEDIUM, LARGE }

    public double stat(String key, double missing) {
        return stats.getOrDefault(key, missing);
    }
}
