package com.sack.rpgroll.traders.currency;

import com.sack.rpgroll.common.integration.VaultEconomy;
import org.bukkit.plugin.PluginManager;

/** Elige la moneda: RPGRoll-Economy, si no Vault con un proveedor, si no ninguna. */
public final class Currencies {

    private Currencies() {
    }

    /** Llamar un tick después de arrancar: Economy y Vault registran sus servicios en su onEnable. */
    public static CurrencyAdapter select(PluginManager plugins) {
        boolean economy = plugins.isPluginEnabled("RPGRoll-Economy") && economyReady();
        return select(economy, !economy && VaultEconomy.isAvailable());
    }

    /** Aparte para no cargar clases de Economy si no está instalada. */
    private static boolean economyReady() {
        return com.sack.rpgroll.economy.api.EconomyAPI.isReady();
    }

    static CurrencyAdapter select(boolean economy, boolean vault) {
        if (economy) {
            return new EconomyCurrency();
        }
        return vault ? new VaultCurrency() : new NoCurrency();
    }
}
