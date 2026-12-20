package com.sack.rpgroll.traders.stock;

import com.sack.rpgroll.traders.model.RestockRule;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.storage.UsageRow;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Usos de cada intercambio por ámbito, reposición, límites del día y reservas. Solo en el hilo principal.
 * <p>
 * La ventana de reposición empieza en el primer uso tras estar lleno y se guarda con hora absoluta, así que
 * reiniciar el servidor no repone nada antes de tiempo.
 */
public final class StockService {

    /** El intercambio de las filas que cuentan todo lo hecho con un comerciante. */
    private static final String ANY_TRADE = "*";

    private final TradeStore store;
    private final Clock clock;
    private final Duration reserveFor;
    private final ZoneId zone;
    private final Map<String, UsageRow> usage = new HashMap<>();
    private final Map<UUID, Reservation> reservations = new HashMap<>();

    public StockService(TradeStore store, Clock clock, Duration reserveFor, ZoneId zone) {
        this.store = store;
        this.clock = clock;
        this.reserveFor = reserveFor;
        this.zone = zone;
    }

    private static String id(StockKey key, String tradeId) {
        return key.value() + "|" + tradeId;
    }

    public void load() {
        usage.clear();
        for (UsageRow r : store.allUsage()) {
            usage.put(id(new StockKey(r.scopeKey()), r.tradeId()), r);
        }
        delete(r -> r.scopeKey().startsWith("day:") && !today(r.windowStart()));
    }

    /** Usos antes de agotarse; 0 = sin límite. */
    private static int limit(TradeDef trade) {
        return trade.kind() == TradeKind.UNIQUE ? 1 : trade.maxUses();
    }

    private Restock.State state(StockKey key, TraderVisit visit, TradeDef trade) {
        String id = id(key, trade.id());
        UsageRow r = usage.get(id);
        long now = clock.millis();
        if (r == null) {
            return new Restock.State(0, now, OptionalLong.empty());
        }
        if (r.windowStart() > now) {
            // El reloj se atrasó: se apunta la ventana nueva, o se iría corriendo hasta alcanzar la hora de antes.
            r = new UsageRow(r.scopeKey(), r.tradeId(), r.used(), now);
            save(id, r);
        }
        RestockRule rule = trade.kind() == TradeKind.UNIQUE ? null : StockKey.rule(visit, trade).restock();
        return Restock.at(rule, r.used(), r.windowStart(), now, zone, id);
    }

    private void save(String id, UsageRow row) {
        usage.put(id, row);
        store.saveUsage(row);
    }

    /** Veces que le quedan a {@code player}; las reservas vivas de otros jugadores restan, la suya no. */
    public int remaining(TraderVisit visit, TradeDef trade, UUID player) {
        return Math.min(stockLeft(visit, trade, player), dayLeft(visit, trade, player));
    }

    private int stockLeft(TraderVisit visit, TradeDef trade, UUID player) {
        int limit = limit(trade);
        if (limit == 0) {
            return Integer.MAX_VALUE;
        }
        StockKey key = StockKey.of(visit, trade, player);
        int reserved = 0;
        for (Reservation r : reservations.values()) {
            if (!r.player().equals(player) && r.key().equals(key) && r.tradeId().equals(trade.id())
                    && r.expires().isAfter(clock.instant())) {
                reserved += r.times();
            }
        }
        return Math.max(0, limit - state(key, visit, trade).used() - reserved);
    }

    private static StockKey dayKey(TraderVisit visit, UUID player) {
        return new StockKey("day:" + player + ":" + visit.trader().id());
    }

    private static int tradePerDay(TradeDef trade) {
        return trade.stock() == null ? 0 : trade.stock().perDay();
    }

    private int dayLeft(TraderVisit visit, TradeDef trade, UUID player) {
        return Math.min(dayLeft(visit, trade.id(), tradePerDay(trade), player),
                dayLeft(visit, ANY_TRADE, visit.trader().stock().perDay(), player));
    }

    private int dayLeft(TraderVisit visit, String tradeId, int perDay, UUID player) {
        return perDay == 0 ? Integer.MAX_VALUE
                : Math.max(0, perDay - usedToday(id(dayKey(visit, player), tradeId)));
    }

    private int usedToday(String id) {
        UsageRow r = usage.get(id);
        return r != null && today(r.windowStart()) ? r.used() : 0;
    }

    private LocalDate date(long millis) {
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate();
    }

    private boolean today(long millis) {
        return date(millis).equals(date(clock.millis()));
    }

    /** Cuándo vuelve a haber; vacío si no hay nada que esperar o no se repone solo. */
    public Optional<Instant> restockAt(TraderVisit visit, TradeDef trade, UUID player) {
        OptionalLong next = state(StockKey.of(visit, trade, player), visit, trade).next();
        Optional<Instant> stock = next.isPresent() ? Optional.of(Instant.ofEpochMilli(next.getAsLong()))
                : Optional.empty();
        if (dayLeft(visit, trade, player) > 0) {
            return stock;
        }
        Instant tomorrow = date(clock.millis()).plusDays(1).atStartOfDay(zone).toInstant();
        if (stockLeft(visit, trade, player) > 0) {
            return Optional.of(tomorrow);
        }
        return stock.map(s -> s.isAfter(tomorrow) ? s : tomorrow);
    }

    /** Aparta {@code times} usos para el jugador (sustituye su reserva anterior); vacío si no quedan. */
    public Optional<Reservation> reserve(TraderVisit visit, TradeDef trade, UUID player, int times) {
        reservations.remove(player);
        if (times < 1 || remaining(visit, trade, player) < times) {
            return Optional.empty();
        }
        Reservation r = new Reservation(StockKey.of(visit, trade, player), trade.id(), player, times,
                clock.instant().plus(reserveFor));
        reservations.put(player, r);
        return Optional.of(r);
    }

    public void release(UUID player) {
        reservations.remove(player);
    }

    public void releaseAll() {
        reservations.clear();
    }

    /** Descuenta {@code times} usos y los guarda. Lo que no tiene límite no se apunta. */
    public void consume(TraderVisit visit, TradeDef trade, UUID player, int times) {
        if (limit(trade) > 0) {
            StockKey key = StockKey.of(visit, trade, player);
            Restock.State s = state(key, visit, trade);
            save(id(key, trade.id()), new UsageRow(key.value(), trade.id(), s.used() + times,
                    s.used() == 0 ? clock.millis() : s.windowStart()));
        }
        if (tradePerDay(trade) > 0) {
            countToday(visit, trade.id(), player, times);
        }
        if (visit.trader().stock().perDay() > 0) {
            countToday(visit, ANY_TRADE, player, times);
        }
    }

    private void countToday(TraderVisit visit, String tradeId, UUID player, int times) {
        StockKey key = dayKey(visit, player);
        String id = id(key, tradeId);
        save(id, new UsageRow(key.value(), tradeId, usedToday(id) + times, clock.millis()));
    }

    /** Lo que queda de lo que hubo al principio, de 0 a 1. No cuenta las reservas. Sin límite, 1. */
    public double ratio(TraderVisit visit, TradeDef trade, UUID player) {
        int limit = limit(trade);
        if (limit == 0) {
            return 1;
        }
        int used = state(StockKey.of(visit, trade, player), visit, trade).used();
        return Math.clamp((limit - used) / (double) limit, 0, 1);
    }

    /** Repone a ese comerciante en todos sus ámbitos. Ni los límites del día ni los únicos. */
    public void restock(String traderId, Collection<TradeDef> trades) {
        Set<String> ids = new HashSet<>();
        trades.forEach(t -> ids.add(t.id()));
        delete(r -> new StockKey(r.scopeKey()).belongsTo(traderId)
                || r.scopeKey().equals("global") && ids.contains(r.tradeId()));
    }

    /** Un comerciante que ya no está en el mundo. */
    public void forget(UUID instance) {
        delete(r -> instance.equals(new StockKey(r.scopeKey()).instance()));
    }

    /** Olvida a todos los ejemplares que no estén aquí: los de paso de antes de reiniciar. */
    public void keepOnly(Set<UUID> instances) {
        delete(r -> {
            UUID instance = new StockKey(r.scopeKey()).instance();
            return instance != null && !instances.contains(instance);
        });
    }

    private void delete(Predicate<UsageRow> which) {
        usage.values().removeIf(r -> {
            if (!which.test(r)) {
                return false;
            }
            store.deleteUsage(r.scopeKey(), r.tradeId());
            return true;
        });
    }
}
