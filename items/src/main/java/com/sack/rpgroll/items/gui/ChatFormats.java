package com.sack.rpgroll.items.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.items.core.ArmorTrimDef;
import com.sack.rpgroll.items.core.ItemAction;
import com.sack.rpgroll.items.core.ItemEffectDef;
import com.sack.rpgroll.items.core.ItemFiles;
import com.sack.rpgroll.items.core.ItemSkin;
import com.sack.rpgroll.items.core.SocketDefinition;
import com.sack.rpgroll.util.DurationParser;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Lo que se escribe por chat en los editores. Lo que no se entiende lanza {@link IllegalArgumentException}. */
public final class ChatFormats {

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    public static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "editor.common.not_valid", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    public static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return check(line, id, ItemFiles.isId(id));
    }

    /** Lo escrito, o null si se vacía. «borrar» es lo que se escribía antes para eso. */
    public static String orNull(String line) {
        String text = line.trim();
        return text.isEmpty() || text.equalsIgnoreCase("borrar") ? null : text;
    }

    /** Lo que hay entre cada {@code separator}, sin espacios ni trozos vacíos. */
    public static List<String> list(String line, String separator) {
        return Arrays.stream(line.split(separator)).map(String::trim).filter(part -> !part.isEmpty()).toList();
    }

    public static int whole(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text);
        }
    }

    /** Sin «NaN» ni infinitos, que Java acepta como número. */
    public static double decimal(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            return check(text, value, Double.isFinite(value));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text);
        }
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    public static double step(double value, double step) {
        return BigDecimal.valueOf(value).add(BigDecimal.valueOf(step)).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    /** {@code <stat> <valor>}. */
    public static Map.Entry<String, Double> stat(String line) {
        String[] parts = parts(line, 2);
        return Map.entry(key(parts[0]).toLowerCase(Locale.ROOT), decimal(parts[1]));
    }

    /** {@code <id> <nivel>}; {@code known} dice si el encantamiento existe. */
    public static Map.Entry<String, Integer> enchantment(String line, Predicate<String> known) {
        String[] parts = parts(line, 2);
        int level = whole(parts[1]);
        // El parser los lee en mayúsculas: guardarlos de otra forma los repetía.
        return Map.entry(check(line, key(parts[0]).toUpperCase(Locale.ROOT), known.test(parts[0])),
                check(line, level, level >= 1 && level <= 255)); // el tope de Minecraft
    }

    /** {@code <poción> <amplificador> <sí|no>}. */
    public static ItemEffectDef effect(String line, Predicate<String> known) {
        String[] parts = parts(line, 3);
        int amplifier = whole(parts[1]);
        check(line, line, known.test(parts[0]) && amplifier >= 0 && amplifier <= 255);
        return new ItemEffectDef(parts[0].toUpperCase(Locale.ROOT), amplifier, yes(parts[2]));
    }

    private static boolean yes(String text) {
        return switch (text.toLowerCase(Locale.ROOT)) {
            case "si", "sí", "yes", "sim" -> true;
            case "no", "nao", "não" -> false;
            default -> throw new IllegalArgumentException(text);
        };
    }

    /** {@code <id> [tipos separados por coma]}; sin tipos, o con «cualquiera», acepta todas las gemas. */
    public static SocketDefinition socket(String line) {
        String[] parts = line.trim().split("\\s+", 2);
        boolean any = parts.length < 2 || List.of("cualquiera", "any", "qualquer")
                .contains(parts[1].trim().toLowerCase(Locale.ROOT));
        return new SocketDefinition(key(parts[0]), any ? List.of() : list(parts[1], ","));
    }

    /** {@code <id> <nombre con espacios> <material>}. */
    public static ItemSkin skin(String line, Predicate<Material> isItem) {
        String[] parts = line.trim().split("\\s+");
        check(line, line, parts.length >= 3);
        Material material = material(parts[parts.length - 1]);
        check(parts[parts.length - 1], material, isItem.test(material));
        return new ItemSkin(parts[0], String.join(" ", Arrays.copyOfRange(parts, 1, parts.length - 1)),
                material.name(), null);
    }

    static Material material(String text) {
        try {
            return Material.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(text);
        }
    }

    /** {@code <nivel> [costo]}. */
    public static Map.Entry<Integer, Double> upgrade(String line) {
        String[] parts = line.trim().split("\\s+");
        int level = whole(parts[0]);
        double cost = parts.length > 1 ? decimal(parts[1]) : 0;
        return Map.entry(check(line, level, level >= 1 && parts.length <= 2), check(line, cost, cost >= 0));
    }

    /**
     * {@code MATERIAL} o {@code item:<id>}. {@code known} recibe el id: todo iba a mayúsculas, así que un ingrediente
     * que fuera otro ítem no se podía escribir.
     */
    public static String ingredient(String text, Predicate<String> known) {
        String value = text.trim();
        if (value.regionMatches(true, 0, "item:", 0, 5)) {
            String id = value.substring(5).trim();
            return check(text, "item:" + id, known.test(id));
        }
        return material(value).name();
    }

    /** De 1 a 9 ingredientes separados por comas. */
    public static List<String> ingredients(String line, Predicate<String> known) {
        List<String> ingredients = list(line, ",").stream().map(part -> ingredient(part, known)).toList();
        return check(line, ingredients, !ingredients.isEmpty() && ingredients.size() <= 9);
    }

    /**
     * De 1 a 3 filas de 1 a 3 casillas, separadas por «|», con «_» en las vacías: Minecraft quita los espacios de los
     * extremos del chat y junta los demás, así que con espacios las filas llegaban de distinto largo y la receta no
     * se registraba.
     */
    public static List<String> shape(String line) {
        List<String> rows = Arrays.stream(line.trim().split("\\|", -1)).map(row -> row.trim().replace('_', ' '))
                .toList();
        int width = rows.getFirst().length();
        return check(line, rows, rows.size() <= 3 && width >= 1 && width <= 3 && !String.join("", rows).isBlank()
                && rows.stream().allMatch(row -> row.length() == width));
    }

    /** {@code letra=MATERIAL,letra2=item:<id>}: una por cada letra de {@code shape}, sin que falte ni sobre ninguna. */
    public static Map<String, String> shapeKey(String line, List<String> shape, Predicate<String> known) {
        Map<String, String> key = new HashMap<>();
        for (String part : list(line, ",")) {
            String[] pair = part.split("=", 2);
            check(part, part, pair.length == 2);
            key.put(pair[0].trim(), ingredient(pair[1], known));
        }
        List<String> letters = String.join("", shape).replace(" ", "").chars().distinct()
                .mapToObj(Character::toString).toList();
        return check(line, key, key.size() == letters.size() && key.keySet().containsAll(letters));
    }

    /** {@code <clave> <valor con espacios>}. */
    public static Map.Entry<String, String> data(String line) {
        String[] parts = line.trim().split("\\s+", 2);
        check(line, line, parts.length == 2);
        return Map.entry(key(parts[0]), parts[1]);
    }

    /**
     * {@code TIPO clave=valor clave2=valor2}. Un trozo sin «=» sigue el valor anterior: antes se perdía, y un mensaje
     * se quedaba en su primera palabra.
     */
    public static ItemAction action(String line, Predicate<String> known) {
        String[] tokens = line.trim().split("\\s+");
        String type = tokens[0].toUpperCase(Locale.ROOT);
        check(tokens[0], type, known.test(type));
        Map<String, String> params = new LinkedHashMap<>();
        String last = null;
        for (String token : Arrays.copyOfRange(tokens, 1, tokens.length)) {
            String[] pair = token.split("=", 2);
            if (pair.length == 2 && pair[0].matches("[\\w-]+")) {
                last = pair[0];
                params.put(last, pair[1]);
            } else {
                check(token, token, last != null);
                params.merge(last, token, (start, rest) -> start + " " + rest);
            }
        }
        return new ItemAction(type, params);
    }

    /** {@code 500ms}, {@code 10s}, {@code 2m}…; sin unidad, segundos. Lo que no se entendía quedaba en 0. */
    public static long cooldown(String line) {
        return DurationParser.parseMillis(check(line, line, line.trim().matches("(?i)\\d{1,9}\\s*(ms|s|m|h|d)?")));
    }

    /** {@code RRGGBB}, con o sin «#». Uno más largo rompía el ítem al crearlo. */
    public static String color(String line) {
        String color = orNull(line);
        return check(line, color, color == null || color.matches("#?[0-9a-fA-F]{6}"));
    }

    /** La textura en base64 que dan las webs de cabezas. */
    public static String texture(String line) {
        String texture = orNull(line);
        if (texture != null) {
            try {
                String json = new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8);
                check(line, json, json.contains("textures.minecraft.net"));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(line);
            }
        }
        return texture;
    }

    /** {@code <material> <patrón>}. */
    public static ArmorTrimDef trim(String line, Predicate<String> knownMaterial, Predicate<String> knownPattern) {
        if (orNull(line) == null) {
            return null;
        }
        String[] parts = parts(line, 2);
        check(line, line, knownMaterial.test(parts[0]) && knownPattern.test(parts[1]));
        return new ArmorTrimDef(parts[0].toUpperCase(Locale.ROOT), parts[1].toUpperCase(Locale.ROOT));
    }

    private static String[] parts(String line, int amount) {
        String[] parts = line.trim().split("\\s+");
        return check(line, parts, parts.length == amount);
    }

    /** Una clave del YAML: el punto la partiría en dos. */
    private static String key(String text) {
        return check(text, text, !text.isBlank() && !text.contains("."));
    }

    private static <T> T check(String written, T value, boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException(written);
        }
        return value;
    }
}
