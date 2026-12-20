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
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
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
 * presupuesto → comprobar → diario PENDING → cobrar ítems y dinero → TAKEN → entregar → COMMITTED. Si el dinero
 * falla se devuelven los ítems (ROLLED_BACK); si la entrega falla, el resultado va al buzón (MAILED).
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
    private final ItemCodec codec;
    private final Clock clock;
    private final double quoteTolerance;
    private final Mailbox mailbox;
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
        this.codec = codec;
        this.clock = clock;
        this.quoteTolerance = quoteTolerance;
        this.mailbox = new Mailbox(store, currency, codec, clock);
    }

    /** La moneda se elige un tick después de arrancar. */
    public void currency(CurrencyAdapter currency) {
        this.currency = currency;
        this.mailbox.currency(currency);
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
                outcome = once(req, price);
                done += outcome == TradeOutcome.SUCCESS || outcome == TradeOutcome.MAILED ? 1 : 0;
            }
            record(req, price, done);
            return outcome;
        } finally {
            inFlight.remove(player);
            stock.release(player);
        }
    }

    /** La demanda y la reputación, una vez por operación. Lo cobrado y entregado ya está: si esto falla, no se toca. */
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
    }

    private TradeOutcome once(TradeRequest req, double price) {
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
        for (Map.Entry<ItemRef, Integer> c : costs.entrySet()) {
            if (inv.count(c.getKey()) < c.getValue()) {
                return TradeOutcome.MISSING_ITEMS;
            }
        }
        if (hasMoney && buying) {
            CurrencyResult funds = currency.check(player, currencyId, price);
            if (funds != CurrencyResult.SUCCESS) {
                return unpaid(funds);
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

        // 3. Diario.
        UUID tx = UUID.randomUUID();
        long now = clock.millis();
        String description = "traders:" + trader.id() + ":" + trade.id() + ":" + tx;
        JournalRow row = new JournalRow(tx, player, trader.id(), trade.id(), JournalState.PENDING, new byte[0],
                codec.encode(results), currencyId, hasMoney ? (buying ? price : -price) : 0, now, now);
        store.saveJournal(row);

        // 4. Cobrar: primero los ítems (apuntando las pilas exactas), luego el dinero.
        List<ItemStack> taken = new ArrayList<>();
        try {
            for (Map.Entry<ItemRef, Integer> c : costs.entrySet()) {
                taken.addAll(inv.take(c.getKey(), c.getValue()));
            }
            row = row.withTaken(codec.encode(taken), clock.millis());
            if (hasMoney) {
                CurrencyResult paid = buying
                        ? currency.withdraw(player, currencyId, price, true, description)
                        : currency.deposit(player, currencyId, price, false, description);
                if (paid != CurrencyResult.SUCCESS) {
                    giveBack(player, inv, taken, "devolución: falló el cobro de " + tx);
                    store.saveJournal(row.withState(JournalState.ROLLED_BACK, clock.millis()));
                    return unpaid(paid);
                }
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Fallo al cobrar el intercambio " + tx + "; se devuelve lo quitado", e);
            giveBack(player, inv, taken, "devolución: error al cobrar " + tx);
            store.saveJournal(row.withState(JournalState.ROLLED_BACK, clock.millis()));
            return TradeOutcome.DISABLED;
        }
        row = row.withState(JournalState.TAKEN, clock.millis());
        store.saveJournal(row);

        // 5. Entregar y descontar usos.
        stock.consume(visit, trade, player, 1);
        List<ItemStack> leftover;
        try {
            leftover = inv.give(results);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Fallo al entregar el intercambio " + tx + "; va al buzón", e);
            leftover = results;
        }
        if (!leftover.isEmpty()) {
            mailbox.post(player, leftover, null, 0, "entrega pendiente de " + tx);
            store.saveJournal(row.withState(JournalState.MAILED, clock.millis()));
            return TradeOutcome.MAILED;
        }
        store.saveJournal(row.withState(JournalState.COMMITTED, clock.millis()));
        return TradeOutcome.SUCCESS;
    }

    private static TradeOutcome unpaid(CurrencyResult why) {
        return why == CurrencyResult.INSUFFICIENT_FUNDS
                ? TradeOutcome.INSUFFICIENT_FUNDS : TradeOutcome.ECONOMY_UNAVAILABLE;
    }

    /** Devuelve lo quitado; lo que no quepa (o si devolver falla) va al buzón. */
    private void giveBack(UUID player, TradeInventory inv, List<ItemStack> taken, String reason) {
        if (taken.isEmpty()) {
            return;
        }
        List<ItemStack> leftover;
        try {
            leftover = inv.give(taken);
        } catch (RuntimeException e) {
            leftover = taken;
        }
        if (!leftover.isEmpty()) {
            mailbox.post(player, leftover, null, 0, reason);
        }
    }
}
