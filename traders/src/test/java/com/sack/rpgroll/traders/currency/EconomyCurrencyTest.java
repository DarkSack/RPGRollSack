package com.sack.rpgroll.traders.currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.economy.currency.Currency;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.ledger.TransactionType;
import com.sack.rpgroll.economy.wallet.EconomyResult;
import com.sack.rpgroll.economy.wallet.WalletService;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

class EconomyCurrencyTest {

    final WalletService wallet = mock(WalletService.class);
    final CurrencyManager currencies = mock(CurrencyManager.class);
    final EconomyCurrency economy = new EconomyCurrency(() -> wallet, () -> currencies);
    final UUID player = UUID.randomUUID();

    EconomyCurrencyTest() {
        Currency gold = new Currency("gold", "Oro", "G", 2, "GOLD_INGOT", "&6", 0, 1e9, null, 1, true);
        when(currencies.defaultCurrency()).thenReturn(gold);
    }

    @Test
    void mapsEveryEconomyResult() {
        Map<EconomyResult, CurrencyResult> expected = Map.of(
                EconomyResult.SUCCESS, CurrencyResult.SUCCESS,
                EconomyResult.INSUFFICIENT_FUNDS, CurrencyResult.INSUFFICIENT_FUNDS,
                EconomyResult.UNKNOWN_CURRENCY, CurrencyResult.UNKNOWN_CURRENCY,
                EconomyResult.LOCKED, CurrencyResult.UNAVAILABLE,
                EconomyResult.INVALID_AMOUNT, CurrencyResult.UNAVAILABLE,
                EconomyResult.LIMIT_EXCEEDED, CurrencyResult.UNAVAILABLE,
                EconomyResult.UNAVAILABLE, CurrencyResult.UNAVAILABLE);
        assertEquals(EconomyResult.values().length, expected.size());
        expected.forEach((from, to) -> {
            when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(from);
            when(wallet.deposit(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(from);
            assertEquals(to, economy.withdraw(player, "gold", 5, true, "d"), from.name());
            assertEquals(to, economy.deposit(player, "gold", 5, false, "d"), from.name());
        });
    }

    @Test
    void defaultCurrencyAndTransactionType() {
        when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.SUCCESS);
        when(wallet.deposit(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.SUCCESS);
        economy.withdraw(player, null, 120, true, "traders:blacksmith:blacksmith_pickaxe:tx");
        verify(wallet).withdraw(player, "gold", 120, TransactionType.MARKET_BUY,
                "traders:blacksmith:blacksmith_pickaxe:tx");
        economy.deposit(player, null, 24, false, "traders:farmer:farmer_wheat:tx");
        verify(wallet).deposit(player, "gold", 24, TransactionType.MARKET_SELL, "traders:farmer:farmer_wheat:tx");
    }

    @Test
    void nanBalanceIsNotEnough() {
        when(wallet.has(eq(player), eq("gold"), anyDouble())).thenReturn(true);
        assertFalse(economy.has(player, null, Double.NaN));
        when(wallet.has(eq(player), eq("gold"), anyDouble())).thenReturn(false);
        assertFalse(economy.has(player, "gold", 5));
    }

    @Test
    void economyThatThrowsIsUnavailable() {
        when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString()))
                .thenThrow(new IllegalStateException("backend caído"));
        assertEquals(CurrencyResult.UNAVAILABLE, economy.withdraw(player, "gold", 5, true, "d"));
        EconomyCurrency notReady = new EconomyCurrency(() -> {
            throw new IllegalStateException("RPGRoll-Economy todavía no está listo.");
        }, () -> currencies);
        assertEquals(CurrencyResult.UNAVAILABLE, notReady.withdraw(player, "gold", 5, true, "d"));
        assertFalse(notReady.has(player, "gold", 1));
    }
}
