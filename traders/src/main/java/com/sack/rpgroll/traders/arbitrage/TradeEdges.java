package com.sack.rpgroll.traders.arbitrage;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.StockRule;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.registry.TraderRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.IntStream;

/** Los intercambios de todos los comerciantes, también los que ahora no salen en su rotación. */
public final class TradeEdges {

    private TradeEdges() {
    }

    public static String key(TraderDef trader, TradeDef trade) {
        return trader.id() + "/" + trade.id();
    }

    /** Con el mejor precio que puede llegar a tener un jugador. */
    public static List<Edge> of(TraderRegistry registry, PricingService pricing, CurrencyAdapter currency) {
        List<Edge> out = new ArrayList<>();
        for (TraderDef trader : registry.traders()) {
            Set<TradeDef> trades = new LinkedHashSet<>(registry.tradesOf(trader));
            trades.addAll(registry.poolOf(trader));
            for (TradeDef trade : trades) {
                if (trade.kind() != TradeKind.UNIQUE) { // una sola vez por jugador: no da ganancia sin fin
                    add(out, trader, trade, pricing, currency);
                }
            }
        }
        return out;
    }

    private static void add(List<Edge> out, TraderDef trader, TradeDef trade, PricingService pricing,
                            CurrencyAdapter currency) {
        Map<String, Double> inputs = amounts(trade.costs());
        Map<String, Double> outputs = amounts(trade.result());
        if (trade.price() != null) {
            boolean buying = trade.direction() == Direction.SELL_TO_PLAYER;
            OptionalDouble price = buying ? pricing.lowestBuy(trader, trade, null)
                    : pricing.highestSell(trader, trade, null);
            if (price.isEmpty() || price.getAsDouble() > 0 && !currency.available()) {
                return; // en el menú sale desactivado
            }
            if (price.getAsDouble() > 0) {
                (buying ? inputs : outputs).put(Edge.MONEY + currency.id(trade.price().currency()),
                        price.getAsDouble());
            }
        }
        String key = key(trader, trade);
        outputs.forEach((item, n) -> out.add(new Edge(key, key, uses(trader, trade), inputs, item, n)));
    }

    private static int uses(TraderDef trader, TradeDef trade) {
        StockRule stock = trade.stock() != null ? trade.stock() : trader.stock();
        return IntStream.of(trade.maxUses(), stock.perDay()).filter(n -> n > 0).min().orElse(0);
    }

    static Map<String, Double> amounts(List<ItemStackDef> items) {
        Map<String, Double> out = new LinkedHashMap<>();
        items.forEach(i -> out.merge(i.ref().toString(), (double) i.amount(), Double::sum));
        return out;
    }
}
