package com.sack.rpgroll.traders.pricing;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Presupuestos vivos. Cada uno se puede consumir una sola vez, solo por su jugador y antes de caducar. */
public final class QuoteBook {

    private final Clock clock;
    private final Duration ttl;
    private final Map<UUID, Quote> quotes = new ConcurrentHashMap<>();

    public QuoteBook(Clock clock, Duration ttl) {
        this.clock = clock;
        this.ttl = ttl;
    }

    public Quote issue(UUID player, String trader, String trade, int times, double unitPrice) {
        quotes.values().removeIf(q -> !q.expires().isAfter(clock.instant()));
        Quote q = new Quote(UUID.randomUUID(), player, trader, trade, times, unitPrice, clock.instant().plus(ttl));
        quotes.put(q.id(), q);
        return q;
    }

    /** Devuelve y borra el presupuesto; vacío si no existe, es de otro jugador o caducó. */
    public Optional<Quote> consume(UUID quoteId, UUID player) {
        Quote q = quotes.get(quoteId);
        if (q == null || !q.player().equals(player)) {
            return Optional.empty();
        }
        quotes.remove(quoteId);
        return q.expires().isAfter(clock.instant()) ? Optional.of(q) : Optional.empty();
    }
}
