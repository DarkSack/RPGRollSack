package com.sack.rpgroll.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sack.rpgroll.combat.gui.CombatText;
import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryTree;
import com.sack.rpgroll.combat.model.AttackKind;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
        List<Path> files = new ArrayList<>(Stream.of("CombatPlugin.java", "command/CombatCommand.java",
                "engine/CombatEngine.java", "weapon/WeaponItems.java", "defense/DefenseService.java",
                "command/MasteryCommand.java", "mastery/MasteryService.java").map(root::resolve).toList());
        try (Stream<Path> menus = Files.list(root.resolve("gui"))) {
            files.addAll(menus.toList());
        }
        for (Path file : files) {
            code.append(Files.readString(file));
        }
        Set<String> used = find("\"(general|usage|weapons|family|give|inspect|debug|stamina|item|defense|mastery|technique|gui)(\\.[a-z_]+)+\"",
                code.toString()).stream().map(k -> k.replace("\"", "")).filter(k -> !k.endsWith(".yml"))
                .collect(Collectors.toCollection(TreeSet::new));
        // Los grupos («mastery.node_name») se completan abajo con el id de cada nodo o rama.
        used.removeAll(Set.of("mastery.node_name", "mastery.branch_name"));
        Stream.of(CombatText.Move.values()).map(m -> "moves." + m.name().toLowerCase(Locale.ROOT)).forEach(m ->
                used.addAll(List.of(m + ".name", m + ".how", m + ".what")));
        Stream.of(AttackKind.values()).forEach(k -> used.add("enum.AttackKind." + k));
        // Claves armadas en CombatText con el id del nodo, la rama, el resultado o el bono.
        YamlConfiguration tree = YamlConfiguration.loadConfiguration(new File("src/main/resources/mastery.yml"));
        ConfigurationSection nodes = tree.getConfigurationSection("tree");
        for (String node : nodes.getKeys(false)) {
            used.add("mastery.node_name." + node);
            used.add("mastery.branch_name." + nodes.getString(node + ".branch"));
        }
        Stream.of(MasteryTree.Check.values()).filter(c -> c != MasteryTree.Check.OK)
                .forEach(c -> used.add("mastery.check." + c.name().toLowerCase(Locale.ROOT)));
        Stream.of(Bonus.values()).forEach(b -> used.add("mastery.bonus." + b.name().toLowerCase(Locale.ROOT)));
        assertEquals(keys(lang("es")), used);
    }
}
