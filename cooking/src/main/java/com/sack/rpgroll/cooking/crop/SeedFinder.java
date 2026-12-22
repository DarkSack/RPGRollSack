package com.sack.rpgroll.cooking.crop;

import org.bukkit.Material;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** La primera semilla: sale al romper la hierba o las hojas de su clima. */
public final class SeedFinder {

    private SeedFinder() {
    }

    /** Una como mucho; la probabilidad de cada cultivo es la suya aunque compartan sitio. */
    public static Optional<Crop> find(Collection<Crop> crops, Material block, Climate climate, String biome, RandomGenerator random) {
        List<Crop> here = crops.stream().filter(c -> c.source().grows(block, climate, biome)).toList();
        double roll = random.nextDouble();
        for (Crop crop : here) {
            roll -= crop.source().chance();
            if (roll < 0) {
                return Optional.of(crop);
            }
        }
        return Optional.empty();
    }
}
