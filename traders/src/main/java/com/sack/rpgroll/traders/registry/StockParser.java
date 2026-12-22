package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.traders.model.RestockRule;
import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.StockScope;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/** Los bloques {@code stock}, {@code rotation} y {@code special}. */
final class StockParser {

    private StockParser() {
    }

    /** 0 si no está. Como 0 suele ser «sin límite», lo mal escrito es un error y no un 0. */
    static int count(ConfigurationSection s, String key, String path, String id) {
        Object raw = s.get(key, 0);
        if (!(raw instanceof Number n) || n.doubleValue() != n.intValue()) {
            throw bad(id, path, "no es un entero: " + raw);
        }
        if (n.intValue() < 0) {
            throw bad(id, path, "negativo");
        }
        return n.intValue();
    }

    /** @param s null = por jugador y sin reposición */
    static StockRule stock(ConfigurationSection s, String id) {
        if (s == null) {
            return new StockRule(StockScope.PLAYER, null, 0);
        }
        StockScope scope = TraderParser.enumOf(StockScope.class, s.getString("scope", "PLAYER"), "stock.scope", id);
        int perDay = count(s, "per-day", "stock.per-day", id);
        ConfigurationSection r = s.getConfigurationSection("restock");
        return new StockRule(scope, r == null || r.getKeys(false).isEmpty() ? null : restock(r, id), perDay);
    }

    /** El de un intercambio sustituye entero al del comerciante, así que tiene que decir su ámbito. */
    static StockRule tradeStock(ConfigurationSection s, String id) {
        if (s == null) {
            return null;
        }
        if (!s.contains("scope")) {
            throw bad(id, "stock.scope", "falta (este bloque sustituye entero al del comerciante)");
        }
        return stock(s, id);
    }

    private static RestockRule restock(ConfigurationSection r, String id) {
        Duration every = duration(r, "every", "stock.restock", id);
        LocalTime at = at(r, id);
        Duration min = duration(r, "min", "stock.restock", id);
        Duration max = duration(r, "max", "stock.restock", id);
        int ways = (every != null ? 1 : 0) + (at != null ? 1 : 0) + (min != null || max != null ? 1 : 0);
        if (ways != 1 || (min == null) != (max == null)) {
            throw bad(id, "stock.restock", "necesita una sola de estas: every, at, o min con max");
        }
        if (min != null && min.compareTo(max) > 0) {
            throw bad(id, "stock.restock.min", "mayor que max");
        }
        return new RestockRule(every, at, min, max, count(r, "amount", "stock.restock.amount", id));
    }

    private static LocalTime at(ConfigurationSection r, String id) {
        Object raw = r.get("at");
        if (raw == null) {
            return null;
        }
        try {
            // Sin comillas, YAML lee 12:30 como el número 750 (base 60): son justo los minutos del día.
            return raw instanceof Integer n ? LocalTime.of(n / 60, n % 60) : LocalTime.parse(raw.toString().trim());
        } catch (DateTimeException e) {
            throw bad(id, "stock.restock.at", "no es una hora (ej. \"06:00\"): " + raw);
        }
    }

    static RotationDef rotation(ConfigurationSection s, String id) {
        if (s == null) {
            return null;
        }
        List<String> pool = s.getStringList("pool").stream().map(t -> t.toLowerCase(Locale.ROOT)).distinct().toList();
        if (pool.isEmpty()) {
            throw bad(id, "rotation.pool", "vacío");
        }
        int show = s.getInt("show", 0);
        if (show < 1) {
            throw bad(id, "rotation.show", "debe ser 1 o más");
        }
        return new RotationDef(pool, show, required(s, "every", "rotation", id));
    }

    static SpecialDef special(ConfigurationSection s, String id) {
        if (s == null) {
            return null;
        }
        double chance = s.getDouble("chance", Double.NaN);
        if (!(chance >= 0 && chance <= 1)) {
            throw bad(id, "special.chance", "debe estar entre 0 y 1");
        }
        double discount = s.getDouble("discount", Double.NaN);
        if (!(discount > 0 && discount < 1)) {
            throw bad(id, "special.discount", "debe ser mayor que 0 y menor que 1 (0.2 = 20 %)");
        }
        return new SpecialDef(chance, discount, required(s, "duration", "special", id));
    }

    private static Duration required(ConfigurationSection s, String key, String block, String id) {
        Duration d = duration(s, key, block, id);
        if (d == null) {
            throw bad(id, block + "." + key, "falta");
        }
        return d;
    }

    private static Duration duration(ConfigurationSection s, String key, String block, String id) {
        String raw = s.getString(key);
        try {
            return raw == null ? null : TraderParser.duration(raw);
        } catch (IllegalArgumentException e) {
            throw bad(id, block + "." + key, e.getMessage());
        }
    }

    static IllegalArgumentException bad(String id, String field, String why) {
        return new IllegalArgumentException(id + ": " + field + " " + why);
    }
}
