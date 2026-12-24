package com.sack.rpgroll.quests.registry;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MoneyActionWithoutVaultTest {

    /** Sin Vault, GIVE_MONEY fallaba con NoClassDefFoundError y cortaba las acciones que iban detrás. */
    @Test
    void giveMoneyDoesNothingWithoutVault() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"),
                "con Vault en las pruebas esto no comprueba nada");
        assertDoesNotThrow(() -> BuiltinActions.giveMoney(null, 50));
    }
}
