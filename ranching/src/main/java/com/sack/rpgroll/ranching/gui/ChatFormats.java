package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.ranching.core.DefinitionFiles;
import com.sack.rpgroll.ranching.core.genetics.GeneMutation;
import com.sack.rpgroll.ranching.core.genetics.MutationEffectType;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Lo que se escribe por chat en los editores. Lo que no se entiende lanza {@link IllegalArgumentException}. */
final class ChatFormats {

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "gui.editor.not_valid", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return check(line, id, DefinitionFiles.isId(id));
    }

    static String text(String line) {
        return check(line, line.trim(), !line.isBlank());
    }

    /** El id de algo que ya existe. Antes se guardaba cualquiera, y la raza o la vacuna se quedaban sin efecto. */
    static String known(String line, Predicate<String> exists) {
        String id = line.trim().toLowerCase(Locale.ROOT);
        return check(line, id, exists.test(id));
    }

    static Set<String> knownList(String line, Predicate<String> exists) {
        Set<String> ids = tags(line);
        ids.forEach(id -> known(id, exists));
        return ids;
    }

    /** Palabras separadas por comas, en minúsculas. */
    static Set<String> tags(String line) {
        Set<String> tags = new LinkedHashSet<>();
        for (String tag : line.split(",")) {
            if (!tag.isBlank()) {
                tags.add(tag.trim().toLowerCase(Locale.ROOT));
            }
        }
        return tags;
    }

    /** El nombre de un material; {@code isItem} dice si se puede llevar en la mano. */
    static String icon(String line, Predicate<Material> isItem) {
        Material material = constant(Material.class, line);
        return check(line, material.name(), isItem.test(material));
    }

    /** Un ser vivo que se pueda hacer aparecer: con otro, la especie salía como vaca. */
    static String entity(String line) {
        EntityType type = constant(EntityType.class, line);
        return check(line, type.name(), type.isAlive() && type.isSpawnable());
    }

    static int modelData(String line) {
        if (line.isBlank()) {
            return 0;
        }
        try {
            int value = Integer.parseInt(line.trim());
            return check(line, value, value >= 0);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(line);
        }
    }

    /** {@code producto=cantidad,producto2=cantidad}. Un trozo mal escrito se perdía sin avisar. */
    static Map<String, Double> production(String line) {
        Map<String, Double> production = new LinkedHashMap<>();
        for (String entry : tags(line)) {
            String[] pair = entry.split("=", 2);
            check(entry, entry, pair.length == 2);
            double amount = decimal(pair[1]);
            // El punto partiría la clave del YAML en dos.
            check(entry, entry, amount >= 0 && !pair[0].isBlank() && !pair[0].contains("."));
            production.put(pair[0].trim(), amount);
        }
        return production;
    }

    /** {@code id;nombre;TIPO;valor;chance}, con la chance de 0 a 1. */
    static GeneMutation mutation(String line) {
        List<String> parts = Arrays.stream(line.split(";", -1)).map(String::trim).toList();
        check(line, line, parts.size() == 5 && !parts.getFirst().isEmpty());
        double chance = decimal(parts.get(4));
        check(parts.get(4), chance, chance >= 0 && chance <= 1);
        return new GeneMutation(parts.get(0), parts.get(1), constant(MutationEffectType.class, parts.get(2)),
                decimal(parts.get(3)), chance);
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    static double step(double value, double step) {
        return BigDecimal.valueOf(value).add(BigDecimal.valueOf(step)).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    /** Sin «NaN» ni infinitos, que Java acepta como número. */
    private static double decimal(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            return check(text, value, Double.isFinite(value));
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
