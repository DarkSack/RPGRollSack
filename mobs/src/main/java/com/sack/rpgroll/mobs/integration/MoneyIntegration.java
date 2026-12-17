package com.sack.rpgroll.mobs.integration;

import com.sack.rpgroll.common.integration.VaultEconomy;
import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Dinero del botín con Vault (softdepend). Va aquí y no en los oyentes: sin
 * Vault, Paper no registra una clase cuyos métodos nombren {@code Economy}.
 */
public final class MoneyIntegration {

    private MoneyIntegration() {
    }

    /** Paga y avisa en la barra de acción; sin Vault o sin economía no hace nada. */
    public static void give(Player player, double amount, LangManager lang) {

        if (!Bukkit.getPluginManager().isPluginEnabled("Vault")) {
            return;
        }

        VaultEconomy.get().ifPresent(economy -> {
            if (economy.depositPlayer(player, amount).transactionSuccess() && lang != null) {
                // Sin aviso el dinero llegaba sin que nadie se enterara: parecía que los mobs no daban nada.
                player.sendActionBar(lang.component("loot.money", "amount", economy.format(amount)));
            }
        });
    }

}
