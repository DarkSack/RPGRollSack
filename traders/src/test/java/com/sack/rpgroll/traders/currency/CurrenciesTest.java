package com.sack.rpgroll.traders.currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.junit.jupiter.api.Test;

import java.util.UUID;

class CurrenciesTest {

    @Test
    void prefersEconomyThenVaultThenNone() {
        assertInstanceOf(EconomyCurrency.class, Currencies.select(true, true));
        assertInstanceOf(EconomyCurrency.class, Currencies.select(true, false));
        assertInstanceOf(VaultCurrency.class, Currencies.select(false, true));
        CurrencyAdapter none = Currencies.select(false, false);
        assertInstanceOf(NoCurrency.class, none);
        assertEquals(CurrencyResult.UNAVAILABLE, none.withdraw(UUID.randomUUID(), null, 1, true, "d"));
        assertEquals(CurrencyResult.UNAVAILABLE, none.deposit(UUID.randomUUID(), null, 1, false, "d"));
    }
}
