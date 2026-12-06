package com.sack.rpgroll.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.model.AttackKind;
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

    /** Solo el código que habla con el jugador: los parsers usan claves de config con la misma forma. */
    @Test
    void everyKeyTheCodeUsesExistsAndNoneIsLeftOver() throws Exception {
        Path root = Path.of("src/main/java/com/sack/rpgroll/combat");
        StringBuilder code = new StringBuilder();
        for (String file : List.of("CombatPlugin.java", "command/CombatCommand.java", "engine/CombatEngine.java",
                "weapon/WeaponItems.java", "defense/DefenseService.java")) {
            code.append(Files.readString(root.resolve(file)));
        }
        Set<String> used = find("\"(general|usage|weapons|family|give|inspect|debug|stamina|item|defense)\\.[a-z_]+\"",
                code.toString()).stream().map(k -> k.replace("\"", "")).filter(k -> !k.endsWith(".yml"))
                .collect(Collectors.toCollection(TreeSet::new));
        used.add("controls");
        Stream.of(AttackKind.values()).forEach(k -> used.add("enum.AttackKind." + k));
        assertEquals(keys(lang("es")), used);
    }
}
