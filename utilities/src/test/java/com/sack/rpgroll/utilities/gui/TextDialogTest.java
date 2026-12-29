package com.sack.rpgroll.utilities.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextDialogTest {
    @Test void whatTheClientSendsIsCleaned() {
        assertEquals("", TextDialog.clean(null));
        assertEquals("arena roja", TextDialog.clean("  arena roja "));
        assertEquals(TextDialog.MAX, TextDialog.clean("a".repeat(500)).length());
    }
}
