package com.sack.rpgroll.traders.currency;

import com.sack.rpgroll.common.integration.VaultEconomy;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Una sola moneda, la del proveedor de Vault (se ignora {@code currency}). El proveedor se busca en cada llamada:
 * si desaparece en caliente, todo responde UNAVAILABLE. Vault no tiene libro: el movimiento solo queda en el diario.
 */
public final class VaultCurrency implements CurrencyAdapter {

    @Override
    public String name() {
        return "Vault";
    }

    private static OfflinePlayer player(UUID id) {
        return Bukkit.getOfflinePlayer(id);
    }

    @Override
    public CurrencyResult check(UUID player, String currency, double amount) {
        try {
            Optional<Economy> e = VaultEconomy.get();
            if (e.isEmpty() || !Double.isFinite(amount)) {
                return CurrencyResult.UNAVAILABLE;
            }
            return e.get().has(player(player), amount) ? CurrencyResult.SUCCESS : CurrencyResult.INSUFFICIENT_FUNDS;
        } catch (RuntimeException ex) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public CurrencyResult withdraw(UUID player, String currency, double amount, boolean buying, String description) {
        try {
            Optional<Economy> e = VaultEconomy.get();
            if (e.isEmpty() || !Double.isFinite(amount) || amount < 0) {
                return CurrencyResult.UNAVAILABLE;
            }
            if (!e.get().has(player(player), amount)) {
                return CurrencyResult.INSUFFICIENT_FUNDS;
            }
            return e.get().withdrawPlayer(player(player), amount).transactionSuccess()
                    ? CurrencyResult.SUCCESS : CurrencyResult.UNAVAILABLE;
        } catch (RuntimeException ex) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public CurrencyResult deposit(UUID player, String currency, double amount, boolean buying, String description) {
        try {
            Optional<Economy> e = VaultEconomy.get();
            if (e.isEmpty() || !Double.isFinite(amount) || amount < 0) {
                return CurrencyResult.UNAVAILABLE;
            }
            return e.get().depositPlayer(player(player), amount).transactionSuccess()
                    ? CurrencyResult.SUCCESS : CurrencyResult.UNAVAILABLE;
        } catch (RuntimeException ex) {
            return CurrencyResult.UNAVAILABLE;
        }
    }

    @Override
    public String format(String currency, double amount) {
        try {
            return VaultEconomy.get().map(e -> e.format(amount))
                    .orElseGet(() -> String.format(Locale.ROOT, "%.2f", amount));
        } catch (RuntimeException ex) {
            return String.format(Locale.ROOT, "%.2f", amount);
        }
    }
}
