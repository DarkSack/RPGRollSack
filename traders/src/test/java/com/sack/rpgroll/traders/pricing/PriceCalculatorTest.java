package com.sack.rpgroll.traders.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import org.junit.jupiter.api.Test;

import java.util.List;

class PriceCalculatorTest {

    static TradeDef withPrice(PriceDef price) {
        ItemStackDef one = new ItemStackDef(ItemRef.parse("dirt"), 1);
        return new TradeDef("t", Direction.SELL_TO_PLAYER, List.of(one), List.of(one), 0, "common",
                TradeKind.REPEATABLE, price, null, null);
    }

    @Test
    void clampsToMax() {
        assertEquals(80, PriceCalculator.price(withPrice(new PriceDef(null, 500, 20, 80, null, 0))).getAsDouble());
    }

    @Test
    void clampsToMin() {
        assertEquals(0, PriceCalculator.price(withPrice(new PriceDef(null, -5, 0, 10, null, 0))).getAsDouble());
    }

    @Test
    void hugeBaseClampsToMax() {
        assertEquals(1e6, PriceCalculator.price(withPrice(new PriceDef(null, 1e308, 0, 1e6, null, 0))).getAsDouble());
    }

    @Test
    void noPriceIsEmpty() {
        assertTrue(PriceCalculator.price(withPrice(null)).isEmpty());
        assertTrue(PriceCalculator.price(withPrice(new PriceDef(null, Double.NaN, 0, 10, null, 0))).isEmpty());
    }
}
