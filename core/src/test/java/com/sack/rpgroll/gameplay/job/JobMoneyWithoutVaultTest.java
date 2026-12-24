package com.sack.rpgroll.gameplay.job;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.integration.VaultEconomyProvider;

import net.milkbowl.vault.economy.Economy;

import org.junit.jupiter.api.Test;

import java.util.Optional;

class JobMoneyWithoutVaultTest {

    /** Sin Vault, cobrar un trabajo fallaba con NoClassDefFoundError antes de avisar al jugador. */
    @Test
    void aJobWithMoneyIsNotPaidWithoutVault() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"),
                "con Vault en las pruebas esto no comprueba nada");
        assertFalse(JobRewardService.pay(new VaultEconomyProvider(null) {
            @Override
            public boolean isAvailable() {
                return false;
            }

            @Override
            public Optional<Economy> getEconomy() {
                return Optional.empty();
            }
        }, null, 5));
    }
}
