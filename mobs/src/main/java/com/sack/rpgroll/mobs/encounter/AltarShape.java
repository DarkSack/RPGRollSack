package com.sack.rpgroll.mobs.encounter;

import org.bukkit.block.Block;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** La forma del altar: un bloque y otro igual en cada diagonal. */
final class AltarShape {

    private AltarShape() {
    }

    /** El altar que forma ese bloque; si varios comparten forma, el de este bioma. */
    static Optional<EncounterDefinition> find(Collection<EncounterDefinition> altars, Block center, String biome) {

        String type = center.getType().name();
        List<EncounterDefinition> built = altars.stream()
                .filter(altar -> altar.center().equals(type) && corners(center, altar.corners())).toList();
        return built.stream().filter(altar -> altar.biomes().contains(biome)).findFirst()
                .or(() -> built.stream().findFirst());
    }

    private static boolean corners(Block center, String type) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                if (!center.getRelative(x, 0, z).getType().name().equals(type)) {
                    return false;
                }
            }
        }
        return true;
    }

}
