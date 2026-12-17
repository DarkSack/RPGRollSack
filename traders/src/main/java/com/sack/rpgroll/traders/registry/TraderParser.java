package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee {@code traders/<id>.yml}. Lo que todavía no se usa (services) se ignora. */
public final class TraderParser implements ContentParser<TraderDef> {

    private static final Pattern DURATION = Pattern.compile("(\\d+)\\s*([smhd])");

    @Override
    public TraderDef parse(YamlConfiguration c) {
        String id = requireId(c);
        int level = c.getInt("level", 1);
        if (level < 1) {
            throw new IllegalArgumentException(id + ": level debe ser 1 o más");
        }
        StockScope scope = enumOf(StockScope.class, c.getString("stock.scope", "PLAYER"), "stock.scope", id);
        String every = c.getString("stock.restock.every");
        Duration restock;
        try {
            restock = every == null ? null : duration(every);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": stock.restock.every " + e.getMessage(), e);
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
        return new TraderDef(id, c.getString("display-name", id), c.getString("category", "oficio"),
                c.getString("faction"), level, new StockRule(scope, restock),
                c.getStringList("trades").stream().map(s -> s.toLowerCase(Locale.ROOT)).toList(), dialogue,
                body(c, "body", fallback, id), fallback, spawn == null ? null : SpawnParser.parse(id, spawn));
    }

    private static BodyDef body(YamlConfiguration c, String field, BodyDef fallback, String id) {
        String raw = c.getString(field);
        try {
            return raw == null ? fallback : BodyDef.parse(raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(id + ": " + field + " " + e.getMessage(), e);
        }
    }

    /** {@code 30s}, {@code 120m}, {@code 2h}, {@code 1d}; mayor que cero. */
    static Duration duration(String raw) {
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
