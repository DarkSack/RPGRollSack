package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Lee {@code trades/<id>.yml}. Cualquier campo inválido lanza IllegalArgumentException con su nombre. */
public final class TradeParser implements ContentParser<TradeDef> {

    private static final List<String> REQUIREMENTS = List.of("reputation", "faction-reputation", "permission", "item",
            "season");

    @Override
    public TradeDef parse(YamlConfiguration c) {
        String id = TraderParser.requireId(c);
        Direction direction = TraderParser.enumOf(Direction.class, c.getString("direction", "SELL_TO_PLAYER"),
                "direction", id);
        List<ItemStackDef> costs = items(c, "costs", id);
        List<ItemStackDef> result = items(c, "result", id);
        PriceDef price = price(c.getConfigurationSection("price"), id,
                direction == Direction.SELL_TO_PLAYER ? result : costs);

        if (direction == Direction.SELL_TO_PLAYER) {
            if (result.isEmpty()) {
                throw new IllegalArgumentException(id + ": result vacío (el jugador no recibiría nada)");
            }
            if (costs.isEmpty() && price == null) {
                throw new IllegalArgumentException(id + ": sin costs ni price (sería gratis)");
            }
        } else {
            if (costs.isEmpty()) {
                throw new IllegalArgumentException(id + ": costs vacío (el jugador no entregaría nada)");
            }
            if (result.isEmpty() && price == null) {
                throw new IllegalArgumentException(id + ": sin result ni price (el jugador no recibiría nada)");
            }
        }

        int maxUses = c.getInt("max-uses", 0);
        if (maxUses < 0) {
            throw new IllegalArgumentException(id + ": max-uses negativo");
        }
        if (c.getString("kind", "").trim().equalsIgnoreCase("RANDOM")) {
            throw StockParser.bad(id, "kind", "RANDOM no existe: para que salga solo a veces, ponlo en rotation.pool de su"
                    + " comerciante");
        }
        TradeKind kind = TraderParser.enumOf(TradeKind.class, c.getString("kind", "REPEATABLE"), "kind", id);
        return new TradeDef(id, direction, costs, result, maxUses,
                c.getString("rarity", "common").toLowerCase(Locale.ROOT), kind, price,
                StockParser.tradeStock(c.getConfigurationSection("stock"), id),
                StockParser.special(c.getConfigurationSection("special"), id), requires(c, id), reputation(c, id),
                plugin(c, id));
    }

    private static String plugin(YamlConfiguration c, String id) {
        if (!c.isSet("plugin")) {
            return null;
        }
        if (c.getString("plugin", "").isBlank()) {
            throw StockParser.bad(id, "plugin", "está vacío");
        }
        return c.getString("plugin").trim();
    }

    private static Requirement requires(YamlConfiguration c, String id) {
        if (!c.isSet("requires")) {
            return Requirement.NONE;
        }
        ConfigurationSection s = c.getConfigurationSection("requires");
        if (s == null) {
            throw StockParser.bad(id, "requires", "se escribe como { reputation: neutral }");
        }
        for (String key : s.getKeys(false)) {
            if (!REQUIREMENTS.contains(key)) { // pasarlo por alto dejaría el intercambio abierto a todos
                throw StockParser.bad(id, "requires." + key, "no existe; puede ser " + String.join(", ", REQUIREMENTS));
            }
            if (s.getString(key, "").isBlank()) {
                throw StockParser.bad(id, "requires." + key, "está vacío");
            }
        }
        ItemRef item;
        try {
            item = s.isSet("item") ? ItemRef.parse(s.getString("item")) : null;
        } catch (IllegalArgumentException e) {
            throw StockParser.bad(id, "requires.item", "no vale: " + e.getMessage());
        }
        return new Requirement(level(s, "reputation"), level(s, "faction-reputation"), s.getString("permission"), item,
                seasons(s, id));
    }

    /** Una o una lista. */
    private static Set<String> seasons(ConfigurationSection s, String id) {
        if (!s.isSet("season")) {
            return Set.of();
        }
        Set<String> out = new HashSet<>();
        for (String season : s.isList("season") ? s.getStringList("season") : List.of(s.getString("season"))) {
            if (!season.isBlank()) {
                out.add(season.trim().toLowerCase(Locale.ROOT));
            }
        }
        if (out.isEmpty()) {
            throw StockParser.bad(id, "requires.season", "está vacío");
        }
        return out;
    }

    private static String level(ConfigurationSection s, String key) {
        return s.isSet(key) ? s.getString(key).trim().toLowerCase(Locale.ROOT) : null;
    }

    static Map<String, Double> reputation(ConfigurationSection c, String id) {
        if (!c.isSet("reputation")) {
            return Map.of();
        }
        ConfigurationSection s = c.getConfigurationSection("reputation");
        if (s == null) {
            throw StockParser.bad(id, "reputation", "se escribe como { <comerciante o facción>: <puntos> }");
        }
        Map<String, Double> out = new HashMap<>();
        for (String key : s.getKeys(false)) {
            if (!(s.get(key) instanceof Number n) || !Double.isFinite(n.doubleValue())) {
                throw StockParser.bad(id, "reputation." + key, "no es un número válido");
            }
            out.put(key.toLowerCase(Locale.ROOT), n.doubleValue());
        }
        return out;
    }

    static List<ItemStackDef> items(ConfigurationSection c, String field, String id) {
        List<ItemStackDef> out = new ArrayList<>();
        List<Map<?, ?>> list = c.getMapList(field);
        for (int i = 0; i < list.size(); i++) {
            Map<?, ?> m = list.get(i);
            String where = id + ": " + field + "[" + i + "]";
            Object item = m.get("item");
            if (item == null) {
                throw new IllegalArgumentException(where + ".item falta");
            }
            Object amount = m.containsKey("amount") ? m.get("amount") : 1;
            if (!(amount instanceof Number n) || n.doubleValue() != n.intValue()) {
                throw new IllegalArgumentException(where + ".amount no es un entero: " + amount);
            }
            try {
                out.add(new ItemStackDef(ItemRef.parse(item.toString()), n.intValue()));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(where + ": " + e.getMessage(), e);
            }
        }
        return out;
    }

    private static PriceDef price(ConfigurationSection s, String id, List<ItemStackDef> goods) {
        if (s == null) {
            return null;
        }
        double base = finite(s, "base", Double.NaN, id);
        double min = finite(s, "min", 0, id);
        double max = finite(s, "max", Double.MAX_VALUE, id);
        if (base < 0) {
            throw new IllegalArgumentException(id + ": price.base negativo");
        }
        if (min < 0) {
            throw new IllegalArgumentException(id + ": price.min negativo");
        }
        if (min > max) {
            throw new IllegalArgumentException(id + ": price.min (" + min + ") mayor que price.max (" + max + ")");
        }
        String currency = s.getString("currency");
        String market = s.getString("market");
        int units = 0;
        if (market != null) {
            units = s.getInt("market-units", goods.size() == 1 ? goods.getFirst().amount() : 0);
            if (units < 1) {
                throw StockParser.bad(id, "price.market-units",
                        "falta (hace falta con varios ítems) o no es 1 o más");
            }
        }
        return new PriceDef(currency == null || currency.isBlank() ? null : currency, base, min, max, market, units,
                multipliers(s, "seasons", id), multipliers(s, "events", id));
    }

    private static Map<String, Double> multipliers(ConfigurationSection price, String key, String id) {
        if (!price.isSet(key)) {
            return Map.of();
        }
        ConfigurationSection s = price.getConfigurationSection(key);
        if (s == null) {
            throw StockParser.bad(id, "price." + key, "se escribe como { <id>: <multiplicador> }");
        }
        Map<String, Double> out = new HashMap<>();
        for (String each : s.getKeys(false)) {
            if (!(s.get(each) instanceof Number n) || !Double.isFinite(n.doubleValue()) || n.doubleValue() <= 0) {
                throw StockParser.bad(id, "price." + key + "." + each, "no es un número mayor que 0 (1.2 = un 20 % más)");
            }
            out.put(each.toLowerCase(Locale.ROOT), n.doubleValue());
        }
        return out;
    }

    private static double finite(ConfigurationSection s, String key, double def, String id) {
        double v = s.contains(key) ? s.getDouble(key, Double.NaN) : def;
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException(id + ": price." + key + " no es un número válido");
        }
        return v;
    }
}
