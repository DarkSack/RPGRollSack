package com.sack.rpgroll.utilities.order;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Una manera de hacer algo, venga de donde venga. Sin Bukkit: la usa el cálculo de un pedido, fuera del hilo principal.
 *
 * @param station la máquina o la mesa
 * @param gives   lo que da siempre, con los cubos y botellas que quedan; lo que sale con suerte no se promete
 * @param grid    de una de la mesa del juego, qué {@link #needs} va en cada una de las 9 casillas, o -1; vacío en las demás
 * @param ticks   0 si no es de máquina
 * @param fluids  los líquidos que tienen que estar en la máquina
 */
public record Way(String id, Kind kind, String station, int tier, List<Need> needs, Map<String, Integer> gives, List<Integer> grid,
                  int ticks, long energy, Set<String> fluids) {
    /** De la mesa del juego, de una de Utilities o de una máquina. */
    public enum Kind { CRAFT, TABLE, MACHINE }

    /** Lo que gasta: una de esas claves, la misma para toda la cantidad. */
    public record Need(List<String> keys, int amount) {
        public Need {
            keys = List.copyOf(keys);
        }
    }

    public Way {
        needs = List.copyOf(needs);
        gives = Map.copyOf(gives);
        grid = List.copyOf(grid);
        fluids = Set.copyOf(fluids);
    }
}
