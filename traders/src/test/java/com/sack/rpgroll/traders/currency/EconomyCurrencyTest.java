package com.sack.rpgroll.traders.currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.economy.api.WalletBackend;
import com.sack.rpgroll.economy.currency.Currency;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.ledger.TransactionType;
import com.sack.rpgroll.economy.wallet.EconomyResult;
import com.sack.rpgroll.economy.wallet.WalletService;
import com.sack.rpgroll.traders.fakes.FakeInventory;
import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.trade.TradeOutcome;
import com.sack.rpgroll.traders.trade.TradeRequest;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

class EconomyCurrencyTest {

    final WalletService wallet = mock(WalletService.class);
    final CurrencyManager currencies = mock(CurrencyManager.class);
    final EconomyCurrency economy = new EconomyCurrency(() -> wallet, () -> currencies);
    final UUID player = UUID.randomUUID();

    final Currency gold = new Currency("gold", "Oro", "G", 2, "GOLD_INGOT", "&6", 0, 1e9, null, 1, true);

    EconomyCurrencyTest() {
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
        assertEquals(CurrencyResult.UNAVAILABLE, economy.check(player, null, Double.NaN));
        when(wallet.has(eq(player), eq("gold"), anyDouble())).thenReturn(false);
        assertEquals(CurrencyResult.UNKNOWN_CURRENCY, economy.check(player, "gold", 5));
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
        assertEquals(CurrencyResult.UNAVAILABLE, notReady.check(player, "gold", 1));
    }

    /** Comprar el pico del herrero con esta moneda, llevando el hierro encima. */
    TradeOutcome buyPickaxe(EconomyCurrency currency) {
        MutableClock clock = new MutableClock();
        MemoryTradeStore store = new MemoryTradeStore();
        QuoteBook quotes = new QuoteBook(clock, Duration.ofSeconds(30));
        TradeTransactionService service = new TradeTransactionService(store,
                new StockService(store, clock, Duration.ofSeconds(15), java.time.ZoneOffset.UTC), quotes, currency, FakeItems.factory(),
                FakeItems.codec(), clock, 0.0);
        UUID quote = quotes.issue(player, "blacksmith", "blacksmith_pickaxe", 1, 120).id();
        return service.execute(new TradeRequest(player, Fixtures.trader("blacksmith"),
                Fixtures.trade("blacksmith_pickaxe"), quote, new FakeInventory().with("iron_ingot", 3)));
    }

    @Test
    void buyingWithEconomyDownSaysSoInsteadOfNotEnoughMoney() {
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, buyPickaxe(new EconomyCurrency(() -> {
            throw new IllegalStateException("RPGRoll-Economy todavía no está listo.");
        }, () -> currencies)));
        // Dinero compartido de la network caído: Economy responde que no tiene, pero el almacén dice NaN.
        when(currencies.get("gold")).thenReturn(Optional.of(gold));
        WalletBackend backend = mock(WalletBackend.class);
        when(backend.handles("gold")).thenReturn(true);
        when(backend.balance(player, "gold")).thenReturn(Double.NaN);
        when(wallet.backend()).thenReturn(backend);
        assertEquals(TradeOutcome.ECONOMY_UNAVAILABLE, buyPickaxe(economy));
        when(backend.balance(player, "gold")).thenReturn(5.0);
        assertEquals(TradeOutcome.INSUFFICIENT_FUNDS, buyPickaxe(economy));
    }
}
