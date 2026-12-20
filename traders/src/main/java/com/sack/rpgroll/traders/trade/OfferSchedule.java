package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.util.Seeds;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** Qué intercambios tocan ahora y cuáles están de oferta. Sale de la hora: no hay nada que guardar. */
public final class OfferSchedule {

    /** @param discount de 0 a 1 */
    public record Special(double discount, Instant until) {
    }

    private final TraderRegistry registry;
    private final Clock clock;
    private final ZoneId zone;

    public OfferSchedule(TraderRegistry registry, Clock clock, ZoneId zone) {
        this.registry = registry;
        this.clock = clock;
        this.zone = zone;
    }

    /** Los fijos y, detrás, los de la rotación de este periodo. */
    public List<TradeDef> trades(TraderDef trader) {
        List<TradeDef> fixed = registry.tradesOf(trader);
        RotationDef rotation = trader.rotation();
        if (rotation == null) {
            return fixed;
        }
        List<TradeDef> pool = new ArrayList<>(registry.poolOf(trader));
        pool.removeAll(fixed);
        List<TradeDef> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, new Random(Seeds.of(trader.id() + "|" + period(rotation.every()))));
        Set<TradeDef> chosen = new HashSet<>(shuffled.subList(0, Math.min(rotation.show(), shuffled.size())));
        List<TradeDef> out = new ArrayList<>(fixed);
        pool.stream().filter(chosen::contains).forEach(out::add);
        return out;
    }

    public Optional<Instant> rotatesAt(TraderDef trader) {
        return Optional.ofNullable(trader.rotation()).map(r -> end(r.every()));
    }

    public Optional<Special> special(TraderDef trader, TradeDef trade) {
        SpecialDef s = trade.special();
        if (s == null || trade.price() == null) {
            return Optional.empty();
        }
        long seed = Seeds.of(trader.id() + "|" + trade.id() + "|" + period(s.duration()));
        return new Random(seed).nextDouble() < s.chance()
                ? Optional.of(new Special(s.discount(), end(s.duration()))) : Optional.empty();
    }

    private long offset() {
        return zone.getRules().getOffset(clock.instant()).getTotalSeconds() * 1000L;
    }

    /** Número de tramo, contando desde la medianoche del servidor: así uno de un día cambia a las 00:00. */
    private long period(Duration every) {
        return Math.floorDiv(clock.millis() + offset(), every.toMillis());
    }

    private Instant end(Duration every) {
        return Instant.ofEpochMilli((period(every) + 1) * every.toMillis() - offset());
    }
}
