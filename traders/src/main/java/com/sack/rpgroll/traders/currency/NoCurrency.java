package com.sack.rpgroll.traders.currency;

import java.util.Locale;
import java.util.UUID;

/** Sin Economy ni Vault: los intercambios con dinero salen desactivados. */
public final class NoCurrency implements CurrencyAdapter {

    @Override
    public String name() {
        return "ninguna";
    }

    @Override
    public CurrencyResult check(UUID player, String currency, double amount) {
        return CurrencyResult.UNAVAILABLE;
    }

    @Override
    public CurrencyResult withdraw(UUID player, String currency, double amount, boolean buying, String description) {
        return CurrencyResult.UNAVAILABLE;
    }

    @Override
    public CurrencyResult deposit(UUID player, String currency, double amount, boolean buying, String description) {
        return CurrencyResult.UNAVAILABLE;
    }

    @Override
    public String format(String currency, double amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }

    @Override
    public boolean available() {
        return false;
    }
}
