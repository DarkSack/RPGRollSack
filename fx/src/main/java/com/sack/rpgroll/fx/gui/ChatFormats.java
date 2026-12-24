package com.sack.rpgroll.fx.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.fx.core.EffectStep;
import com.sack.rpgroll.fx.core.EffectStepType;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Lo que se escribe por chat en los menús. Lo que no se entiende es un {@link Invalid} con su mensaje. */
final class ChatFormats {

    /** El mensaje de {@code lang/} que explica el fallo, con su hueco. */
    static final class Invalid extends RuntimeException {
        private final String key;
        private final Object[] placeholders;

        Invalid(String key, Object... placeholders) {
            super(key);
            this.key = key;
            this.placeholders = placeholders;
        }
    }

    private static final Pattern PARAM = Pattern.compile("\\s*[\\w-]+\\s*=.*", Pattern.DOTALL);

    private ChatFormats() {
    }

    /** Pasa a {@code action} lo que entiende {@code parser}; si no lo entiende, se lo dice al jugador. */
    static <T> void read(Player player, LangManager lang, String line, Function<String, T> parser,
            Consumer<T> action) {
        T value;
        try {
            value = parser.apply(line);
        } catch (Invalid e) {
            lang.send(player, e.key, e.placeholders);
            return;
        }
        action.accept(value);
    }

    /** Un id nuevo es también el nombre de su archivo: sin barras ni puntos, y sin «_» delante, que no se carga. */
    static String id(String line) {
        String id = line.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (!id.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*")) {
            throw new Invalid("browser.invalid_value", "value", line);
        }
        return id;
    }

    /** {@code TIPO delay clave=valor,clave2=valor2}. Una partícula, un sonido o una poción que no existen no pasan. */
    static EffectStep step(String line) {

        String[] parts = line.trim().split("\\s+", 3);

        if (parts.length < 2) {
            throw new Invalid("editor.add_step_invalid_format");
        }

        EffectStepType type;

        try {
            type = EffectStepType.valueOf(parts[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new Invalid("editor.add_step_invalid_type", "type", parts[0]);
        }

        if (!parts[1].matches("\\d{1,9}")) {
            throw new Invalid("editor.add_step_invalid_delay", "delay", parts[1]);
        }

        Map<String, String> params = parts.length == 3 ? params(parts[2]) : new LinkedHashMap<>();

        switch (type) {
            case PARTICLE -> params.computeIfPresent("particle", (key, value) -> known(value, Particle::valueOf));
            case SOUND -> params.computeIfPresent("sound", (key, value) -> known(value, Sound::valueOf));
            case POTION -> params.computeIfPresent("potion", (key, value) -> known(value, PotionEffectType::getByName));
            default -> {
            }
        }

        return new EffectStep(type, Integer.parseInt(parts[1]), params);
    }

    /**
     * Los parámetros de un paso. Una coma que no va seguida de {@code clave=} es parte del valor:
     * {@code color=#FFD27A,#FF5A1F} son dos colores y {@code title=Corre, que viene} es un solo texto.
     */
    private static Map<String, String> params(String text) {

        Map<String, String> params = new LinkedHashMap<>();
        String key = null;

        for (String part : text.split(",")) {
            if (PARAM.matcher(part).matches()) {
                String[] pair = part.split("=", 2);
                key = pair[0].trim();
                if (key.equals("type") || key.equals("delay")) { // los dos campos propios del paso en el YAML
                    throw new Invalid("browser.invalid_value", "value", part.trim());
                }
                params.put(key, pair[1].trim());
            } else if (key == null) {
                throw new Invalid("browser.invalid_value", "value", part.trim());
            } else {
                params.merge(key, part.stripTrailing(), (before, more) -> before + "," + more);
            }
        }

        return params;
    }

    /** El nombre como lo busca el motor. Admite también el del juego: entity.villager.yes. */
    private static String known(String value, Function<String, Object> lookup) {
        String name = value.toUpperCase(Locale.ROOT).replace("MINECRAFT:", "").replace('.', '_');
        Object found;
        try {
            found = lookup.apply(name);
        } catch (IllegalArgumentException e) {
            found = null;
        }
        if (found == null) {
            throw new Invalid("browser.invalid_value", "value", value);
        }
        return name;
    }

    /** Un nombre de contenido sin sus colores: en el título manda el del menú, que se lee sobre la placa. */
    static String plain(String displayName) {
        return PlainTextComponentSerializer.plainText().serialize(ComponentUtils.parse(displayName));
    }
}
