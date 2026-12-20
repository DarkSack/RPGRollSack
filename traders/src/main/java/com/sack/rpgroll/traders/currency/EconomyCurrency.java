package com.sack.rpgroll.traders.currency;

import com.sack.rpgroll.economy.api.EconomyAPI;
import com.sack.rpgroll.economy.api.WalletBackend;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.ledger.TransactionType;
import com.sack.rpgroll.economy.wallet.EconomyResult;
import com.sack.rpgroll.economy.wallet.WalletService;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Monedas de RPGRoll-Economy. Única clase que toca Economy: solo se carga si el plugin está activo. La billetera
 * apunta cada movimiento en su libro con la descripción que se le pasa; aquí no se apunta nada más.
 */
public final class EconomyCurrency implements CurrencyAdapter {

    private final Supplier<WalletService> wallet;
    private final Supplier<CurrencyManager> currencies;

    /** Se pide a EconomyAPI en cada llamada: sobrevive a un reload de Economy. */
    public EconomyCurrency() {
        this(() -> EconomyAPI.get().wallet(), () -> EconomyAPI.get().currencies());
    }

    EconomyCurrency(Supplier<WalletService> wallet, Supplier<CurrencyManager> currencies) {
        this.wallet = wallet;
        this.currencies = currencies;
    }

    @Override
    public String name() {
        return "RPGRoll-Economy";
    }

    private String realId(String currency) {
        return currency != null ? currency : currencies.get().defaultCurrency().id();
    }

    @Override
    public String id(String currency) {
        try {
            return realId(currency);
        } catch (RuntimeException e) {
            return ""; // Economy recargando: sin moneda no se cobra ni se paga nada
        }
    }

    @Override
    public CurrencyResult check(UUID player, String currency, double amount) {
        try {
            String id = realId(currency);
            WalletService w = wallet.get();
            if (!Double.isFinite(amount)) {
                return CurrencyResult.UNAVAILABLE;
            }
            if (w.has(player, id, amount)) {
                return CurrencyResult.SUCCESS;
            }
            if (currencies.get().get(id).isEmpty()) {
                return CurrencyResult.UNKNOWN_CURRENCY;
            }
            // has() también dice que no con el almacén compartido caído: solo su saldo NaN lo distingue.
            WalletBackend backend = w.backend();
            return backend != null && backend.handles(id) && !Double.isFinite(backend.balance(player, id))
                    ? CurrencyResult.UNAVAILABLE : CurrencyResult.INSUFFICIENT_FUNDS;
        } catch (RuntimeException e) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public CurrencyResult withdraw(UUID player, String currency, double amount, boolean buying, String description) {
        try {
            return map(wallet.get().withdraw(player, realId(currency), amount, type(buying), description));
        } catch (RuntimeException e) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public CurrencyResult deposit(UUID player, String currency, double amount, boolean buying, String description) {
        try {
            return map(wallet.get().deposit(player, realId(currency), amount, type(buying), description));
        } catch (RuntimeException e) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public String format(String currency, double amount) {
        try {
            String id = realId(currency);
            return currencies.get().get(id).map(c -> c.format(amount))
                    .orElseGet(() -> String.format(Locale.ROOT, "%.2f %s", amount, id));
        } catch (RuntimeException e) {
            return String.format(Locale.ROOT, "%.2f", amount);
        }
    }

    private static TransactionType type(boolean buying) {
        return buying ? TransactionType.MARKET_BUY : TransactionType.MARKET_SELL;
    }

    private static CurrencyResult map(EconomyResult r) {
        return switch (r) {
            case SUCCESS -> CurrencyResult.SUCCESS;
            case INSUFFICIENT_FUNDS -> CurrencyResult.INSUFFICIENT_FUNDS;
            case UNKNOWN_CURRENCY -> CurrencyResult.UNKNOWN_CURRENCY;
            case LOCKED, INVALID_AMOUNT, LIMIT_EXCEEDED, UNAVAILABLE -> CurrencyResult.UNAVAILABLE;
        };
    }
}
