package com.sack.rpgroll.traders.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.economy.market.MarketEngine;
import com.sack.rpgroll.economy.market.MarketProduct;
import com.sack.rpgroll.economy.market.MarketProductManager;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.PriceDef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class EconomyMarketTest {

    final MarketProductManager products = mock(MarketProductManager.class);
    final MarketEngine engine = mock(MarketEngine.class);
    final MarketProduct wheat = mock(MarketProduct.class);
    final List<String> warnings = new ArrayList<>();
    final EconomyMarket market = new EconomyMarket(() -> products, () -> engine, c -> c == null ? "gold" : c,
            warnings::add);

    EconomyMarketTest() {
        when(products.get("WHEAT")).thenReturn(Optional.of(wheat));
        when(wheat.currencyId()).thenReturn("gold");
        when(wheat.basePrice()).thenReturn(10.0);
        when(engine.price(wheat)).thenReturn(12.0);
        when(engine.price(any(MarketProduct.class), any())).thenReturn(12.0);
    }

    static PriceDef price(String currency, String product) {
        return new PriceDef(currency, 0, 0, Double.MAX_VALUE, product, 8);
    }

    @Test
    void basePriceIsTheAnchorAndTheMarketTheCurrent() {
        assertEquals(new Reference(80, 96, true), market.reference(price(null, "WHEAT"), null).orElseThrow());
        // Una región donde vale la mitad baja los dos.
        when(engine.price(any(MarketProduct.class), any())).thenReturn(6.0);
        assertEquals(new Reference(40, 48, true), market.reference(price("gold", "WHEAT"), null).orElseThrow());
    }

    @Test
    void withoutThatProductOrCurrencyItWarnsOnce() {
        for (int i = 0; i < 2; i++) {
            assertTrue(market.reference(price(null, "GONE"), null).isEmpty());
            assertTrue(market.reference(price("gems", "WHEAT"), null).isEmpty());
        }
        assertEquals(2, warnings.size(), warnings.toString());
        assertTrue(market.reference(price(null, null), null).isEmpty());
        assertEquals(2, warnings.size());
    }

    @Test
    void economyFailingIsTheSameAsNotHavingIt() {
        when(engine.price(any(MarketProduct.class), any())).thenThrow(new IllegalStateException("recargando"));
        assertTrue(market.reference(price(null, "WHEAT"), null).isEmpty());
        org.mockito.Mockito.doThrow(new IllegalStateException("disco")).when(engine).recordBuy("WHEAT", 8);
        market.record(price(null, "WHEAT"), Direction.SELL_TO_PLAYER, 1);
        assertTrue(new EconomyMarket(() -> {
            throw new IllegalStateException("apagado");
        }, () -> engine, c -> c, warnings::add).reference(price(null, "WHEAT"), null).isEmpty());
    }

    @Test
    void oneWritePerOperation() {
        market.record(price(null, "WHEAT"), Direction.SELL_TO_PLAYER, 5);
        market.record(price(null, "WHEAT"), Direction.BUY_FROM_PLAYER, 3);
        verify(engine).recordBuy("WHEAT", 40);
        verify(engine).recordSell("WHEAT", 24);
        verifyNoMoreInteractions(engine);
    }
}
