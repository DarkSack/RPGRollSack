package com.sack.rpgroll.furniture.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class FurnitureMenuMoneyTest {

    /** Sin Vault, el catálogo fallaba con NoClassDefFoundError al enseñar el primer precio. */
    @Test
    void aPriceIsShownWithoutVault() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("net.milkbowl.vault.economy.Economy"),
                "con Vault en las pruebas esto no comprueba nada");
        assertEquals("15", FurnitureMenu.formatMoney(15));
    }
}
