package com.sack.rpgroll.items.upgrade;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UpgradeWithoutVaultTest {

    /** Sin Vault, una mejora con precio fallaba con NoClassDefFoundError: ahora no se cobra. */
    @Test
    void anUpgradeWithAPriceIsFreeWithoutVault() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"),
                "con Vault en las pruebas esto no comprueba nada");
        assertTrue(UpgradeService.canAfford(null, 50));
    }
}
