package com.sack.rpgroll.traders.trade;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** El mismo producto en varios comerciantes, el mejor trato primero. */
public final class PriceCompare {

    /** @param perUnit dinero por unidad; vacío si hay más cosas de por medio y el dinero no es todo el precio */
    public record Row(TraderDef trader, OfferView offer, OptionalDouble perUnit) {
    }

    private PriceCompare() {
    }

    /** Lo que se lleva el jugador si compra, o lo que entrega si vende. */
    public static Optional<ItemRef> product(TradeDef trade) {
        return side(trade).stream().map(ItemStackDef::ref).findFirst();
    }

    private static List<ItemStackDef> side(TradeDef trade) {
        return trade.direction() == Direction.SELL_TO_PLAYER ? trade.result() : trade.costs();
    }

    /**
     * Primero lo que se puede hacer ahora; dentro, lo que es solo dinero (la moneda por defecto antes que las demás, sin
     * mezclarlas) y al final los trueques. Lo roto no sale.
     *
     * @param currency el id real de una moneda; la de null es la de por defecto
     */
    public static List<Row> rows(ItemRef product, Direction direction, Collection<TraderDef> traders,
                                 Function<TraderDef, List<OfferView>> offers, UnaryOperator<String> currency) {
        List<Row> rows = new ArrayList<>();
        for (TraderDef trader : traders) {
            for (OfferView offer : offers.apply(trader)) {
                if (offer.state() != OfferState.BROKEN && offer.trade().direction() == direction) {
                    side(offer.trade()).stream().filter(i -> i.ref().equals(product)).findFirst()
                            .ifPresent(i -> rows.add(new Row(trader, offer, perUnit(offer, i.amount()))));
                }
            }
        }
        String main = currency.apply(null);
        Comparator<Row> byPrice = Comparator.comparingDouble(r -> r.perUnit().orElse(0));
        rows.sort(Comparator.comparing((Row r) -> r.offer().state() != OfferState.AVAILABLE)
                .thenComparing(r -> r.perUnit().isEmpty())
                .thenComparing(r -> !main.equals(currencyOf(r, currency)))
                .thenComparing(r -> currencyOf(r, currency))
                .thenComparing(direction == Direction.SELL_TO_PLAYER ? byPrice : byPrice.reversed()));
        return rows;
    }

    private static String currencyOf(Row r, UnaryOperator<String> currency) {
        return r.perUnit().isEmpty() ? "" : currency.apply(r.offer().trade().price().currency());
    }

    private static OptionalDouble perUnit(OfferView offer, int amount) {
        TradeDef trade = offer.trade();
        return offer.unitPrice().isEmpty() || trade.costs().size() + trade.result().size() != 1 ? OptionalDouble.empty()
                : OptionalDouble.of(offer.unitPrice().getAsDouble() / amount);
    }
}
