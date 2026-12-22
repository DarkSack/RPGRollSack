package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.model.RotationDef;
import com.sack.rpgroll.traders.model.SpecialDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.util.Periods;
import com.sack.rpgroll.traders.util.Seeds;

import java.time.Clock;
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
    private final Periods periods;

    public OfferSchedule(TraderRegistry registry, Clock clock, ZoneId zone) {
        this.registry = registry;
        this.periods = new Periods(clock, zone);
    }

    /** Los fijos y, detrás, los de la rotación de este periodo; ninguno si lo han apagado. */
    public List<TradeDef> trades(TraderDef trader) {
        if (registry.trader(trader.id()).isEmpty()) {
            return List.of();
        }
        List<TradeDef> fixed = registry.tradesOf(trader);
        RotationDef rotation = trader.rotation();
        if (rotation == null) {
            return fixed;
        }
        List<TradeDef> pool = new ArrayList<>(registry.poolOf(trader));
        pool.removeAll(fixed);
        List<TradeDef> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, new Random(Seeds.of(trader.id() + "|" + periods.index(rotation.every()))));
        Set<TradeDef> chosen = new HashSet<>(shuffled.subList(0, Math.min(rotation.show(), shuffled.size())));
        List<TradeDef> out = new ArrayList<>(fixed);
        pool.stream().filter(chosen::contains).forEach(out::add);
        return out;
    }

    public Optional<Instant> rotatesAt(TraderDef trader) {
        return Optional.ofNullable(trader.rotation()).map(r -> periods.end(r.every()));
    }

    public Optional<Special> special(TraderDef trader, TradeDef trade) {
        SpecialDef s = trade.special();
        if (s == null || trade.price() == null) {
            return Optional.empty();
        }
        long seed = Seeds.of(trader.id() + "|" + trade.id() + "|" + periods.index(s.duration()));
        return new Random(seed).nextDouble() < s.chance()
                ? Optional.of(new Special(s.discount(), periods.end(s.duration()))) : Optional.empty();
    }
}
