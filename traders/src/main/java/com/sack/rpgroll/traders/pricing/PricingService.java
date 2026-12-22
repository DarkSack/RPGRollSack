package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.traders.integration.Moments;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.EconomySettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.trade.OfferSchedule;
import org.bukkit.Location;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * El precio de un intercambio; el único sitio donde se calcula.
 * <p>
 * Regla que no se puede romper: comprar y vender lo mismo al mismo comerciante nunca deja ganancia. Por eso la
 * demanda solo encarece lo que el jugador compra y solo abarata lo que vende, y lo que paga el comerciante se mide
 * contra lo más barato que cualquiera podría comprarle eso mismo.
 */
public final class PricingService {

    /** De dónde sale el precio de referencia: el mercado de Economy o {@code price.base} con la demanda propia. */
    public interface References {
        Reference of(TraderDef trader, TradeDef trade, Location at);

        /** Se hizo {@code times} veces: mueve la demanda. */
        void record(TraderDef trader, TradeDef trade, int times);
    }

    private final Supplier<EconomySettings> settings;
    private final TraderRegistry registry;
    private final StockService stock;
    private final OfferSchedule schedule;
    private final References references;
    private final UnaryOperator<String> currencyId;
    private final Moments moments;

    /** @param currencyId el id real de una moneda ({@code null} = la que sea por defecto) */
    public PricingService(Supplier<EconomySettings> settings, TraderRegistry registry, StockService stock,
                          OfferSchedule schedule, References references, UnaryOperator<String> currencyId,
                          Moments moments) {
        this.settings = settings;
        this.registry = registry;
        this.stock = stock;
        this.schedule = schedule;
        this.references = references;
        this.currencyId = currencyId;
        this.moments = moments;
    }

    /** Vacío si el intercambio no mueve dinero o su precio no es un número. */
    public OptionalDouble price(TraderVisit visit, TradeDef trade, Customer customer) {
        if (trade.price() == null) {
            return OptionalDouble.empty();
        }
        TraderDef trader = visit.trader();
        Reference r = references.of(trader, trade, customer.at());
        double special = schedule.special(trader, trade).map(OfferSchedule.Special::discount).orElse(0.0);
        double scarcity = settings.get().stockFactor() * (1 - stock.ratio(visit, trade, customer.id()));
        double discount = customer.discount() + special;
        double now = moment(trade.price(), r.market(), customer.at());
        return trade.direction() == Direction.SELL_TO_PLAYER
                ? buy(trader, trade, worst(r, true) * now, scarcity, discount)
                : sell(trader, trade, worst(r, false) * now, scarcity, discount, customer.at());
    }

    /** Para apuntar lo vendido o comprado; un intercambio sin dinero no mueve nada. */
    public void record(TraderDef trader, TradeDef trade, int times) {
        if (trade.price() != null && times > 0) {
            references.record(trader, trade, times);
        }
    }

    /** La oferta activa, con su descuento ya recortado a {@code max-discount}. */
    public Optional<OfferSchedule.Special> special(TraderDef trader, TradeDef trade) {
        return schedule.special(trader, trade)
                .map(s -> new OfferSchedule.Special(limited(s.discount()), s.until()));
    }

    /** Lo menos que puede costar: descuento completo, sin demanda, con el stock lleno y en su mejor estación y evento. */
    public OptionalDouble lowestBuy(TraderDef trader, TradeDef trade, Location at) {
        if (trade.price() == null) {
            return OptionalDouble.empty();
        }
        Reference r = references.of(trader, trade, at);
        return buy(trader, trade, r.anchor() * someday(trade.price(), r.market(), Math::min), 0,
                settings.get().maxDiscount());
    }

    /** Lo más que puede pagar: igual, a favor del jugador. */
    public OptionalDouble highestSell(TraderDef trader, TradeDef trade, Location at) {
        if (trade.price() == null) {
            return OptionalDouble.empty();
        }
        Reference r = references.of(trader, trade, at);
        return sell(trader, trade, r.anchor() * someday(trade.price(), r.market(), Math::max), 0,
                settings.get().maxDiscount(), at);
    }

    /** El peor para el jugador de los dos: la demanda nunca le mejora el precio. */
    private static double worst(Reference r, boolean buying) {
        if (!Double.isFinite(r.current())) {
            return r.anchor();
        }
        return buying ? Math.max(r.anchor(), r.current()) : Math.min(r.anchor(), r.current());
    }

    /** Por cuánto se multiplica ahora, por la estación y los eventos de ahí. */
    private double moment(PriceDef p, boolean market, Location at) {
        double all = market || p.seasons().isEmpty() ? 1
                : moments.season(at).map(s -> p.seasons().getOrDefault(s, 1.0)).orElse(1.0);
        if (!p.events().isEmpty() && at != null) {
            for (String event : moments.events(at.getWorld().getName())) {
                all *= p.events().getOrDefault(event, 1.0);
            }
        }
        return all;
    }

    /** Por cuánto se puede llegar a multiplicar, como menos o como más: una estación, y cualquiera de los eventos. */
    private static double someday(PriceDef p, boolean market, DoubleBinaryOperator pick) {
        double season = market ? 1 : p.seasons().values().stream().mapToDouble(v -> v).reduce(1, pick);
        return season * p.events().values().stream().mapToDouble(v -> pick.applyAsDouble(1, v)).reduce(1, (a, b) -> a * b);
    }

    private double limited(double discount) {
        double max = settings.get().maxDiscount();
        return Double.isNaN(discount) ? 0 : Math.clamp(discount, -max, max);
    }

    private double multipliers(TraderDef trader, TradeDef trade) {
        return settings.get().rarity(trade.rarity()) * settings.get().level(trader.level());
    }

    private double clamp(double value, PriceDef p) {
        double max = Math.min(p.max(), settings.get().maxPrice());
        return Math.clamp(value, Math.min(p.min(), max), max);
    }

    private OptionalDouble buy(TraderDef trader, TradeDef trade, double reference, double scarcity, double discount) {
        if (!Double.isFinite(reference)) {
            return OptionalDouble.empty();
        }
        double raw = clamp(reference * multipliers(trader, trade) * (1 + scarcity) * (1 - limited(discount)),
                trade.price());
        // Hacia arriba: lo que se redondea nunca es a costa del comerciante. La millonésima absorbe el error de double.
        return OptionalDouble.of(Math.max(0, Math.ceil(raw * 100 - 1e-6) / 100));
    }

    private OptionalDouble sell(TraderDef trader, TradeDef trade, double reference, double scarcity, double discount,
                                Location at) {
        if (!Double.isFinite(reference)) {
            return OptionalDouble.empty();
        }
        double raw = clamp(reference * multipliers(trader, trade) * (1 - scarcity) * (1 + limited(discount)),
                trade.price());
        raw = Math.min(raw, resale(trader, trade, at));
        return OptionalDouble.of(Math.max(0, Math.floor(raw * 100 + 1e-6) / 100));
    }

    /** Lo más que se paga por algo que este mismo comerciante vende; infinito si no vende todo lo que se le entrega. */
    private double resale(TraderDef trader, TradeDef sold, Location at) {
        double total = 0;
        for (ItemStackDef cost : sold.costs()) {
            double cheapest = Stream.concat(registry.tradesOf(trader).stream(), registry.poolOf(trader).stream())
                    .filter(t -> sells(t, cost, sold.price()))
                    .mapToDouble(t -> lowestBuy(trader, t, at).orElse(Double.POSITIVE_INFINITY)
                            / t.result().getFirst().amount())
                    .min().orElse(Double.POSITIVE_INFINITY);
            total += cheapest * cost.amount();
        }
        return total * (1 - settings.get().minSpread());
    }

    /** ¿Da ese ítem solo a cambio de la misma moneda? Lo que pide además ítems lo mira el detector de arbitraje. */
    private boolean sells(TradeDef t, ItemStackDef item, PriceDef money) {
        return t.direction() == Direction.SELL_TO_PLAYER && t.price() != null && t.costs().isEmpty()
                && t.result().size() == 1 && t.result().getFirst().ref().equals(item.ref())
                && currencyId.apply(t.price().currency()).equals(currencyId.apply(money.currency()));
    }
}
