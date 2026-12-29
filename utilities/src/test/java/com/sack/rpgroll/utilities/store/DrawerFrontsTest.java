package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class DrawerFrontsTest extends StoreFixture {
    private final List<String> seen = new ArrayList<>();
    private final Device d = drawer(single());
    private List<BlockPos> eyes = List.of(d.pos);
    private final DrawerFronts fronts = new DrawerFronts(new DrawerFronts.Canvas() {
        @Override public void draw(Device x) { seen.add("dibuja"); }
        @Override public void erase(Device x) { seen.add("borra"); }
    }, () -> eyes);

    /** Medio segundo: todo lo que hay a la vista se pone o se quita, y lo cambiado se dibuja. */
    private void turn() { for (int i = 0; i < 10; i++) fronts.tick(); }

    private static BlockPos off(Device d, int dx) { return new BlockPos(d.pos.world(), d.pos.x() + dx, d.pos.y(), d.pos.z()); }

    @Test void onlyWithSomeoneNear() {
        eyes = List.of(off(d, 60), new BlockPos("otro", d.pos.x(), d.pos.y(), d.pos.z()));
        fronts.show(d);
        fronts.changed(d);
        turn();
        assertEquals(List.of(), seen);
        eyes = List.of(off(d, 60), off(d, 24));
        turn();
        turn();
        assertEquals(List.of("dibuja"), seen);
        eyes = List.of(off(d, 27)); // entre los dos límites se queda, para que no parpadee
        turn();
        assertEquals(List.of("dibuja"), seen);
        eyes = List.of(off(d, 30));
        turn();
        turn();
        assertEquals(List.of("dibuja", "borra"), seen);
        fronts.hide(d);
        eyes = List.of(d.pos);
        turn();
        assertEquals(List.of("dibuja", "borra"), seen);
    }

    /** Al entrar en una sala llena no se crean todos en el mismo tick. */
    @Test void aFullRoomAppearsLittleByLittle() {
        for (int i = 0; i < 100; i++) fronts.show(drawer(single()));
        assertEquals(List.of(), seen);
        fronts.tick();
        assertEquals(DrawerFronts.PER_TICK, seen.size());
        turn();
        assertEquals(100, seen.size());
    }

    @Test void drawnOnArrivalAndErasedOnLeaving() {
        fronts.show(d);
        fronts.tick();
        fronts.hide(d);
        fronts.hide(d);
        assertEquals(List.of("dibuja", "borra"), seen);
    }

    @Test void aThousandChangesAreOneDrawingPerTurn() {
        fronts.show(d);
        turn();
        seen.clear();
        for (int i = 0; i < 1000; i++) fronts.changed(d);
        assertTrue(seen.isEmpty());
        turn();
        turn();
        assertEquals(List.of("dibuja"), seen);
    }

    @Test void whatLeftIsNotDrawnAgain() {
        fronts.show(d);
        turn();
        fronts.changed(d);
        fronts.hide(d);
        seen.clear();
        turn();
        fronts.changed(d);
        turn();
        assertTrue(seen.isEmpty());
    }

    @Test void stoppingErasesAll() {
        fronts.show(d);
        fronts.show(drawer(single()));
        turn();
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
