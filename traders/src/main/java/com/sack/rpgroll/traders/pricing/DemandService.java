package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.registry.EconomySettings;
import com.sack.rpgroll.traders.storage.DemandRow;
import com.sack.rpgroll.traders.storage.TradeStore;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * La demanda propia de los intercambios sin {@code price.market}. La presión es una fracción del precio: sube con cada
 * intercambio y se queda en la mitad cada {@code half-life}. Solo en el hilo principal.
 */
public final class DemandService {

    private static final long HOUR = Duration.ofHours(1).toMillis();

    private final TradeStore store;
    private final Clock clock;
    private final Supplier<EconomySettings> settings;
    private final Map<String, DemandRow> rows = new HashMap<>();

    public DemandService(TradeStore store, Clock clock, Supplier<EconomySettings> settings) {
        this.store = store;
        this.clock = clock;
        this.settings = settings;
    }

    private static String id(String trader, String trade) {
        return trader + "|" + trade;
    }

    public void load() {
        rows.clear();
        store.allDemand().forEach(r -> rows.put(id(r.trader(), r.trade()), r));
    }

    /** De 0 a {@code demand.max}. */
    public double pressure(String trader, String trade) {
        EconomySettings.Demand d = settings.get().demand();
        DemandRow r = rows.get(id(trader, trade));
        if (!d.enabled() || r == null) {
            return 0;
        }
        // Reloj atrasado: no ha pasado tiempo, así que ni baja ni sube.
        long elapsed = Math.max(0, clock.millis() - r.updatedAt());
        return Math.min(d.max(), r.value() * Math.pow(0.5, (double) elapsed / d.halfLife().toMillis()));
    }

    public void record(String trader, String trade, int times) {
        EconomySettings.Demand d = settings.get().demand();
        if (!d.enabled()) {
            return;
        }
        long now = clock.millis();
        DemandRow r = rows.get(id(trader, trade));
        boolean sameHour = r != null && now >= r.windowStart() && now - r.windowStart() < HOUR;
        double already = sameHour ? r.windowChange() : 0;
        double before = pressure(trader, trade);
        double up = Math.max(0, Math.min(times * d.perTrade(),
                Math.min(d.maxPerHour() - already, d.max() - before)));
        DemandRow next = new DemandRow(trader, trade, before + up, now, sameHour ? r.windowStart() : now, already + up);
        rows.put(id(trader, trade), next);
        store.saveDemand(next);
    }

    /** {@code price.base} movido por la demanda: encarece lo que el jugador compra y abarata lo que vende. */
    public Reference reference(String trader, TradeDef trade) {
        double anchor = trade.price().base();
        double pressure = pressure(trader, trade.id());
        return new Reference(anchor,
                anchor * (trade.direction() == Direction.SELL_TO_PLAYER ? 1 + pressure : 1 - pressure));
    }
}
