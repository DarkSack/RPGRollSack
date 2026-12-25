package com.sack.rpgroll.utilities.machines;

import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Los archivos de blocks/ que trae el jar, leídos del disco: la base tiene recursos con los mismos nombres. */
final class Blocks {
    static final Path DIR = Path.of("src/main/resources/blocks");
    static final List<String> DRY = List.of("furnace_electric", "crusher", "alloy_smelter", "compactor", "press_industrial");
    /** Las de fluidos, de la 4B. */
    static final List<String> WET = List.of("ore_washer", "purifier", "distiller", "extruder", "liquefier", "solidifier",
            "refinery", "crystallizer");
    /** Las de la 4C-2. */
    static final List<String> LATE = List.of("pulverizer", "decompactor", "cutter", "separator", "centrifuge", "enricher",
            "assembler", "recycler", "molecular_fabricator");
    /** Las de la 4D-1: cinco que no hacen recetas de máquina y dos que sí. */
    static final List<String> INSIDE = List.of("auto_crafter", "auto_enchanter", "disenchanter", "repairer", "brewery_auto",
            "auto_sorter", "block_generator");
    /** Las de la 4D-2: tocan el mundo y no hacen recetas. */
    static final List<String> WORLD = List.of("mechanical_miner", "block_placer", "mechanical_user", "auto_fisher", "item_collector",
            "xp_collector", "auto_feeder", "industrial_detector");
    /** Las de varios bloques, de la 4E, y las carcasas con las que se montan. */
    static final List<String> BIG = List.of("furnace_industrial", "multiblock_refinery", "multiblock_processor", "multiblock_assembler");
    static final List<String> FRAMES = List.of("frame_industrial", "frame_quantum");
    static final List<String> IDS = Stream.of(DRY, WET, LATE, INSIDE, WORLD, BIG, FRAMES).flatMap(List::stream).toList();

    private Blocks() {}

    /** Los ids de la carpeta, ordenados. */
    static List<String> ids() {
        try (Stream<Path> s = Files.list(DIR)) {
            return s.map(p -> p.getFileName().toString()).filter(f -> f.endsWith(".yml"))
                    .map(f -> f.substring(0, f.length() - 4)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Path file(String id) {
        return DIR.resolve(id + ".yml");
    }

    static BlockDef def(String id) {
        BlockFile.Result r = BlockFile.parse(id, YamlConfiguration.loadConfiguration(file(id).toFile()), tier -> 1_000_000L);
        assertNotNull(r.def(), id + ": " + r.reason());
        return r.def();
    }
}
