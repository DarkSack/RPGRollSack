package com.sack.rpgroll.mobs.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.reskin.EntityReskin;
import com.sack.rpgroll.mobs.condition.MobConditionEvaluator;
import com.sack.rpgroll.mobs.core.LootScope;
import com.sack.rpgroll.mobs.core.LootType;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobFiles;
import com.sack.rpgroll.mobs.core.MobLootEntry;
import com.sack.rpgroll.mobs.core.MobSkin;
import com.sack.rpgroll.mobs.core.MobWeakness;
import com.sack.rpgroll.mobs.core.MobWeaknessType;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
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

    /** El id de una criatura es también el nombre de su archivo. */
    public static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return check(line, id, MobFiles.isId(id));
    }

    public static String text(String line) {
        return check(line, line.trim(), !line.isBlank());
    }

    /** Para lo que se puede quitar: vacío es null. */
    public static <T> Function<String, T> orNull(Function<String, T> parser) {
        return line -> line.isBlank() ? null : parser.apply(line);
    }

    /** Un ser vivo que se pueda hacer aparecer: con otro, la criatura no salía nunca. */
    public static String entity(String line) {
        EntityType type = constant(EntityType.class, line);
        return check(line, type.name(), type.isAlive() && type.isSpawnable());
    }

    /** Un color de Minecraft o {@code #RRGGBB}: con otro, el nombre salía en blanco. */
    public static String color(String line) {
        String color = line.trim().toLowerCase(Locale.ROOT);
        return check(line, color, NamedTextColor.NAMES.value(color) != null || color.matches("#[0-9a-f]{6}"));
    }

    public static <E extends Enum<E>> Function<String, String> nameOf(Class<E> type) {
        return line -> constant(type, line).name();
    }

    /** Las que piden datos (un color, un bloque…) no se dibujan. */
    public static String particle(String line) {
        Particle particle = constant(Particle.class, line);
        return check(line, particle.name(), particle.getDataType() == Void.class);
    }

    /** Un id de RPGRoll-Items o un material: {@code exists} lo comprueba. */
    public static Function<String, String> itemReference(Predicate<String> exists) {
        return line -> check(line, line.trim(), !line.isBlank() && exists.test(line.trim()));
    }

    /** {@code clave número}, como «magic_damage 15». */
    public static Map.Entry<String, Double> amount(String line) {
        String[] parts = split(line, 2);
        return Map.entry(key(parts[0].toLowerCase(Locale.ROOT)), decimal(parts[1]));
    }

    /** {@code clave valor}; el valor puede llevar espacios. */
    public static Map.Entry<String, String> entry(String line) {
        String[] parts = line.trim().split("\\s+", 2);
        check(line, line, parts.length == 2);
        return Map.entry(key(parts[0]), parts[1]);
    }

    /** {@code TIPO clave porcentaje}, como «ELEMENT fire 50». */
    public static MobWeakness weakness(String line) {
        String[] parts = split(line, 3);
        return new MobWeakness(constant(MobWeaknessType.class, parts[0]), parts[1], decimal(parts[2]));
    }

    /** {@code TIPO referencia min max probabilidad nivel ámbito}; la referencia de un comando lleva espacios. */
    public static MobLootEntry loot(String line, Predicate<String> isItem) {
        List<String> parts = List.of(line.trim().split("\\s+"));
        check(line, line, parts.size() >= 7);
        int numbers = parts.size() - 5;
        LootType type = constant(LootType.class, parts.getFirst());
        String reference = String.join(" ", parts.subList(1, numbers));
        if (type == LootType.MONEY || type == LootType.EXPERIENCE) {
            reference = reference.equals("-") ? null : reference;
        } else {
            check(reference, reference, !reference.equals("-") && (type != LootType.ITEM || isItem.test(reference)));
        }
        int min = integer(parts.get(numbers), 1, Integer.MAX_VALUE);
        int max = integer(parts.get(numbers + 1), min, Integer.MAX_VALUE);
        double chance = decimal(parts.get(numbers + 2));
        check(parts.get(numbers + 2), chance, chance > 0 && chance <= 100);
        return new MobLootEntry(type, reference, min, max, chance,
                integer(parts.get(numbers + 3), 0, Integer.MAX_VALUE),
                constant(LootScope.class, parts.get(numbers + 4)));
    }

    /** {@code TIPO clave=valor clave2=valor2}. Una palabra sin «=» sigue el valor anterior: antes se perdía. */
    public static MobAction action(String line, Predicate<String> isType) {
        String[] words = line.trim().split("\\s+");
        String type = words[0].toUpperCase(Locale.ROOT);
        check(words[0], type, isType.test(type));
        Map<String, String> params = new LinkedHashMap<>();
        String last = null;
        for (String word : Arrays.asList(words).subList(1, words.length)) {
            int equals = word.indexOf('=');
            if (equals > 0) {
                last = word.substring(0, equals);
                params.put(last, word.substring(equals + 1));
            } else {
                check(word, word, last != null);
                params.merge(last, word, (value, more) -> value + " " + more);
            }
        }
        return new MobAction(type, params);
    }

    /** Separadas por «;». Una mal escrita no se cumple nunca, así que la habilidad no saldría. */
    public static List<String> conditions(String line) {
        List<String> conditions = Arrays.stream(line.split(";")).map(String::trim).filter(c -> !c.isEmpty()).toList();
        conditions.forEach(c -> check(c, c, MobConditionEvaluator.isValid(c)));
        return conditions;
    }

    /** {@code desde-hasta}, de 0 a 23; puede pasar de la medianoche. */
    public static int[] hours(String line) {
        String[] parts = line.split("-");
        check(line, line, parts.length == 2);
        return new int[] {integer(parts[0], 0, 23), integer(parts[1], 0, 23)};
    }

    /** {@code x,y,z}. */
    public static String point(String line) {
        String[] parts = line.split(",", -1);
        check(line, line, parts.length == 3);
        for (String part : parts) {
            decimal(part);
        }
        return line.trim();
    }

    /** {@code id material [custom-model-data] [peso]}. */
    public static MobSkin skin(String line, Predicate<Material> isItem) {
        String[] parts = line.trim().split("\\s+");
        check(line, line, parts.length >= 2 && parts.length <= 4);
        Material material = constant(Material.class, parts[1]);
        check(parts[1], material, isItem.test(material));
        int model = parts.length > 2 ? integer(parts[2], 0, Integer.MAX_VALUE) : 0;
        double weight = parts.length > 3 ? decimal(parts[3]) : 1;
        check(line, weight, weight > 0);
        return new MobSkin(parts[0], new EntityReskin(material.name(), model, 1.0, 0.0), weight);
    }

    /** {@code value + step} sin la cola binaria: 0.1 tres veces daba 0.30000000000000004. */
    public static double step(double value, double step) {
        return BigDecimal.valueOf(value).add(BigDecimal.valueOf(step)).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private static String[] split(String line, int count) {
        String[] parts = line.trim().split("\\s+");
        return check(line, parts, parts.length == count);
    }

    /** Un punto partiría la clave del YAML en dos. */
    private static String key(String key) {
        return check(key, key, !key.isEmpty() && !key.contains("."));
    }

    private static int integer(String text, int min, int max) {
        try {
            int value = Integer.parseInt(text.trim());
            return check(text, value, value >= min && value <= max);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(text);
        }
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

    public static <E extends Enum<E>> E constant(Class<E> type, String text) {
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
