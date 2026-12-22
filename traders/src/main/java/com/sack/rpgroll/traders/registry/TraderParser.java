package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TalkDef;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee {@code traders/<id>.yml}. Lo que todavía no se usa (services) se ignora. */
public final class TraderParser implements ContentParser<TraderDef> {

    private static final int TALKS = 7;
    private static final Pattern DURATION = Pattern.compile("(\\d+)\\s*([smhd])");

    @Override
    public TraderDef parse(YamlConfiguration c) {
        String id = requireId(c);
        int level = c.getInt("level", 1);
        if (level < 1) {
            throw new IllegalArgumentException(id + ": level debe ser 1 o más");
        }
        Map<String, List<String>> dialogue = new LinkedHashMap<>();
        ConfigurationSection d = c.getConfigurationSection("dialogue");
        if (d != null) {
            for (String key : d.getKeys(false)) {
                dialogue.put(key, d.getStringList(key));
            }
        }
        BodyDef fallback = body(c, "fallback-body", BodyDef.PLAIN, id);
        ConfigurationSection spawn = c.getConfigurationSection("spawn");
        String faction = optionalId(c, "faction");
        return new TraderDef(id, c.getString("display-name", id), c.getString("category", "oficio"),
                faction, level, StockParser.stock(c.getConfigurationSection("stock"), id),
                c.getStringList("trades").stream().map(s -> s.toLowerCase(Locale.ROOT)).toList(),
                StockParser.rotation(c.getConfigurationSection("rotation"), id), dialogue,
                body(c, "body", fallback, id), fallback, spawn == null ? null : SpawnParser.parse(id, faction, spawn),
                optionalId(c, "board"), talk(c, id), biomeBodies(c, id), enabled(c, id), icon(c, id));
    }

    private static ItemRef icon(YamlConfiguration c, String id) {
        if (!c.isSet("icon")) {
            return null;
        }
        try {
            return ItemRef.parse(c.getString("icon", ""));
        } catch (IllegalArgumentException e) {
            throw StockParser.bad(id, "icon", "no vale: " + e.getMessage());
        }
    }

    /** Las preguntas caben en una fila del menú: 7. */
    private static List<TalkDef> talk(YamlConfiguration c, String id) {
        if (!c.isSet("talk")) {
            return List.of();
        }
        List<?> raw = c.getList("talk", List.of());
        if (!c.isList("talk") || raw.size() > TALKS) {
            throw StockParser.bad(id, "talk", "debe ser una lista de hasta " + TALKS + " preguntas");
        }
        List<TalkDef> out = new ArrayList<>();
        for (Object entry : raw) {
            String field = "talk[" + (out.size() + 1) + "]";
            if (!(entry instanceof Map<?, ?> m)) {
                throw StockParser.bad(id, field, "debe tener ask y say");
            }
            String ask = m.get("ask") == null ? "" : m.get("ask").toString();
            Object say = m.get("say");
            List<String> lines = (say instanceof List<?> l ? l : say == null ? List.of() : List.of(say)).stream()
                    .map(String::valueOf).toList();
            if (ask.isBlank()) {
                throw StockParser.bad(id, field + ".ask", "falta");
            }
            if (lines.isEmpty()) {
                throw StockParser.bad(id, field + ".say", "falta");
            }
            out.add(new TalkDef(ask, lines));
        }
        return out;
    }

    private static String optionalId(YamlConfiguration c, String field) {
        String id = c.getString(field, "").trim().toLowerCase(Locale.ROOT);
        return id.isEmpty() ? null : id;
    }

    private static BodyDef body(YamlConfiguration c, String field, BodyDef fallback, String id) {
        String raw = c.getString(field);
        try {
            return raw == null ? fallback : BodyDef.parse(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": " + field + " " + e.getMessage(), e);
        }
    }

    private static boolean enabled(YamlConfiguration c, String id) {
        if (c.isSet("enabled") && !c.isBoolean("enabled")) {
            throw StockParser.bad(id, "enabled", "debe ser true o false");
        }
        return c.getBoolean("enabled", true);
    }

    private static Map<String, BodyDef> biomeBodies(YamlConfiguration c, String id) {
        ConfigurationSection s = c.getConfigurationSection("body-by-biome");
        if (s == null) {
            if (c.isSet("body-by-biome")) {
                throw StockParser.bad(id, "body-by-biome", "debe tener un cuerpo por bioma");
            }
            return Map.of();
        }
        Map<String, BodyDef> out = new LinkedHashMap<>();
        for (String raw : s.getKeys(false)) {
            String field = "body-by-biome." + raw;
            NamespacedKey biome = NamespacedKey.fromString(raw.toLowerCase(Locale.ROOT));
            BodyDef body = body(c, field, null, id);
            if (biome == null || body == null) {
                throw StockParser.bad(id, field, biome == null ? "no es un bioma" : "no dice qué cuerpo");
            }
            if (body.kind() == BodyDef.Kind.NPC) {
                throw StockParser.bad(id, field, "no puede ser un npc: ese ya está puesto en su sitio");
            }
            out.put(biome.toString(), body);
        }
        return out;
    }

    /**
     * {@code 30s}, {@code 120m}, {@code 2h}, {@code 1d}.
     *
     * @throws IllegalArgumentException si está mal escrita o no es mayor que cero
     */
    public static Duration duration(String raw) {
        Matcher m = DURATION.matcher(raw.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) {
            throw new IllegalArgumentException("duración mal escrita: " + raw + " (ej. 30s, 120m, 2h, 1d)");
        }
        long n = Long.parseLong(m.group(1));
        if (n <= 0) {
            throw new IllegalArgumentException("la duración debe ser mayor que cero: " + raw);
        }
        return switch (m.group(2)) {
            case "s" -> Duration.ofSeconds(n);
            case "m" -> Duration.ofMinutes(n);
            case "h" -> Duration.ofHours(n);
            default -> Duration.ofDays(n);
        };
    }

    static String requireId(YamlConfiguration c) {
        String id = c.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("falta id");
        }
        return id.toLowerCase(Locale.ROOT);
    }

    static <E extends Enum<E>> E enumOf(Class<E> type, String raw, String field, String id) {
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": " + field + " desconocido: " + raw);
        }
    }
}
