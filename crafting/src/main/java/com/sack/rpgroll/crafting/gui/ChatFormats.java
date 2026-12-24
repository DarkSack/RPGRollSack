package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.crafting.DefinitionFiles;
import com.sack.rpgroll.crafting.condition.ConditionType;
import com.sack.rpgroll.crafting.condition.RecipeCondition;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.ingredient.IngredientType;
import com.sack.rpgroll.crafting.quality.CraftQuality;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Lo que se escribe por chat en los editores. Lo que no se entiende lanza {@link IllegalArgumentException}. */
final class ChatFormats {

    /** Lo que cabe en una pila: con más, el servidor no puede guardar el ítem. */
    static final int MAX_AMOUNT = 64;

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "gui.common.not_valid", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return check(line, id, DefinitionFiles.isId(id));
    }

    /** El id de una receta del juego, que solo admite letras inglesas. */
    static String recipeKey(String line) {
        String id = id(line);
        return check(line, id, id.matches("[a-z0-9_-]+"));
    }

    static String text(String line) {
        return check(line, line.trim(), !line.isBlank());
    }

    /** El id de algo que ya existe. Antes se guardaba cualquiera, y la receta no salía en ninguna estación. */
    static String known(String line, Predicate<String> exists) {
        String id = line.trim();
        return exists.test(id) ? id : check(line, id.toLowerCase(Locale.ROOT), exists.test(id.toLowerCase(Locale.ROOT)));
    }

    /** El nombre de un material que cumple {@code valid}: que sea un ítem, que sea un bloque. */
    static String material(String line, Predicate<Material> valid) {
        Material material = constant(Material.class, line);
        return check(line, material.name(), valid.test(material));
    }

    static List<String> materials(String line, Predicate<Material> isItem) {
        return line.isBlank() ? List.of()
                : Arrays.stream(line.split(",", -1)).map(name -> material(name, isItem)).toList();
    }

    /** Las filas de una receta con forma: «III,IWI,_I_». El chat recorta los espacios, así que un hueco es «_». */
    static List<String> shape(String line) {
        if (line.isBlank()) {
            return List.of();
        }
        List<String> rows = Arrays.stream(line.replace('_', ' ').split(",", -1)).toList();
        int width = rows.stream().mapToInt(String::length).max().orElse(0);
        check(line, line, rows.size() <= 3 && width <= 3 && rows.stream().anyMatch(row -> !row.isBlank()));
        return rows.stream().map(row -> row + " ".repeat(width - row.length())).toList();
    }

    /** «I=IRON_INGOT,W=OAK_PLANKS». Un par mal escrito se perdía sin avisar. */
    static Map<String, String> key(String line, Predicate<Material> isItem) {
        Map<String, String> key = new LinkedHashMap<>();
        for (String entry : line.isBlank() ? new String[0] : line.split(",", -1)) {
            String[] pair = entry.trim().split("\\s*=\\s*", 2);
            // El punto partiría la clave del YAML en dos, y «_» es un hueco.
            check(entry, entry, pair.length == 2 && pair[0].length() == 1 && !pair[0].equals(".") && !pair[0].equals("_"));
            key.put(pair[0], material(pair[1], isItem));
        }
        return key;
    }

    /** {@code TIPO VALOR CANTIDAD [CALIDAD]}, o {@code ANY CANTIDAD [CALIDAD]}. */
    static IngredientSpec ingredient(String line, Predicate<Material> isItem, Predicate<String> isTag) {
        List<String> words = words(line);
        IngredientType type = constant(IngredientType.class, words.getFirst());
        int amountAt = type == IngredientType.ANY ? 1 : 2;
        check(line, line, words.size() == amountAt + 1 || words.size() == amountAt + 2);
        String value = switch (type) {
            case ANY -> null;
            case MATERIAL -> material(words.get(1), isItem);
            case TAG -> check(words.get(1), words.get(1).toLowerCase(Locale.ROOT),
                    isTag.test(words.get(1).toLowerCase(Locale.ROOT)));
            case ITEM_ID -> words.get(1);
        };
        int amount = whole(words.get(amountAt));
        check(words.get(amountAt), amount, amount >= 1);
        return new IngredientSpec(type, value, amount, words.size() == amountAt + 1 ? null
                : constant(CraftQuality.class, words.get(amountAt + 1)).name());
    }

    /** {@code TIPO [valor] [mínimo]}. Una condición sin su valor hacía fallar la receta entera al comprobarla. */
    static RecipeCondition condition(String line, Predicate<String> isBiome) {
        List<String> words = words(line);
        ConditionType type = constant(ConditionType.class, words.getFirst());
        String rest = String.join(" ", words.subList(1, words.size()));
        return switch (type) {
            case GUILD_MEMBER -> new RecipeCondition(type, check(line, null, rest.isEmpty()), 0);
            case LEVEL_MIN -> new RecipeCondition(type, null, check(rest, whole(rest), whole(rest) >= 0));
            case JOB_MIN -> {
                check(line, line, words.size() == 2 || words.size() == 3);
                int level = words.size() == 3 ? whole(words.get(2)) : 0;
                yield new RecipeCondition(type, words.get(1), check(rest, level, level >= 0));
            }
            case HOUR_RANGE -> new RecipeCondition(type, check(line, rest,
                    rest.matches("([01]?\\d|2[0-4])-([01]?\\d|2[0-4])")), 0);
            case WEATHER -> new RecipeCondition(type, check(line, rest.toUpperCase(Locale.ROOT),
                    List.of("CLEAR", "RAIN", "THUNDER").contains(rest.toUpperCase(Locale.ROOT))), 0);
            case BIOME -> new RecipeCondition(type, check(line, rest.toUpperCase(Locale.ROOT),
                    !rest.isEmpty() && isBiome.test(rest.toUpperCase(Locale.ROOT))), 0);
            case RACE, CLASS, PERMISSION, WORLD, SEASON -> new RecipeCondition(type, check(line, rest, !rest.isEmpty()), 0);
        };
    }

    /** {@code value + step} sin la cola binaria: 0.05 tres veces daba 0.15000000000000002. */
    static double step(double value, double step) {
        return BigDecimal.valueOf(value).add(BigDecimal.valueOf(step)).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private static List<String> words(String line) {
        return new ArrayList<>(List.of(line.trim().split("\\s+")));
    }

    private static int whole(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text);
        }
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String text) {
        try {
            return Enum.valueOf(type, text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(text);
        }
    }

    private static <T> T check(String written, T value, boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException(written);
        }
        return value;
    }
}
