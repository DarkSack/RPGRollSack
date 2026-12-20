package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.ItemCodec;
import com.sack.rpgroll.traders.item.ItemFactory;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.pricing.Quote;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.TradeStore;
import org.bukkit.inventory.ItemStack;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ejecuta un intercambio de forma atómica (§5 de la spec), todo en el hilo principal y en la misma llamada:
 * presupuesto → comprobar → {@link Exchange} (diario, cobrar y entregar).
 */
public final class TradeTransactionService {

    private static final Logger LOG = Logger.getLogger("RPGRoll-Traders");

    private final TradeStore store;
    private final StockService stock;
    private final TradeEngine engine;
    private final PricingService pricing;
    private final ReputationService reputation;
    private final QuoteBook quotes;
    private CurrencyAdapter currency;
    private final ItemFactory items;
    private final double quoteTolerance;
    private final Mailbox mailbox;
    private final Exchange exchange;
    private Traded traded = (player, trader, times) -> { };
    private final Set<UUID> inFlight = new HashSet<>();

    /** @param quoteTolerance cuánto puede moverse el precio desde que se vio, en fracción (0.02 = 2 %) */
    public TradeTransactionService(TradeStore store, StockService stock, TradeEngine engine, PricingService pricing,
                                   ReputationService reputation, QuoteBook quotes, CurrencyAdapter currency,
                                   ItemFactory items, ItemCodec codec,
                                   Clock clock, double quoteTolerance) {
        this.store = store;
        this.stock = stock;
        this.engine = engine;
        this.pricing = pricing;
        this.reputation = reputation;
        this.quotes = quotes;
        this.currency = currency;
        this.items = items;
        this.quoteTolerance = quoteTolerance;
        this.mailbox = new Mailbox(store, currency, codec, clock);
        this.exchange = new Exchange(store, mailbox, currency, codec, clock);
    }

    /** La moneda se elige un tick después de arrancar. */
    public void currency(CurrencyAdapter currency) {
        this.currency = currency;
        this.mailbox.currency(currency);
        this.exchange.currency(currency);
    }

    /** Un intercambio hecho {@code times} veces con un comerciante. */
    public interface Traded {
        void done(UUID player, String trader, int times);
    }

    /** Quién quiere enterarse de cada operación hecha. */
    public void onTraded(Traded traded) {
        this.traded = traded;
    }

    /** Cobrar y entregar, para los contratos. */
    public Exchange exchange() {
        return exchange;
    }

    /** El buzón que usa este servicio (el plugin lo comparte con el menú y el reconciliador). */
    public Mailbox mailbox() {
        return mailbox;
    }

    /** Hace el intercambio {@code times} veces (las del presupuesto); para en el primer fallo y lo devuelve. */
    public TradeOutcome execute(TradeRequest req) {
        UUID player = req.customer().id();
        if (!store.available()) {
            return TradeOutcome.STORAGE_UNAVAILABLE; // sin diario ni buzón no se cobra nada
        }
        if (!inFlight.add(player)) {
            return TradeOutcome.BUSY;
        }
        try {
            Optional<Quote> quote = quotes.consume(req.quoteId(), player);
            if (quote.isEmpty() || !quote.get().traderId().equals(req.visit().trader().id())
                    || !quote.get().tradeId().equals(req.trade().id()) || quote.get().times() < 1) {
                return TradeOutcome.QUOTE_INVALID;
            }
            if (!engine.offered(req.visit(), req.trade())) {
                return TradeOutcome.NOT_OFFERED;
            }
            if (!engine.missing(req.visit(), req.trade(), player).isEmpty()) {
                return TradeOutcome.LOCKED;
            }
            // Se cobra lo que vio el jugador; el precio de ahora solo dice si sigue valiendo.
            double price = quote.get().unitPrice();
            if (req.trade().price() != null) {
                OptionalDouble p = pricing.price(req.visit(), req.trade(), req.customer());
                if (p.isEmpty() || p.getAsDouble() > 0 && !currency.available()) {
                    return TradeOutcome.DISABLED;
                }
                if (Math.abs(p.getAsDouble() - price) > quoteTolerance * price) {
                    return TradeOutcome.PRICE_CHANGED;
                }
            }
            TradeOutcome outcome = TradeOutcome.SUCCESS;
            int done = 0;
            for (int i = 0; i < quote.get().times() && outcome == TradeOutcome.SUCCESS; i++) {
                outcome = once(req, price, i == 0 ? req.coupon() : null);
                done += outcome == TradeOutcome.SUCCESS || outcome == TradeOutcome.MAILED ? 1 : 0;
            }
            record(req, price, done);
            return outcome;
        } finally {
            inFlight.remove(player);
            stock.release(player);
        }
    }

    /** La demanda, la reputación y los avisos, una vez por operación. Lo cobrado y entregado ya está: si esto falla, no se toca. */
    private void record(TradeRequest req, double price, int done) {
        if (done == 0) {
            return;
        }
        try {
            pricing.record(req.visit().trader(), req.trade(), done);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo apuntar la demanda de " + req.trade().id(), e);
        }
        try {
            reputation.traded(req.customer().id(), req.visit().trader(), req.trade(), price, done);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo apuntar la reputación de " + req.trade().id(), e);
        }
        try {
            traded.done(req.customer().id(), req.visit().trader().id(), done);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "No se pudo avisar del intercambio " + req.trade().id(), e);
        }
    }

    private TradeOutcome once(TradeRequest req, double price, ItemRef coupon) {
        UUID player = req.customer().id();
        TraderVisit visit = req.visit();
        TraderDef trader = visit.trader();
        TradeDef trade = req.trade();
        TradeInventory inv = req.inventory();
        boolean buying = trade.direction() == Direction.SELL_TO_PLAYER;
        // Un precio 0 es gratis: no se llama a la moneda (Economy rechaza mover 0).
        boolean hasMoney = trade.price() != null && price > 0;
        String currencyId = hasMoney ? trade.price().currency() : null;

        // 2. Comprobar sin tocar nada.
        if (stock.remaining(visit, trade, player) < 1) {
            return TradeOutcome.NO_STOCK;
        }
        Map<ItemRef, Integer> costs = new LinkedHashMap<>();
        for (ItemStackDef c : trade.costs()) {
            costs.merge(c.ref(), c.amount(), Integer::sum);
        }
        if (coupon != null) {
            costs.merge(coupon, 1, Integer::sum);
        }
        for (Map.Entry<ItemRef, Integer> c : costs.entrySet()) {
            if (inv.count(c.getKey()) < c.getValue()) {
                return TradeOutcome.MISSING_ITEMS;
            }
        }
        if (hasMoney && buying) {
            CurrencyResult funds = currency.check(player, currencyId, price);
            if (funds != CurrencyResult.SUCCESS) {
                return Exchange.unpaid(funds);
            }
        }
        List<ItemStack> results = new ArrayList<>();
        for (ItemStackDef r : trade.result()) {
            Optional<List<ItemStack>> stacks = items.stacks(r.ref(), r.amount());
            if (stacks.isEmpty()) {
                return TradeOutcome.DISABLED;
            }
            results.addAll(stacks.get());
        }
        if (!inv.canFit(results, trade.costs())) {
            return TradeOutcome.NO_SPACE;
        }

        return exchange.run(new Exchange.Deal(player, trader.id(), trade.id(), costs, results, currencyId,
                hasMoney ? (buying ? price : -price) : 0), inv, () -> stock.consume(visit, trade, player, 1));
    }
}
