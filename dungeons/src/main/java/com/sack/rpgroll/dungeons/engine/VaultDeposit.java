package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.common.integration.VaultEconomy;

import org.bukkit.entity.Player;

/**
 * Único sitio de Dungeons que nombra la clase Economy de Vault. Solo se carga si Vault está activo:
 * así el motor no falla en servidores sin Vault. Es anterior a que Dungeons exigiera la RPGRoll-Lib 1.1.15,
 * la primera con {@code VaultEconomy.tryDeposit}.
 */
final class VaultDeposit {

    private VaultDeposit() {
    }

    static void deposit(Player player, double amount) {
        VaultEconomy.get().ifPresent(economy -> economy.depositPlayer(player, amount));
    }
}
