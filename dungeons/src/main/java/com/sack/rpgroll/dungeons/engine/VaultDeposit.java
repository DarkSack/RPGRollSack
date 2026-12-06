package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.common.integration.VaultEconomy;

import org.bukkit.entity.Player;

/**
 * Único sitio de Dungeons que nombra la clase Economy de Vault. Solo se carga si Vault está activo:
 * así el motor no falla en servidores sin Vault, y funciona con la RPGRoll-Lib 1.1.14 de la tienda,
 * que aún no trae {@code VaultEconomy.tryDeposit}.
 */
final class VaultDeposit {

    private VaultDeposit() {
    }

    static void deposit(Player player, double amount) {
        VaultEconomy.get().ifPresent(economy -> economy.depositPlayer(player, amount));
    }
}
