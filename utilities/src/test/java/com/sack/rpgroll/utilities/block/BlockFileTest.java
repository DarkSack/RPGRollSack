package com.sack.rpgroll.utilities.block;

import com.sack.rpgroll.utilities.recipe.RecipesConfig;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Machine;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Source;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BlockFileTest {
    /** Como el blocks/crusher.yml de Machines, con tres recetas. */
    static final String CRUSHER = """
            type: machine
            tier: 2
            name: {es: Trituradora, en: Crusher, pt_BR: Triturador}
            slots: {inputs: 3, outputs: 6, one_per_ingredient: false}
            craft: {tier: 2, ingredients: {casing_industrial: 1, motor: 1, gear: 4, FLINT: 4, circuit_basic: 1}}
            ticks: 100
            energy: 2000
            recipes:
              raw_iron: {ingredients: {RAW_IRON: 1}, output: dust_iron, amount: 2}
              iron_ingot: {ingredients: {IRON_INGOT: 1}, output: dust_iron, ticks: 50}
              coal: {ingredients: {COAL: 1}, output: dust_coal, energy: 900}
            """;

    static YamlConfiguration yaml(String text) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(e);
        }
        return y;
    }

    private static String reason(String text) {
        BlockFile.Result r = BlockFile.parse("x", yaml(text));
        assertNull(r.def(), text);
        return r.reason();
    }

    @Test void crusherFileParses() {
        BlockFile.Result r = BlockFile.parse("crusher", yaml(CRUSHER));
        assertNull(r.reason());
        BlockDef d = r.def();
        assertEquals("crusher", d.id());
        assertEquals("machine", d.type());
        assertTrue(d.enabled());
        assertEquals(2, d.tier());
        assertEquals(3, d.inputs());
        assertEquals(6, d.outputs());
        assertFalse(d.onePerIngredient());
        assertEquals(Map.of("es", "Trituradora", "en", "Crusher", "pt_BR", "Triturador"), d.names());
    }

    @Test void eachReasonInOrder() {
        String ok = "type: machine\ntier: 1\nslots: {inputs: 1}\n";
        assertEquals("id", BlockFile.parse("Bad-Id", yaml(ok)).reason());
        assertEquals("type", reason("tier: 1\nslots: {inputs: 1}\n"));
        assertEquals("type", reason("type: tank\ntier: 2\nslots: {inputs: 1}\n"));
        assertEquals("type", reason("type: tank\ntier: 9\n")); // el tipo va antes que el nivel
        assertEquals("tier", reason("type: machine\nslots: {inputs: 1}\n"));
        assertEquals("tier", reason("type: machine\ntier: 4\nslots: {inputs: 1}\n"));
        assertEquals("tier", reason("type: machine\ntier: 1.5\nslots: {inputs: 1}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {outputs: 2}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 7}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 1, outputs: 0}\n"));
        assertEquals("slots", reason("type: machine\ntier: 1\nslots: {inputs: 1, one_per_ingredient: si}\n"));
        assertEquals("name", reason(ok + "name: Trituradora\n"));
        assertEquals("name", reason(ok + "name: {es: [a, b]}\n"));
        assertEquals("model", reason(ok + "model: sin_namespace\n"));
        assertEquals("model", reason(ok + "model_on: 'Mal:Modelo'\n"));
        assertEquals("menu", reason(ok + "menu: 'machine-x'\n"));
        assertEquals("craft", reason(ok + "craft: 3\n"));
        assertEquals("enabled", reason(ok + "enabled: quizas\n"));
        assertNotNull(BlockFile.parse("x", yaml(ok)).def());
    }

    @Test void missingOptionalFieldsAreNull() {
        BlockDef d = BlockFile.parse("x", yaml("type: machine\ntier: 1\nslots: {inputs: 2}\n")).def();
        assertNull(d.model());
        assertNull(d.modelOn());
        assertNull(d.menu());
        assertTrue(d.enabled());
        assertEquals(Map.of(), d.names());
        BlockDef off = BlockFile.parse("x", yaml("type: machine\nenabled: false\ntier: 1\nslots: {inputs: 2}\n"
                + "model: 'my_pack:thing'\nmodel_on: 'my_pack:thing/on'\nmenu: machine_crusher\n")).def();
        assertFalse(off.enabled());
        assertEquals("my_pack:thing", off.model());
        assertEquals("my_pack:thing/on", off.modelOn());
        assertEquals("machine_crusher", off.menu());
    }

    @Test void recipeSectionMatchesTheOldFormat() {
        BlockDef d = BlockFile.parse("crusher", yaml(CRUSHER)).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 1.0, 1.0);
        ConfigurationSection m = s.getConfigurationSection("machines.crusher");
        assertEquals(Set.of("ticks", "energy", "recipes"), m.getKeys(false));
        assertEquals(100, m.getInt("ticks"));
        assertEquals(2000, m.getInt("energy"));
        assertEquals(Set.of("raw_iron", "iron_ingot", "coal"), m.getConfigurationSection("recipes").getKeys(false));
        assertEquals(2, m.getInt("recipes.raw_iron.amount"));
        assertEquals("dust_iron", m.getString("recipes.raw_iron.output"));
        assertEquals(1, m.getInt("recipes.raw_iron.ingredients.RAW_IRON"));
        assertEquals(4, s.getInt("recipes.crusher.ingredients.gear"));
        assertEquals(2, s.getInt("recipes.crusher.tier"));
        // Sin craft no hay sección recipes; con import se copia
        BlockDef bare = BlockFile.parse("f", yaml("type: machine\ntier: 1\nslots: {inputs: 1}\nticks: 100\nenergy: 1000\n"
                + "import: smelting\n")).def();
        YamlConfiguration b = BlockFile.recipeSection(bare, 1.0, 1.0);
        assertFalse(b.contains("recipes"));
        assertEquals("smelting", b.getString("machines.f.import"));
    }

    @Test void multipliersAreApplied() {
        BlockDef d = BlockFile.parse("crusher", yaml(CRUSHER)).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 0.75, 1.5);
        assertEquals(150, s.getInt("machines.crusher.ticks"));
        assertEquals(1500, s.getInt("machines.crusher.energy"));
        assertEquals(75, s.getInt("machines.crusher.recipes.iron_ingot.ticks"));
        assertEquals(675, s.getInt("machines.crusher.recipes.coal.energy"));
        assertFalse(s.contains("machines.crusher.recipes.raw_iron.ticks"));
        assertEquals(667, BlockFile.recipeSection(d, 0.3333, 1.0).getInt("machines.crusher.energy"));
        // Un valor que no es número llega tal cual, para que RecipesConfig dé su motivo
        BlockDef bad = BlockFile.parse("b", yaml("type: machine\ntier: 1\nslots: {inputs: 1}\nticks: mucho\n")).def();
        assertEquals("mucho", BlockFile.recipeSection(bad, 2.0, 2.0).getString("machines.b.ticks"));
    }

    @Test void multiplierOutOfRangeSkipsTheRecipe() {
        BlockDef d = BlockFile.parse("crusher", yaml(CRUSHER)).def();
        YamlConfiguration s = BlockFile.recipeSection(d, 1.0, 0.01);
        Set<String> ids = Set.of("dust_iron", "dust_coal");
        RecipesConfig c = RecipesConfig.load(List.of(new Source("Machines/blocks/crusher.yml", s)), ids::contains,
                id -> true, Set.of(), t -> 1_000_000L, m -> true,
                id -> id.equals("crusher") ? Optional.of(new Machine(2, 3, 100_000L)) : Optional.empty(), Map.of(), List.of());
        assertTrue(c.problems().contains(new Problem("Machines/blocks/crusher.yml", "crusher/raw_iron", "ticks")),
                c.problems().toString());
    }

    @Test void badMultiplierFallsBackToOne() {
        for (Object raw : new Object[] {0, -1, "x", Double.NaN, Double.POSITIVE_INFINITY}) {
            List<String> warns = new ArrayList<>();
            assertEquals(1.0, BlockFile.multiplier(raw, warns::add), String.valueOf(raw));
            assertEquals(1, warns.size(), String.valueOf(raw));
        }
        List<String> warns = new ArrayList<>();
        assertEquals(2.0, BlockFile.multiplier(2, warns::add));
        assertEquals(1.0, BlockFile.multiplier(null, warns::add)); // ausente: sin aviso
        assertEquals(List.of(), warns);
    }
}
