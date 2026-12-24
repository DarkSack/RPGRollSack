package com.sack.rpgroll.extras.lock;

import com.sack.rpgroll.extras.MenuArt;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.stream.IntStream;

class LockArtTest {

    @Test
    void theDrawnButtonsAreWhereTheMenusPutThem() throws IOException {
        MenuArt.assertPlates(LockMenuGUI.ID, LockMenuGUI.SIZE, LockMenuGUI.REMOVE, LockMenuGUI.CANCEL);
        MenuArt.assertPlates(KeypadGUI.ID, KeypadGUI.SIZE, IntStream.concat(
                KeypadGUI.DIGITS.keySet().stream().mapToInt(Integer::intValue),
                IntStream.of(KeypadGUI.DISPLAY, KeypadGUI.CLEAR, KeypadGUI.CLOSE)).toArray());
        for (int slot : KeypadGUI.SCREEN) {
            MenuArt.assertHoles(KeypadGUI.ID, KeypadGUI.SIZE, MenuArt.SAFE, slot, slot);
        }
    }
}
