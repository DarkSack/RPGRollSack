package com.sack.rpgroll.structures.editor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SelectionSourceTest {

    @Test void sizeIsInclusive() {
        var s = new SelectionSource.Selection("world", -2, 60, 5, 2, 61, 5);
        assertEquals(new com.sack.rpgroll.structures.config.WorkbenchSettings.Size(5, 2, 1), s.size());
    }

    @Test void anotherWorldOrBeyondTierThreeIsRefusedFromTheNumbersAlone() {
        var ok = new SelectionSource.Selection("world", 0, 0, 0, 63, 95, 63);
        assertNull(SelectionSource.refusal(ok, "world", StructureWriterTest.MAX));
        assertEquals("admin.create.other-world", SelectionSource.refusal(ok, "nether", StructureWriterTest.MAX));
        var huge = new SelectionSource.Selection("world", 0, 0, 0, 1000, 300, 1000);
        assertEquals("admin.create.too-big", SelectionSource.refusal(huge, "world", StructureWriterTest.MAX));
    }
}
