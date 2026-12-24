package com.sack.rpgroll.workers;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    /** Prefijos de las claves de idioma; los de las definiciones (key, item, chest…) tienen otra forma. */
    private static final String KEY =
            "\"(prompt|command|gui|item|listener|task|skin|enum)\\.[a-z_.]*[a-z_]\"";
    /** Las que usa ChatPromptManager, que vive en la Lib. */
    private static final Set<String> FROM_LIB = Set.of("prompt.footer", "prompt.cancel_keyword", "prompt.cancelled");

    private static Set<String> keys(String locale) {
        YamlConfiguration lang = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
        return lang.getKeys(true).stream().filter(lang::isString).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void everyKeyTheCodeUsesExistsInTheThreeLanguages() throws Exception {
        Set<String> used = new TreeSet<>(FROM_LIB);
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Pattern.compile(KEY).matcher(Files.readString(file)).results().map(MatchResult::group)
                        .map(k -> k.replace("\"", "")).forEach(used::add);
            }
        }
        for (String locale : List.of("es", "en", "pt_BR")) {
            Set<String> missing = new TreeSet<>(used);
            missing.removeAll(keys(locale));
            missing.removeAll(Set.of("skin.value", "skin.signature")); // del archivo de cada worker
            assertEquals(Set.of(), missing, locale);
        }
    }
}
