package com.sack.rpgroll.traders.stock;

import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.storage.TradeStore;
import com.sack.rpgroll.traders.storage.UsageRow;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Usos de cada intercambio por ámbito, reposición y reservas. Solo en el hilo principal.
 * <p>
 * La ventana de reposición empieza en el primer uso tras estar lleno y se guarda con hora absoluta, así que
 * reiniciar el servidor no repone nada antes de tiempo.
 */
public final class StockService {

    private final TradeStore store;
    private final Clock clock;
    private final Duration reserveFor;
    private final Map<String, UsageRow> usage = new HashMap<>();
    private final Map<UUID, Reservation> reservations = new HashMap<>();

    public StockService(TradeStore store, Clock clock, Duration reserveFor) {
        this.store = store;
        this.clock = clock;
        this.reserveFor = reserveFor;
    }

    private static String id(StockKey key, String tradeId) {
        return key.value() + "|" + tradeId;
    }

    public void load() {
        usage.clear();
        for (UsageRow r : store.allUsage()) {
            usage.put(id(new StockKey(r.scopeKey()), r.tradeId()), r);
        }
    }

    /** Fila viva (dentro de su ventana) o vacío si no hay usos que cuenten. */
    private Optional<UsageRow> live(StockKey key, TraderDef trader, String tradeId) {
        UsageRow r = usage.get(id(key, tradeId));
        if (r == null) {
            return Optional.empty();
        }
        Duration every = trader.stock().restock() == null ? null : trader.stock().restock().every();
        if (every != null && !Instant.ofEpochMilli(r.windowStart()).plus(every).isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(r);
    }

    /** Usos que le quedan a {@code player}; las reservas vivas de otros jugadores restan, la suya no. */
    public int remaining(StockKey key, TraderDef trader, TradeDef trade, UUID player) {
        if (trade.maxUses() == 0) {
            return Integer.MAX_VALUE;
        }
        int used = live(key, trader, trade.id()).map(UsageRow::used).orElse(0);
        int reserved = 0;
        for (Reservation r : reservations.values()) {
            if (!r.player().equals(player) && r.key().equals(key) && r.tradeId().equals(trade.id())
                    && r.expires().isAfter(clock.instant())) {
                reserved += r.times();
            }
        }
        return Math.max(0, trade.maxUses() - used - reserved);
    }

    /** Cuándo se repone, si hay usos contando y el comerciante se repone solo. */
    public Optional<Instant> restockAt(StockKey key, TraderDef trader, TradeDef trade) {
        Duration every = trader.stock().restock() == null ? null : trader.stock().restock().every();
        if (every == null) {
            return Optional.empty();
        }
        return live(key, trader, trade.id()).map(r -> Instant.ofEpochMilli(r.windowStart()).plus(every));
    }

    /** Aparta {@code times} usos para el jugador (sustituye su reserva anterior); vacío si no quedan. */
    public Optional<Reservation> reserve(StockKey key, TraderDef trader, TradeDef trade, UUID player, int times) {
        reservations.remove(player);
        if (times < 1 || remaining(key, trader, trade, player) < times) {
            return Optional.empty();
        }
        Reservation r = new Reservation(key, trade.id(), player, times, clock.instant().plus(reserveFor));
        reservations.put(player, r);
        return Optional.of(r);
    }

    public void release(UUID player) {
        reservations.remove(player);
    }

    public void releaseAll() {
        reservations.clear();
    }

    /** Descuenta {@code times} usos y lo guarda. Sin límite de usos no guarda nada. */
    public void consume(StockKey key, TraderDef trader, TradeDef trade, int times) {
        if (trade.maxUses() == 0) {
            return;
        }
        UsageRow next = live(key, trader, trade.id())
                .map(r -> new UsageRow(r.scopeKey(), r.tradeId(), r.used() + times, r.windowStart()))
                .orElseGet(() -> new UsageRow(key.value(), trade.id(), times, clock.millis()));
        usage.put(id(key, trade.id()), next);
        store.saveUsage(next);
    }

    /** Borra los usos de ese comerciante en todos sus ámbitos. */
    public void restock(String traderId) {
        usage.values().removeIf(r -> {
            if (new StockKey(r.scopeKey()).belongsTo(traderId)) {
                store.deleteUsage(r.scopeKey(), r.tradeId());
                return true;
            }
            return false;
        });
    }
}
