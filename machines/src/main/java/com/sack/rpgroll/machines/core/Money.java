package com.sack.rpgroll.machines.core;

import com.sack.rpgroll.common.integration.VaultEconomy;

import org.bukkit.entity.Player;

/**
 * El dinero de las mejoras, por Vault. Vive aparte para que ninguna clase que se registre como
 * listener nombre {@code Economy}: sin Vault, esa clase no existe y el registro fallaría. Tampoco se puede crear una
 * lambda que la reciba: por eso todo mira antes {@link #available()}.
 */
final class Money {

    private Money() {
    }

    static boolean available() {
        return VaultEconomy.isAvailable();
    }

    static boolean has(Player player, double amount) {
        return available() && VaultEconomy.get().map(economy -> economy.has(player, amount)).orElse(false);
    }

    static boolean take(Player player, double amount) {
        return available() && VaultEconomy.get().map(economy -> economy.withdrawPlayer(player, amount).transactionSuccess())
                .orElse(false);
    }

    static String format(double amount) {
        if (!available()) {
            return amount == Math.rint(amount) ? String.valueOf((long) amount) : String.format("%.2f", amount);
        }
        return VaultEconomy.get().map(economy -> economy.format(amount)).orElseThrow();
    }
}
