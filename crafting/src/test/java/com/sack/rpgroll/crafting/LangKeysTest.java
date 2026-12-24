package com.sack.rpgroll.crafting;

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
            "\"(command|common|gui\\.[a-z_]+|recipe_viewer|station|chat_prompt)\\.[a-z0-9_.]*[a-z0-9]\"";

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
        for (String locale : List.of("es", "en", "pt_BR")) {
            Set<String> missing = new TreeSet<>(used);
            missing.removeAll(keys(locale));
            assertEquals(Set.of(), missing, locale);
        }
    }

    /** Las listas componen sus claves con la sección, y la prueba de arriba no las ve. */
    @Test
    void everyListHasItsTexts() throws Exception {
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith("BrowserGUI.java")).toList()) {
                String section = Files.readString(file).split("super\\(player, BACKGROUND, \"")[1].split("\"")[0];
                List.of("browser_title", "create_new", "prompt_new_id", "already_exists")
                        .forEach(key -> used.add(section + "." + key));
            }
        }
        assertEquals(40, used.size());
        for (String locale : List.of("es", "en", "pt_BR")) {
            Set<String> missing = new TreeSet<>(used);
            missing.removeAll(keys(locale));
            assertEquals(Set.of(), missing, locale);
        }
    }
}
