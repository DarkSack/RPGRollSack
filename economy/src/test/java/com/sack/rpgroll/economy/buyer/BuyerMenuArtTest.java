package com.sack.rpgroll.economy.buyer;

import com.sack.rpgroll.economy.gui.MenuArtTest;

import org.junit.jupiter.api.Test;

import java.io.IOException;

class BuyerMenuArtTest {

    @Test
    void theBuyerDrawsItsButtonsAndHoles() throws IOException {
        MenuArtTest.assertMenu(BuyerMenu.BACKGROUND, BuyerMenu.SIZE, BuyerMenu.DEPOSIT_SLOTS, BuyerMenu.CANCEL,
                BuyerMenu.SELL, BuyerMenu.HELP);
    }
}
