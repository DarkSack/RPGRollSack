package com.sack.rpgroll.machines.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MoneyWithoutVaultTest {

    /** Sin Vault, enseñar o pagar una mejora con precio fallaba con NoClassDefFoundError. */
    @Test
    void aPriceIsShownAndNotPaidWithoutVault() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"),
                "con Vault en las pruebas esto no comprueba nada");
        assertEquals("50", Money.format(50));
        assertFalse(Money.has(null, 50));
        assertFalse(Money.take(null, 50));
    }
}
