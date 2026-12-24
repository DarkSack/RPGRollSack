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

import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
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

    /**
     * Hace el intercambio tantas veces como pida el presupuesto, o las que se pueda, en un solo cobro y una sola entrega.
     * Si se quedó corto devuelve por qué no hizo una más.
     */
    public TradeOutcome execute(TradeRequest req) {
        return execute(req, times -> { });
    }

    /** @param onDone recibe cuántas veces se hizo; no corre si no se hizo ninguna */
    public TradeOutcome execute(TradeRequest req, IntConsumer onDone) {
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
            if (!engine.attends(req.visit(), req.customer().at()) || !engine.offered(req.visit(), req.trade())) {
                return TradeOutcome.NOT_OFFERED;
            }
            if (!engine.missing(req.visit(), req.trade(), req.customer()).isEmpty()) {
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
            return trade(req, price, quote.get().times(), onDone);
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

    private TradeOutcome trade(TradeRequest req, double price, int asked, IntConsumer onDone) {
        UUID player = req.customer().id();
        TraderVisit visit = req.visit();
        TradeDef trade = req.trade();
        TradeInventory inv = req.inventory();
        boolean buying = trade.direction() == Direction.SELL_TO_PLAYER;
        // Un precio 0 es gratis: no se llama a la moneda (Economy rechaza mover 0).
        boolean hasMoney = trade.price() != null && price > 0;
        String currencyId = hasMoney ? trade.price().currency() : null;

        // 2. Comprobar sin tocar nada. Cada límite baja las veces y deja dicho por qué no hay una más.
        TradeOutcome why = TradeOutcome.SUCCESS;
        int times = asked;
        int left = stock.remaining(visit, trade, player);
        if (left < times) {
            times = left;
            why = TradeOutcome.NO_STOCK;
        }
        int affordable = affordable(req);
        if (affordable < times) {
            times = affordable;
            why = TradeOutcome.MISSING_ITEMS;
        }
        if (times > 0 && hasMoney && buying) {
            CurrencyResult funds = currency.check(player, currencyId, total(price, times));
            if (funds != CurrencyResult.SUCCESS) {
                times = most(times, n -> currency.check(player, currencyId, total(price, n)) == CurrencyResult.SUCCESS);
                why = Exchange.unpaid(funds);
            }
        }
        List<List<ItemStack>> each = List.of();
        if (times > 0) {
            Optional<List<List<ItemStack>>> made = items.each(trade.result(), times);
            if (made.isEmpty()) {
                return TradeOutcome.DISABLED;
            }
            each = made.get();
            if (!fits(inv, trade, each, times)) {
                List<List<ItemStack>> all = each;
                times = most(times, n -> fits(inv, trade, all, n));
                why = TradeOutcome.NO_SPACE;
            }
        }
        if (times <= 0) {
            return why;
        }

        Map<ItemRef, Integer> costs = new LinkedHashMap<>();
        for (ItemStackDef c : trade.costs()) {
            costs.merge(c.ref(), c.amount() * times, Integer::sum);
        }
        if (req.coupon() != null) {
            costs.merge(req.coupon(), 1, Integer::sum); // uno por compra, no por unidad
        }
        double money = hasMoney ? total(price, buying ? times : -times) : 0;
        int done = times;
        TradeOutcome outcome = exchange.run(new Exchange.Deal(player, visit.trader().id(), trade.id(), costs,
                ItemFactory.merged(each.subList(0, times)), currencyId, money, times), inv,
                () -> stock.consume(visit, trade, player, done));
        if (outcome != TradeOutcome.SUCCESS && outcome != TradeOutcome.MAILED) {
            return outcome;
        }
        record(req, price, done);
        onDone.accept(done);
        return outcome == TradeOutcome.SUCCESS ? why : outcome;
    }

    /** Para cuántas veces le alcanzan los ítems, contando el cupón. */
    private static int affordable(TradeRequest req) {
        TradeInventory inv = req.inventory();
        ItemRef coupon = req.coupon();
        if (coupon != null && inv.count(coupon) < 1) {
            return 0;
        }
        Map<ItemRef, Integer> unit = new LinkedHashMap<>();
        for (ItemStackDef c : req.trade().costs()) {
            unit.merge(c.ref(), c.amount(), Integer::sum);
        }
        int times = Integer.MAX_VALUE;
        for (Map.Entry<ItemRef, Integer> c : unit.entrySet()) {
            times = Math.min(times, (inv.count(c.getKey()) - (c.getKey().equals(coupon) ? 1 : 0)) / c.getValue());
        }
        return times;
    }

    private static boolean fits(TradeInventory inv, TradeDef trade, List<List<ItemStack>> each, int times) {
        return inv.canFit(ItemFactory.merged(each.subList(0, times)),
                trade.costs().stream().map(c -> new ItemStackDef(c.ref(), c.amount() * times)).toList());
    }

    /** Sin el ruido de los decimales: 3 veces 0,1 son 0,3. */
    private static double total(double price, int times) {
        return BigDecimal.valueOf(price).multiply(BigDecimal.valueOf(times)).doubleValue();
    }

    /** El mayor número de veces que vale, por debajo de {@code tooMany}; 0 si ninguna. */
    private static int most(int tooMany, IntPredicate works) {
        int low = 0;
        int high = tooMany;
        while (high - low > 1) {
            int middle = (low + high) / 2;
            if (works.test(middle)) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }
}
