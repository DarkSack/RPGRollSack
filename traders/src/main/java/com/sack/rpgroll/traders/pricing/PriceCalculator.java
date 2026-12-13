package com.sack.rpgroll.traders.pricing;

import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;

import java.util.OptionalDouble;

/** Precio de una unidad de intercambio. En la fase 2 es el base limitado a [min, max]; la fórmula llega en la 0.4. */
public final class PriceCalculator {

    private PriceCalculator() {
    }

    public static OptionalDouble price(TradeDef trade) {
        PriceDef p = trade.price();
        if (p == null || !Double.isFinite(p.base())) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(Math.clamp(p.base(), p.min(), p.max()));
    }
}
