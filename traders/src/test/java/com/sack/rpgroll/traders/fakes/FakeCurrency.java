package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.currency.CurrencyAdapter;
import com.sack.rpgroll.traders.currency.CurrencyResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Una sola moneda en memoria; {@code forced} hace fallar cobros y pagos con ese resultado. Como Economy, rechaza
 * mover 0 o menos.
 */
public final class FakeCurrency implements CurrencyAdapter {

    public final Map<UUID, Double> balance = new HashMap<>();
    public final List<String> calls = new ArrayList<>();
    public CurrencyResult forced;

    public double of(UUID player) {
        return balance.getOrDefault(player, 0.0);
    }

    @Override
    public String name() {
        return "falsa";
    }

    @Override
    public CurrencyResult check(UUID player, String currency, double amount) {
        return of(player) >= amount ? CurrencyResult.SUCCESS : CurrencyResult.INSUFFICIENT_FUNDS;
    }

    @Override
    public CurrencyResult withdraw(UUID player, String currency, double amount, boolean buying, String description) {
        calls.add("withdraw " + amount + " buying=" + buying + " " + description);
        if (forced != null) {
            return forced;
        }
        if (amount <= 0) {
            return CurrencyResult.UNAVAILABLE;
        }
        if (of(player) < amount) {
            return CurrencyResult.INSUFFICIENT_FUNDS;
        }
        balance.put(player, of(player) - amount);
        return CurrencyResult.SUCCESS;
    }

    @Override
    public CurrencyResult deposit(UUID player, String currency, double amount, boolean buying, String description) {
        calls.add("deposit " + amount + " buying=" + buying + " " + description);
        if (forced != null) {
            return forced;
        }
        if (amount <= 0) {
            return CurrencyResult.UNAVAILABLE;
        }
        balance.put(player, of(player) + amount);
        return CurrencyResult.SUCCESS;
    }

    @Override
    public String id(String currency) {
        return currency == null ? "" : currency;
    }

    @Override
    public String format(String currency, double amount) {
        return amount + "$";
    }
}
