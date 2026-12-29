package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.common.integration.VaultEconomy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/** El cobro, por Vault. Aparte, para que sin Vault nadie más nombre {@code Economy}, que entonces no existe. */
public final class ChefMoney {

    private ChefMoney() {
    }

    /** Sin economía no se cobra. */
    public static boolean available() {
        return VaultEconomy.isAvailable();
    }

    public static boolean take(Player player, double amount) {
        return !available() || VaultEconomy.get().map(economy -> economy.withdrawPlayer(player, amount).transactionSuccess()).orElse(true);
    }

    /** Esté conectado o no. */
    public static boolean give(UUID player, double amount) {
        return VaultEconomy.tryDeposit(Bukkit.getOfflinePlayer(player), amount);
    }

    public static String format(double amount) {
        return !available() ? String.valueOf((long) amount)
                : VaultEconomy.get().map(economy -> economy.format(amount)).orElseGet(() -> String.valueOf((long) amount));
    }
}
