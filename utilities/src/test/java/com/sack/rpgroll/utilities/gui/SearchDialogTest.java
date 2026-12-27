package com.sack.rpgroll.utilities.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SearchDialogTest {
    @Test void whatTheClientSendsIsCleaned() {
        assertEquals("", SearchDialog.clean(null));
        assertEquals("arena roja", SearchDialog.clean("  arena roja "));
        assertEquals(SearchDialog.MAX, SearchDialog.clean("a".repeat(500)).length());
    }
}
