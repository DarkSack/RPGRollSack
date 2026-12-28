package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Device;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class DrawerFrontsTest extends StoreFixture {
    private final List<String> seen = new ArrayList<>();
    private final Device d = drawer(single());
    private final DrawerFronts fronts = new DrawerFronts(new DrawerFronts.Canvas() {
        @Override public void draw(Device x) { seen.add("dibuja"); }
        @Override public void erase(Device x) { seen.add("borra"); }
    });

    @Test void drawnOnArrivalAndErasedOnLeaving() {
        fronts.show(d);
        fronts.hide(d);
        fronts.hide(d);
        assertEquals(List.of("dibuja", "borra"), seen);
    }

    @Test void aThousandChangesAreOneDrawingPerTurn() {
        fronts.show(d);
        seen.clear();
        for (int i = 0; i < 1000; i++) fronts.changed(d);
        assertTrue(seen.isEmpty());
        fronts.tick();
        fronts.tick();
        assertEquals(List.of("dibuja"), seen);
    }

    @Test void whatLeftIsNotDrawnAgain() {
        fronts.show(d);
        fronts.changed(d);
        fronts.hide(d);
        seen.clear();
        fronts.tick();
        fronts.changed(d);
        fronts.tick();
        assertTrue(seen.isEmpty());
    }

    @Test void stoppingErasesAll() {
        fronts.show(d);
        fronts.show(drawer(single()));
        seen.clear();
        fronts.stop();
        assertEquals(List.of("borra", "borra"), seen);
    }

    @Test void amountsAreShortFromTenThousandAndNeverRoundUp() {
        Locale es = Locale.forLanguageTag("es");
        assertEquals("0", DrawerFronts.amount(0, es));
        assertEquals("9.999", DrawerFronts.amount(9_999, es));
        assertEquals("10 k", DrawerFronts.amount(10_000, es));
        assertEquals("65,5 k", DrawerFronts.amount(65_536, es));
        assertEquals("99,9 k", DrawerFronts.amount(99_999, es));
        assertEquals("999 k", DrawerFronts.amount(999_999, es));
        assertEquals("1,2 M", DrawerFronts.amount(1_299_999, es));
        assertEquals("65.5 k", DrawerFronts.amount(65_536, Locale.ENGLISH));
    }
}
