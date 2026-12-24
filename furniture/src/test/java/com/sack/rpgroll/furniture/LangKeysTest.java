package com.sack.rpgroll.furniture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.furniture.core.Surface;
import com.sack.rpgroll.furniture.gui.Carpentry;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Una clave que no está en el idioma sale en crudo en el chat del jugador. */
class LangKeysTest {

    /** Prefijos de las claves de idioma; las que acaban en punto se completan al usarlas. */
    private static final String KEY =
            "\"(command|item|place|use|carpenter|gui|admin|recipe_viewer)\\.[a-z_.]*[a-z_]\"";
    private static Set<String> keys(String locale) {
        YamlConfiguration lang = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
        return lang.getKeys(true).stream().filter(lang::isString).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void everyKeyTheCodeUsesExistsInTheThreeLanguages() throws Exception {
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Pattern.compile(KEY).matcher(Files.readString(file)).results().map(MatchResult::group)
                        .map(k -> k.replace("\"", "")).forEach(used::add);
            }
        }
        for (Carpentry.Result result : Carpentry.Result.values()) {
            if (result != Carpentry.Result.OK) {
                used.add("carpenter." + result.name().toLowerCase());
            }
        }
        for (Surface surface : Surface.values()) {
            used.add("item.surface." + surface.name().toLowerCase());
        }
        for (String locale : List.of("es", "en", "pt_BR")) {
            assertEquals(keys("es"), keys(locale), locale);
            Set<String> missing = new TreeSet<>(used);
            missing.removeAll(keys(locale));
            assertEquals(Set.of(), missing, locale);
        }
    }
}
