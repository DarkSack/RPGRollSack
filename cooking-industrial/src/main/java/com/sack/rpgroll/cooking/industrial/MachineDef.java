package com.sack.rpgroll.cooking.industrial;

import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Set;

/**
 * Una de las cuatro máquinas. Las estaciones cuyas recetas hace son fijas; los números salen de {@code machines} en config.yml.
 *
 * @param wet      si lleva depósitos de agua y de leche
 * @param capacity RE que guarda
 * @param transfer RE por tick que recibe
 * @param energy   RE por tick que gasta cocinando, sin mejoras
 * @param speed    veces más rápida que la estación
 */
public record MachineDef(String id, int tier, Set<StationKind> stations, boolean wet, long capacity, long transfer, long energy, double speed) {

    static final List<MachineDef> STOCK = List.of(
            new MachineDef("kitchen_industrial", 2, Set.of(StationKind.BOARD, StationKind.MORTAR, StationKind.MIXER, StationKind.PREP,
                    StationKind.PAN, StationKind.POT, StationKind.GRILL), true, 100_000, 500, 30, 1.5),
            new MachineDef("mill_electric", 1, Set.of(StationKind.MILL), false, 10_000, 100, 10, 1.5),
            new MachineDef("press_electric", 1, Set.of(StationKind.PRESS), false, 10_000, 100, 10, 1.5),
            new MachineDef("oven_electric", 1, Set.of(StationKind.OVEN), false, 10_000, 100, 15, 1.5));

    /** Un número que falta o que no vale se queda en el de serie. */
    MachineDef with(ConfigurationSection y) {
        if (y == null) {
            return this;
        }
        double fast = y.getDouble("speed", speed);
        return new MachineDef(id, tier, stations, wet, number(y, "capacity", capacity), number(y, "transfer", transfer), number(y, "energy", energy),
                fast >= 0.1 && fast <= 20 ? fast : speed);
    }

    private static long number(ConfigurationSection y, String key, long normal) {
        long n = y.getLong(key, normal);
        return n >= 1 && n <= 100_000_000 ? n : normal;
    }
}
