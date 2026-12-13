package com.sack.rpgroll.traders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.registry.TradeParser;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Todo el contenido de fábrica carga, también los _reference_full, y las referencias existen. */
class BundledContentTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static List<Path> files(String folder) throws Exception {
        try (Stream<Path> walk = Files.list(RESOURCES.resolve(folder))) {
            return walk.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    private static YamlConfiguration yaml(Path file) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(Files.readString(file));
        return c;
    }

    @Test
    void everyFileParsesAndReferencesExist() throws Exception {
        Set<String> trades = new HashSet<>();
        for (Path p : files("trades")) {
            String id = new TradeParser().parse(yaml(p)).id();
            if (!p.getFileName().toString().startsWith("_")) {
                trades.add(id);
            }
        }
        List<Path> traders = files("traders");
        assertTrue(traders.size() >= 4);
        for (Path p : traders) {
            var t = new TraderParser().parse(yaml(p));
            if (!p.getFileName().toString().startsWith("_")) {
                assertEquals(p.getFileName().toString(), t.id() + ".yml");
                assertTrue(trades.containsAll(t.tradeIds()), t.id() + " " + t.tradeIds());
            }
        }
    }
}
