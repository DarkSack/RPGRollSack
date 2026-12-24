package com.sack.rpgroll.enchantments.core;

import com.sack.rpgroll.enchantments.condition.Formula;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Los encantamientos que trae el jar: que se lean enteros. El parser descarta
 * en silencio un trigger o un efecto mal escrito, y un encantamiento sin su
 * efecto no avisa de nada en el juego: solo no hace nada.
 */
class BundledEnchantmentsTest {

    /** Los parámetros que son nombres o textos, no números. */
    private static final Set<String> TEXT_PARAMS = Set.of("potion", "particle", "sound", "attribute", "entity",
            "material", "projectile", "operation", "apply-to", "to", "value", "subtitle", "name", "effect-id",
            "effects", "conditions", "leaves", "replant", "ambient", "particles", "break-blocks", "damage-blocks",
            "gravity", "fire", "glowing");

    private final EnchantmentParser parser = new EnchantmentParser();

    private CustomEnchantment load(String id) throws Exception {

        var stream = getClass().getResourceAsStream("/enchantments/" + id + ".yml");
        assertNotNull(stream, "falta enchantments/" + id + ".yml");

        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return parser.parse(YamlConfiguration.loadConfiguration(reader));
        }
    }

    static Stream<String> bundled() throws Exception {
        try (var files = Files.list(Path.of("src/main/resources/enchantments"))) {
            return files.map(file -> file.getFileName().toString().replace(".yml", "")).sorted().toList().stream();
        }
    }

    private static YamlConfiguration yaml(String id) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/enchantments/" + id + ".yml"));
    }

    @ParameterizedTest
    @MethodSource("bundled")
    void everyBundledEnchantmentIsWellWritten(String id) throws Exception {

        assertEquals(List.of(), EnchantmentParser.problems(yaml(id)));

        CustomEnchantment enchantment = load(id);

        if (!id.startsWith("_")) {
            assertEquals(id, enchantment.id());
        }

        assertFalse(enchantment.categories().isEmpty(), "sin categorías");
        assertFalse(enchantment.extras().description().isEmpty(), "sin descripción");

        for (Ability ability : enchantment.allAbilities()) {

            assertFalse(ability.triggers().isEmpty(), "sin triggers");

            for (int level = 1; level <= enchantment.maxLevel(); level++) {

                var data = enchantment.dataFor(level);
                double current = level;
                Function<String, Double> values = name -> name.equals("level") ? Double.valueOf(current)
                        : name.startsWith("target.") || name.startsWith("player.") ? Double.valueOf(10)
                        : data.get(name);

                assertTrue(Formula.eval(ability.chance(), values) > 0, "probabilidad en el nivel " + level);
                assertTrue(Formula.eval(ability.cooldown(), values) >= 0, "recarga en el nivel " + level);

                for (EnchantEffect effect : ability.effects()) {
                    effect.params().forEach((key, value) -> {
                        if (!TEXT_PARAMS.contains(key)) {
                            assertTrue(Double.isFinite(Formula.eval(value, values)), key + ": " + value);
                        }
                    });
                }
            }
        }
    }

    /** Los packs temáticos usan el formato de antes: tienen que seguir leyéndose igual. */
    @Test
    void packEnchantmentsStillParse() throws Exception {
        try (var files = Files.walk(Path.of("../packs"))) {
            List<Path> found = files.filter(f -> f.toString().endsWith(".yml")
                    && f.getParent().endsWith(Path.of("RPGRoll-Enchantments", "enchantments"))).toList();
            assertFalse(found.isEmpty());
            for (Path file : found) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
                assertEquals(List.of(), EnchantmentParser.problems(yaml), file.toString());
                assertFalse(parser.parse(yaml).allAbilities().isEmpty(), file.toString());
            }
        }
    }

    /** Los nombres del juego se resuelven al dispararse: mal escritos, el efecto solo avisa en consola. */
    @ParameterizedTest
    @MethodSource("bundled")
    void everyGameNameExists(String id) throws Exception {

        for (Ability ability : load(id).allAbilities()) {
            for (EnchantEffect effect : ability.effects()) {
                exists(PotionEffectType.class, effect.param("potion", null));
                exists(Particle.class, effect.param("particle", null));
                exists(Sound.class, effect.param("sound", null));
                exists(Attribute.class, effect.param("attribute", null));
                exists(EntityType.class, effect.param("entity", null));
                exists(Material.class, effect.param("material", null));
            }
        }
    }

    private static void exists(Class<?> type, String name) throws NoSuchFieldException {
        if (name != null) {
            type.getField(name.toUpperCase(Locale.ROOT));
        }
    }

    @Test
    void toolEnchantmentsUseTheirNewEffects() throws Exception {
        assertEquals(EnchantEffectType.VEIN_MINE, load("veinminer").effects().get(0).type());
        assertEquals(EnchantEffectType.TREE_FELL, load("timber").effects().get(0).type());
        assertEquals(EnchantEffectType.AUTO_SMELT, load("autosmelt").effects().get(0).type());
        assertEquals(Set.of(Trigger.BLOCK_INTERACT, Trigger.BLOCK_BREAK), load("tiller").triggers());
        assertEquals(Set.of(Trigger.EXP_PICKUP), load("advanced_mending").triggers());
        assertEquals(Set.of(Trigger.SHIELD_DISABLE), load("shield_temper").triggers());
    }

    @Test
    void newCategoriesMatchOnlyTheirTool() {
        assertTrue(EnchantCategory.PICKAXE.matches(Material.DIAMOND_PICKAXE));
        assertFalse(EnchantCategory.AXE.matches(Material.DIAMOND_PICKAXE));
        assertTrue(EnchantCategory.AXE.matches(Material.NETHERITE_AXE));
        assertTrue(EnchantCategory.HOE.matches(Material.IRON_HOE));
        assertTrue(EnchantCategory.SHOVEL.matches(Material.WOODEN_SHOVEL));
        assertTrue(EnchantCategory.SWORD.matches(Material.GOLDEN_SWORD));
        assertFalse(EnchantCategory.SWORD.matches(Material.GOLDEN_AXE));
        assertTrue(EnchantCategory.SHIELD.matches(Material.SHIELD));
        assertFalse(EnchantCategory.SHIELD.matches(Material.IRON_CHESTPLATE));
    }

}
