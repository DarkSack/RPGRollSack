package com.sack.rpgroll.mobs.bestiary;

import com.sack.rpgroll.mobs.gui.MenuArt;

import org.junit.jupiter.api.Test;

import java.io.IOException;

class BestiaryArtTest {

    @Test
    void theSummaryIsWhereTheArtDrawsIt() throws IOException {
        MenuArt.assertMenu(BestiaryGUI.BACKGROUND, BestiaryGUI.SIZE, BestiaryGUI.CONTENT, BestiaryGUI.SUMMARY);
    }
}
