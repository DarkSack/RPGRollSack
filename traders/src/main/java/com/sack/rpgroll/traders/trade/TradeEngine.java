package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.PriceCalculator;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockKey;
import com.sack.rpgroll.traders.stock.StockService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** Arma la oferta de un comerciante para un jugador: qué intercambios, a qué precio y con cuánto stock. */
public final class TradeEngine {

    private final TraderRegistry registry;
    private final StockService stock;
    private final Supplier<CurrencyAdapter> currency;
    private final ItemFactory items;
    private final Logger log;
    private final Set<String> warned = new HashSet<>();

    public TradeEngine(TraderRegistry registry, StockService stock, Supplier<CurrencyAdapter> currency,
                       ItemFactory items, Logger log) {
        this.registry = registry;
        this.stock = stock;
        this.currency = currency;
        this.items = items;
        this.log = log;
    }

    public List<OfferView> offers(UUID player, TraderDef trader) {
        List<OfferView> out = new ArrayList<>();
        StockKey key = StockKey.of(trader.stock().scope(), trader.id(), player);
        for (TradeDef trade : registry.tradesOf(trader)) {
            int remaining = stock.remaining(key, trader, trade, player);
            OptionalDouble price = PriceCalculator.price(trade);
            OfferState state;
            if (broken(trade) || trade.price() != null && price.isEmpty()) {
                state = OfferState.BROKEN;
            } else if (trade.price() != null && !currency.get().available()) {
                state = OfferState.NO_CURRENCY;
            } else if (remaining < 1) {
                state = OfferState.SOLD_OUT;
            } else {
                state = OfferState.AVAILABLE;
            }
            out.add(new OfferView(trade, state, price, remaining, stock.restockAt(key, trader, trade)));
        }
        return out;
    }

    /** Una sola vez por intercambio: avisar en cada apertura del menú llenaría la consola. */
    private boolean broken(TradeDef trade) {
        for (ItemStackDef d : Stream.concat(trade.costs().stream(), trade.result().stream()).toList()) {
            if (items.create(d.ref(), 1).isEmpty()) {
                if (warned.add(trade.id())) {
                    log.warning("✘ Intercambio " + trade.id() + ": no se puede crear " + d.ref()
                            + " (¿falta el módulo o el id?). Sale desactivado.");
                }
                return true;
            }
        }
        return false;
    }

    /** Tras /rpgtraders reload, volver a avisar de lo que siga roto. */
    public void forgetWarnings() {
        warned.clear();
    }
}
