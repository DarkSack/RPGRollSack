package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Los suelos por los que se rueda mejor.
 *
 * @param floors cuánta carretera es cada uno, hasta 1; los que faltan son campo
 * @param speed  por cuánto multiplica una buena carretera la velocidad de una máquina; un coche lleva la suya en su archivo
 * @param energy y lo que gasta cualquiera
 */
public record Roads(Map<Material, Double> floors, double speed, double energy) {
    /** @param y la sección {@code roads} de config.yml; un nombre que empieza por * vale para todos los que acaban así */
    public static Roads read(ConfigurationSection y, Consumer<String> warn) {
        Map<Material, Double> floors = new EnumMap<>(Material.class);
        ConfigurationSection each = y == null ? null : y.getConfigurationSection("floors");
        if (each != null) for (String k : each.getKeys(false)) {
            double good = Math.clamp(each.getDouble(k), 0, 1);
            int before = floors.size();
            for (Material m : Material.values()) {
                if (!m.isLegacy() && m.isBlock() && (k.startsWith("*") ? m.name().endsWith(k.substring(1)) : m.name().equals(k))) floors.put(m, good);
            }
            if (floors.size() == before) warn.accept("roads.floors: no hay ningún bloque " + k);
        }
        return new Roads(floors, y == null ? 1 : Math.clamp(y.getDouble("speed", 1.3), .1, 5), y == null ? 1 : Math.clamp(y.getDouble("energy", .6), 0, 5));
    }

    /** Mira lo que pisa por delante, en medio y por detrás. */
    public void feel(World w, Vehicle v) {
        double sum = 0;
        if (v.wheeled()) {
            double rad = Math.toRadians(v.yaw), at = v.def.length() * .35;
            for (int i = -1; i <= 1; i++) sum += floor(w, v.x - Math.sin(rad) * at * i, v.y, v.z + Math.cos(rad) * at * i);
        }
        v.road = sum / 3;
        v.roadSpeed = 1 + (speed - 1) * v.road;
        v.roadEnergy = 1 + (energy - 1) * v.road;
    }

    /** En un escalón, el morro o la cola quedan medio bloque por encima de su suelo. */
    private double floor(World w, double x, double y, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return 0;
        for (double down : new double[] {-.45, .05, .6}) {
            Double good = floors.get(w.getType(bx, (int) Math.floor(y - down), bz));
            if (good != null) return good;
        }
        return 0;
    }
}
