package com.sack.rpgroll.cooking;

import com.sack.rpgroll.cooking.crop.Climate;
import com.sack.rpgroll.cooking.crop.Season;
import com.sack.rpgroll.cooking.crop.Soil;
import com.sack.rpgroll.cooking.gui.BookMenu;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Specialty;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import com.sack.rpgroll.cooking.nutrition.NutritionRules;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.station.StationLogic;
import com.sack.rpgroll.cooking.station.StationState;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LangKeysTest {

    private static final String KEY = "\"(general|station|amount|hub|book|recipe|steps|admin|problems|command|crop|crops|plant|greenhouse|nutrition|served|fresh|chef|quality|bag|pantry|kitchen|chain|restaurant|contest)\\.[a-z_.]*[a-z_]\"";

    /** Los motivos que ponen el lector y el validador del contenido. */
    private static final List<String> PROBLEMS = List.of("id", "duplicate", "section", "yaml", "kind", "utensil", "item_numbers",
            "vessel", "station", "liquid", "ingredients", "amount", "ticks", "heat", "byproduct", "output", "tag", "missing", "cycle",
            "orphan",
            "craft", "material", "gain", "crop", "seed", "climate", "nutrition", "effect", "effect_value", "vanilla_foods", "tag_default",
            "specialty", "unlock", "challenge", "cross");

    private static YamlConfiguration lang(String locale) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + locale + ".yml"));
    }

    private static Set<String> keys(YamlConfiguration c) {
        return c.getKeys(true).stream().filter(c::isString).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> find(String pattern, String text) {
        return Pattern.compile(pattern).matcher(text).results().map(MatchResult::group).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void sameKeysAndPlaceholders() {
        YamlConfiguration es = lang("es");
        for (String locale : List.of("en", "pt_BR")) {
            YamlConfiguration other = lang(locale);
            assertEquals(keys(es), keys(other), locale);
            for (String key : keys(es)) {
                assertEquals(find("\\{\\w+}", es.getString(key)), find("\\{\\w+}", other.getString(key)), locale + " " + key);
            }
        }
    }

    @Test
    void everyKeyExistsAndNoneIsLeftOver() throws Exception {
        StringBuilder code = new StringBuilder();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                code.append(Files.readString(file));
            }
        }
        Set<String> used = find(KEY, code.toString()).stream().map(k -> k.replace("\"", "")).collect(Collectors.toCollection(TreeSet::new));
        used.removeAll(Set.of("crops.look", "served.enabled", "served.eat")); // son de config.yml
        used.removeIf(k -> k.startsWith("crops.advanced."));
        used.remove("nutrition.yml");
        for (Enum<?>[] all : List.of(Heat.values(), Climate.Heat.values(), Climate.Damp.values(), Season.values(), Soil.Level.values(), BookMenu.Section.values(), ItemKind.values(),
                Nutrient.values(), Quality.values(), Specialty.values(), NutritionRules.Level.values(),
                StationState.Access.values())) {
            for (Enum<?> value : all) {
                used.add("enum." + value.getDeclaringClass().getSimpleName() + "." + value.name());
            }
        }
        for (StationLogic.Wait wait : StationLogic.Wait.values()) {
            used.add("station.wait." + wait.name().toLowerCase(Locale.ROOT));
        }
        Bundled.get().crops().forEach(crop -> crop.source().chests().forEach(chest -> used.add("chest." + chest)));
        PROBLEMS.forEach(k -> used.add("problem." + k));
        assertEquals(keys(lang("es")), used);
    }
}
