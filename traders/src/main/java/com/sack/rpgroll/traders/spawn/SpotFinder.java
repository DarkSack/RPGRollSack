package com.sack.rpgroll.traders.spawn;

import com.sack.rpgroll.traders.model.SpawnConditions;
import com.sack.rpgroll.traders.model.SpawnDef;
import com.sack.rpgroll.traders.model.SpawnType;
import com.sack.rpgroll.traders.registry.SpawnSettings;

import java.util.Optional;
import java.util.random.RandomGenerator;

/** Busca dónde poner a un comerciante alrededor de un jugador, sin cargar terreno. */
public final class SpotFinder {

    /** Cuánto se sube y se baja desde la altura del jugador al buscar suelo bajo techo. */
    private static final int VERTICAL = 24;
    /**
     * Una cueva está al menos a estos bloques de la superficie y no le llega el cielo. No se mira CAVE_AIR: la mayoría
     * de las cuevas desde la 1.18 son de aire normal.
     */
    private static final int CAVE_DEPTH = 8;

    private SpotFinder() {
    }

    public static Optional<Spot> find(Terrain t, SpawnDef def, SpawnSettings s, int px, int py, int pz,
                                      RandomGenerator random) {
        boolean scan = t.roofed() || def.type() == SpawnType.UNDERGROUND || def.type() == SpawnType.STRUCTURE;
        for (int i = 0; i < s.attempts(); i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = s.minDistance() + random.nextDouble() * (s.maxDistance() - s.minDistance());
            int x = px + (int) Math.round(Math.cos(angle) * distance);
            int z = pz + (int) Math.round(Math.sin(angle) * distance);
            if (!t.loaded(x, z)) {
                continue;
            }
            if (!scan) {
                int y = t.highestY(x, z) + 1;
                if (fits(t, def, x, y, z)) {
                    return Optional.of(new Spot(x, y, z));
                }
                continue;
            }
            for (int d = 0; d <= VERTICAL; d++) {
                if (fits(t, def, x, py - d, z)) {
                    return Optional.of(new Spot(x, py - d, z));
                }
                if (d > 0 && fits(t, def, x, py + d, z)) {
                    return Optional.of(new Spot(x, py + d, z));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean fits(Terrain t, SpawnDef def, int x, int y, int z) {
        SpawnConditions c = def.conditions();
        if (y <= t.minY() || y + 1 > t.maxY() || !c.heightAllowed(y)
                || !t.floor(x, y - 1, z) || !t.free(x, y, z) || !t.free(x, y + 1, z)) {
            return false;
        }
        if (t.roofed() && y > t.highestY(x, z)) {
            return false;
        }
        if (def.type() == SpawnType.UNDERGROUND && !t.roofed()
                && (y > t.highestY(x, z) - CAVE_DEPTH || t.skyLight(x, y, z) > 0)) {
            return false;
        }
        return t.light(x, y, z) <= c.maxLight()
                && (c.structures().isEmpty() || t.inStructure(x, y, z, c.structures()));
    }
}
