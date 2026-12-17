package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lee {@code trades/<id>.yml}. Cualquier campo inválido lanza IllegalArgumentException con su nombre. */
public final class TradeParser implements ContentParser<TradeDef> {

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
        TradeKind kind = TraderParser.enumOf(TradeKind.class, c.getString("kind", "REPEATABLE"), "kind", id);
        return new TradeDef(id, direction, costs, result, maxUses,
                c.getString("rarity", "common").toLowerCase(Locale.ROOT), kind, price,
                StockParser.tradeStock(c.getConfigurationSection("stock"), id),
                StockParser.special(c.getConfigurationSection("special"), id));
    }

    private static List<ItemStackDef> items(YamlConfiguration c, String field, String id) {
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
        return new PriceDef(currency == null || currency.isBlank() ? null : currency, base, min, max, market, units);
    }

    private static double finite(ConfigurationSection s, String key, double def, String id) {
        double v = s.contains(key) ? s.getDouble(key, Double.NaN) : def;
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException(id + ": price." + key + " no es un número válido");
        }
        return v;
    }
}
