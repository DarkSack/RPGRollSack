package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.seasons.core.ClimateProfile;
import com.sack.rpgroll.seasons.core.DurationUnit;
import com.sack.rpgroll.seasons.core.SeasonMobModifier;
import com.sack.rpgroll.seasons.core.SubSeason;
import com.sack.rpgroll.seasons.core.VegetationEffectType;
import com.sack.rpgroll.seasons.core.WorldEventComponent;
import com.sack.rpgroll.seasons.core.WorldEventComponentType;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Lo que se escribe por chat en los editores. Un valor que no se entiende es una {@link IllegalArgumentException} con
 * ese valor de mensaje: tomarlo por vacío borraba lo que había, y saltárselo no avisaba a nadie.
 */
final class ChatFormats {

    // Los lang/ de servidores que ya existen piden escribir una de estas palabras para dejar el campo vacío.
    private static final Set<String> NOTHING = Set.of("", "ninguno", "ninguna", "none", "nenhum", "nenhuma");
    private static final Set<String> CLIMATE_KEYS = Set.of("rain-chance", "storm-chance", "snow-chance", "fog-chance",
            "base-temperature", "temperature-variance", "wind-strength", "humidity", "heatwave-chance",
            "thunderstorm-chance");

    record Duration(int amount, DurationUnit unit) {
    }

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (IllegalArgumentException e) {
            lang.send(player, "gui.common.invalid_value", "value", e.getMessage());
            return;
        }
        action.accept(value);
    }

    /** Un id nuevo es también el nombre de su archivo: sin barras ni puntos, y sin «_» delante, que no se carga. */
    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*")) {
            throw new IllegalArgumentException(line);
        }
        return id;
    }

    /** El texto, o null si se deja vacío. */
    static String optional(String line) {
        String value = line.trim();
        return NOTHING.contains(value.toLowerCase(Locale.ROOT)) ? null : value;
    }

    /** Valores separados por comas; "" es la lista vacía. */
    static List<String> list(String line) {
        return Arrays.stream(line.split(",")).map(String::trim).filter(value -> !value.isEmpty()).toList();
    }

    static Set<String> tags(String line) {
        return new LinkedHashSet<>(list(line.toLowerCase(Locale.ROOT)));
    }

    /** clave=número, clave2=número2. */
    static Map<String, Double> numbers(String line) {
        Map<String, Double> result = new LinkedHashMap<>();
        for (String pair : list(line)) {
            String[] kv = pair.split("=", 2);
            if (kv.length != 2 || kv[0].isBlank()) {
                throw new IllegalArgumentException(pair);
            }
            result.put(kv[0].trim().toLowerCase(Locale.ROOT), number(kv[1]));
        }
        return result;
    }

    /** Cambia solo las claves escritas; las demás se quedan como en {@code old}. */
    static ClimateProfile climate(ClimateProfile old, String line) {
        Map<String, Double> values = numbers(line);
        for (String key : values.keySet()) {
            if (!CLIMATE_KEYS.contains(key)) {
                throw new IllegalArgumentException(key);
            }
        }
        return new ClimateProfile(
                values.getOrDefault("rain-chance", old.rainChance()),
                values.getOrDefault("storm-chance", old.stormChance()),
                values.getOrDefault("snow-chance", old.snowChance()),
                values.getOrDefault("fog-chance", old.fogChance()),
                values.getOrDefault("base-temperature", old.baseTemperature()),
                values.getOrDefault("temperature-variance", old.temperatureVariance()),
                values.getOrDefault("wind-strength", old.windStrength()),
                values.getOrDefault("humidity", old.humidity()),
                values.getOrDefault("heatwave-chance", old.heatwaveChance()),
                values.getOrDefault("thunderstorm-chance", old.thunderstormChance()));
    }

    /** CANTIDAD UNIDAD. */
    static Duration duration(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length != 2) {
            throw new IllegalArgumentException(line);
        }
        return new Duration(amount(parts[0]), constant(DurationUnit.class, parts[1]));
    }

    /** ID NOMBRE CANTIDAD UNIDAD [TEMPERATURA]; el nombre puede llevar espacios, así que se lee desde el final. */
    static SubSeason subSeason(String line) {
        String[] parts = line.trim().split("\\s+");
        int end = parts.length;
        Double temperature = null;
        if (end > 4 && parts[end - 1].matches("[-+]?\\d+(\\.\\d+)?")) {
            temperature = number(parts[--end]);
        }
        if (end < 4) {
            throw new IllegalArgumentException(line);
        }
        return new SubSeason(parts[0], String.join(" ", Arrays.copyOfRange(parts, 1, end - 2)), amount(parts[end - 2]),
                constant(DurationUnit.class, parts[end - 1]), temperature);
    }

    /** ID-DE-MOB CHANCE, de 0 a 1. */
    static SeasonMobModifier mobModifier(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length != 2) {
            throw new IllegalArgumentException(line);
        }
        double chance = number(parts[1]);
        if (chance < 0 || chance > 1) {
            throw new IllegalArgumentException(parts[1]);
        }
        return new SeasonMobModifier(parts[0], chance);
    }

    static Set<VegetationEffectType> vegetation(String line) {
        Set<VegetationEffectType> result = new LinkedHashSet<>();
        for (String entry : list(line)) {
            result.add(constant(VegetationEffectType.class, entry));
        }
        return result;
    }

    /** TIPO clave=valor,clave2=valor2. Una coma sin «clave=» detrás es parte del valor: «text=Hola, mundo». */
    static WorldEventComponent component(String line) {
        String[] parts = line.trim().split("\\s+", 2);
        WorldEventComponentType type = constant(WorldEventComponentType.class, parts[0]);
        Map<String, String> params = new LinkedHashMap<>();
        if (parts.length == 2) {
            for (String pair : parts[1].split(",(?=\\s*[\\w-]+=)")) {
                String[] kv = pair.split("=", 2);
                String key = kv[0].trim();
                // «type» es la clave del tipo en el archivo: como parámetro lo pisaba y el evento ya no cargaba.
                if (kv.length != 2 || key.isEmpty() || key.equals("type")) {
                    throw new IllegalArgumentException(pair.trim());
                }
                params.put(key, kv[1].trim());
            }
        }
        return new WorldEventComponent(type, params);
    }

    /** Uno de los 16 colores con nombre. */
    static String color(String line) {
        String color = line.trim().toLowerCase(Locale.ROOT);
        if (NamedTextColor.NAMES.value(color) == null) {
            throw new IllegalArgumentException(line);
        }
        return color.toUpperCase(Locale.ROOT);
    }

    /** Un material que se pueda tener en la mano. */
    static String icon(String line) {
        Material material = itemOrNull(line);
        if (material == null) {
            throw new IllegalArgumentException(line);
        }
        return material.name();
    }

    /** null también para el aire y los bloques sin ítem, como WATER, que no se pueden enseñar en un menú. */
    static Material itemOrNull(String name) {
        Material material = Material.matchMaterial(name.trim());
        return material == null || material.isAir() || !material.isItem() ? null : material;
    }

    /** El nombre visible sin sus colores, para el título de un menú: sobre la placa oscura, un «&8» no se lee. */
    static String plain(String displayName) {
        return PlainTextComponentSerializer.plainText().serialize(ComponentUtils.parse(displayName));
    }

    private static int amount(String text) {
        double amount = number(text);
        if (amount < 1 || amount != Math.rint(amount) || amount > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(text);
        }
        return (int) amount;
    }

    private static double number(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            if (Double.isFinite(value)) {
                return value;
            }
        } catch (NumberFormatException e) {
            // Sigue abajo, con el valor escrito como mensaje.
        }
        throw new IllegalArgumentException(text.trim());
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String text) {
        try {
            return Enum.valueOf(type, text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(text.trim());
        }
    }
}
