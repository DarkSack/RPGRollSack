package com.sack.rpgroll.workers.core.economy;

import com.sack.rpgroll.common.integration.VaultEconomy;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/**
 * Cobra el salario de un worker de la cuenta Vault real de su empleador
 * — reusa la economía de Vault vía RPGRoll-Lib ({@link VaultEconomy},
 * EssentialsX/CMI/etc.) en vez de inventar una economía
 * propia. El worker en sí no tiene cuenta — "cobrar" es, en la práctica,
 * un costo de mantenimiento que el empleador paga para seguir teniendo
 * el contrato activo.
 */
public class EconomyService {

    /** @return true si se pudo cobrar, o si no hay economía: entonces los salarios son gratis. */
    public boolean charge(UUID employerId, double amount) {

        // Sin Vault no existe Economy, y la lambda de abajo no se puede ni crear.
        if (amount <= 0 || !VaultEconomy.isAvailable()) {
            return true;
        }

        return VaultEconomy.get().map(economy -> {

            OfflinePlayer employer = Bukkit.getOfflinePlayer(employerId);

            if (!economy.has(employer, amount)) {
                return false;
            }

            return economy.withdrawPlayer(employer, amount).transactionSuccess();

        }).orElse(false);
    }

}
