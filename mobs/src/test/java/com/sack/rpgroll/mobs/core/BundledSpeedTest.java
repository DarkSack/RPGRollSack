package com.sack.rpgroll.mobs.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code stats.speed} va en centésimas del atributo (zombi, 23), no en % de lo normal: 100 son unos 15 bloques/s. */
class BundledSpeedTest {

    /** La más rápida del juego que camina es el piglin bruto, 35; el guardián nada con 50. */
    private static final double MAX = 60;
    /** No usan el atributo para volar; el suyo es 70. */
    private static final List<String> FLIERS = List.of("VEX", "PHANTOM");

    @Test
    void noneRunsLikeAPercentage() throws IOException {
        List<String> wrong = new ArrayList<>();
        int read = 0;
        for (Path root : List.of(Path.of("src/main/resources/mobs"), Path.of("../packs"))) {
            try (Stream<Path> walk = Files.walk(root)) {
                for (Path file : walk.filter(p -> p.toString().endsWith(".yml")).toList()) {
                    if (!file.toString().replace('\\', '/').contains("/mobs/")) {
                        continue;
                    }
                    YamlConfiguration yml = YamlConfiguration.loadConfiguration(file.toFile());
                    double speed = yml.getDouble("stats.speed");
                    if (speed <= 0) {
                        continue;
                    }
                    read++;
                    if (speed > MAX && !FLIERS.contains(yml.getString("base-entity-type", ""))) {
                        wrong.add(file.getFileName() + ": " + speed);
                    }
                }
            }
        }
        assertTrue(read > 40, "fichas leídas: " + read);
        assertEquals(List.of(), wrong);
    }
}
