package com.sack.rpgroll.traders;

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

class LangKeysTest {

    /** Prefijos de las claves de idioma; los parsers usan claves de config con otra forma. */
    static final String KEY = "\"(general|usage|shop|confirm|mailbox|hub|history|outcome|admin|trader|reputation|contract|board|catalog|compare|unlocked|talk|item|editor|monitor|event|stall)\\.(?!yml\")[a-z_.]*[a-z_]\"";

    private static YamlConfiguration lang(String locale) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
    }

    private static Set<String> keys(YamlConfiguration c) {
        return c.getKeys(true).stream().filter(c::isString).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> find(String pattern, String text) {
        return Pattern.compile(pattern).matcher(text).results().map(MatchResult::group)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void theThreeLanguagesHaveTheSameKeysAndPlaceholders() {
        YamlConfiguration es = lang("es");
        for (String locale : List.of("en", "pt_BR")) {
            YamlConfiguration other = lang(locale);
            assertEquals(keys(es), keys(other), locale);
            for (String key : keys(es)) {
                assertEquals(find("\\{\\w+}", es.getString(key)), find("\\{\\w+}", other.getString(key)),
                        locale + " " + key);
            }
        }
    }

    @Test
    void everyKeyTheCodeUsesExistsAndNoneIsLeftOver() throws Exception {
        StringBuilder code = new StringBuilder();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/traders"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                code.append(Files.readString(file));
            }
        }
        Set<String> used = find(KEY, code.toString()).stream().map(k -> k.replace("\"", ""))
                .collect(Collectors.toCollection(TreeSet::new));
        used.addAll(LangKeysExtra.KEYS);
        assertEquals(keys(lang("es")), used);
    }
}
