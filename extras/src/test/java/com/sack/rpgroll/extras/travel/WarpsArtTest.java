package com.sack.rpgroll.extras.travel;

import com.sack.rpgroll.extras.MenuArt;

import org.junit.jupiter.api.Test;

import java.io.IOException;

class WarpsArtTest {

    @Test
    void theDrawnButtonsAreWhereTheMenuPutsThem() throws IOException {
        MenuArt.assertPlates(WarpsGUI.ID, WarpsGUI.SIZE, WarpsGUI.CREATE_SLOT);
        MenuArt.assertHoles(WarpsGUI.ID, WarpsGUI.SIZE, MenuArt.SEA, 0, WarpsGUI.PAGE_SIZE - 1);
    }
}
