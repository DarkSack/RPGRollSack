package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.pipe.Carry;
import com.sack.rpgroll.utilities.pipe.Crossing;
import com.sack.rpgroll.utilities.pipe.Crossings;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.Redstone;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class CrossingMenuTest extends CrossingFixture {
    private static final int[] CARRIES = {1, 3, 5, 7};
    private static final int MARKS = 9;
    private static final int MODE = 18;
    private static final int REDSTONE = 20;
    private static final int TURN = 24;
    private static final int RECEIVERS = 26;
    private static final int STATE = 27;

    private CrossingMenu menu(DeviceType t) {
        put(t);
        return open(device);
    }

    private CrossingMenu open(Device d) {
        CrossingMenu m = new CrossingMenu(player, d, lang, index, trust, Runnable::run, (p, x) -> allowed, tools);
        m.open();
        return m;
    }

    private void left(CrossingMenu m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    @Test void theFourButtonsTheMarksAndTheSignal() {
        for (DeviceType t : List.of(SENDER, PORTAL, BRIDGE)) {
            CrossingMenu m = menu(t);
            for (Carry c : Carry.values()) {
                int slot = CARRIES[c.ordinal()];
                assertEquals("menu.crossing.carry kind pipe.kind." + c.id() + " mode menu.crossing.on", names.get(top[slot]));
                left(m, slot);
                assertFalse(Crossing.carries(device, c));
                assertEquals("menu.crossing.carry kind pipe.kind." + c.id() + " mode menu.crossing.off", names.get(top[slot]));
            }
            assertEquals("menu.crossing.why.off", names.get(top[STATE]));
            left(m, CARRIES[0]);
            for (int i = 0; i < 9; i++) click(m, MARKS + i, ClickType.LEFT, stacks.of("PAPER#m" + i, 1));
            assertTrue(Filter.marks(device, Filter.BASIC).stream().allMatch(java.util.Objects::nonNull));
            click(m, MARKS, ClickType.LEFT, stacks.air());
            assertNull(Filter.marks(device, Filter.BASIC).getFirst());
            left(m, MODE);
            assertTrue(Filter.except(device));
            left(m, REDSTONE);
            assertEquals(Redstone.POWERED, Redstone.of(device));
            assertEquals("menu.crossing.why.no_signal", names.get(top[STATE]));
        }
    }

    @Test void eachOneHasItsOwnButtons() {
        CrossingMenu m = menu(BRIDGE);
        assertNull(names.get(top[RECEIVERS]));
        int face = Front.face(device);
        left(m, TURN);
        assertNotEquals(face, Front.face(device));
        assertEquals("menu.crossing.why.working", names.get(top[STATE]));
        menu(SENDER);
        assertNull(names.get(top[TURN]));
        assertEquals("menu.crossing.receivers count 0 max 8", names.get(top[RECEIVERS]));
        assertEquals("menu.crossing.why.no_receivers", names.get(top[STATE]));
        m = menu(PORTAL);
        assertEquals("menu.crossing.side mode menu.crossing.send", names.get(top[TURN]));
        left(m, TURN);
        assertTrue(PORTAL.receives(device));
        assertEquals(List.of(device), relinked);
        assertEquals(List.of(device), opened);            // el menú del que recibe es otro
    }

    @Test void theStateCountsEachKind() {
        menu(BRIDGE);
        crossings.passed(device, null, Carry.ITEM, 12);
        crossings.passed(device, null, Carry.ENERGY, 5_000);
        open(device);
        List<String> lore = lores.get(top[STATE]);
        assertTrue(lore.contains("menu.crossing.moved kind pipe.kind.item amount 12"), lore.toString());
        assertTrue(lore.contains("menu.crossing.moved kind pipe.kind.energy amount 5,000"), lore.toString());
        assertEquals(4, lore.size());
    }

    @Test void withoutAccessNothingChanges() {
        for (DeviceType t : List.of(SENDER, PORTAL, BRIDGE)) {
            allowed = true;
            CrossingMenu m = menu(t);
            allowed = false;
            for (int slot : new int[]{1, 3, 5, 7, MODE, REDSTONE, TURN, RECEIVERS}) left(m, slot);
            click(m, MARKS, ClickType.LEFT, stacks.of("PAPER#x", 1));
            assertTrue(device.data.isEmpty(), t.id() + device.data);
        }
        assertEquals(List.of(), relinked);
    }

    /** Alguien de confianza ve cuántos hay y si funcionan, y nada de dónde están. */
    @Test void aTrustedOneSeesNoCoordinates() {
        put(SENDER);
        Links.toggle(device, receiver(RECEIVER, "w", 123, true).id);
        Links.toggle(device, receiver(RECEIVER, "w", 456, false).id);
        when(player.getUniqueId()).thenReturn(new UUID(5, 5));
        CrossingMenu m = open(device);
        assertEquals("menu.crossing.receivers count 2 max 8", names.get(top[RECEIVERS]));
        assertEquals(List.of("menu.crossing.running count 1", "menu.crossing.only_owner"), lores.get(top[RECEIVERS]));
        Object[] before = top;
        left(m, RECEIVERS);
        assertSame(before, top);                           // no se abre nada
        assertTrue(java.util.stream.Stream.concat(names.values().stream(), lores.values().stream().flatMap(List::stream))
                .noneMatch(s -> s.contains("123") || s.contains("456")));
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        left(m, RECEIVERS);
        assertNotSame(before, top);
        assertEquals("menu.receivers.at world w x 123 y 70 z 7", names.get(top[0]));
    }

    @Test void theReceiverSaysWhoSends() {
        put(SENDER);
        Device sender = device;
        Device r = receiver(PORTAL, "w", 40, true);
        put(PORTAL);
        Device from = device;
        Links.toggle(from, r.id);
        crossings.passed(from, r, Carry.FLUID, 700);
        device = r;
        location = new org.bukkit.Location(null, 40.5, 70.5, 7.5);
        ReceiverMenu m = new ReceiverMenu(player, r, lang, index, trust, Runnable::run, (p, x) -> allowed, tools);
        m.open();
        assertEquals("menu.receiver.senders count 1", names.get(top[10]));
        assertTrue(lores.get(top[13]).contains("menu.crossing.moved kind pipe.kind.fluid amount 700"));
        click(m, 16, ClickType.LEFT, stacks.air());
        assertTrue(PORTAL.sends(r));
        assertEquals(List.of(r), relinked);
        assertEquals(List.of(r), opened);
        assertNotNull(sender);
    }

    @Test void everyTextExists() {
        for (String l : List.of("es", "en", "pt_BR")) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/" + l + ".yml"));
            for (Crossings.Why w : Crossings.Why.values()) assertTrue(y.isString("menu.crossing.why." + w.id()), l + " " + w);
            for (Carry c : Carry.values()) assertTrue(y.isString("pipe.kind." + c.id()), l + " " + c);
            for (String k : List.of("carry", "on", "off", "side", "send", "receive", "side_hint", "receivers", "running", "receivers_hint",
                    "only_owner", "moved", "front_hint")) assertTrue(y.isString("menu.crossing." + k), l + " " + k);
            for (String k : List.of("senders", "senders_hint", "received")) assertTrue(y.isString("menu.receiver." + k), l + " " + k);
            for (String k : List.of("title", "at", "linked", "free", "item", "other_owner", "link_hint", "unlink_hint", "full", "count", "none", "back",
                    "previous", "next", "failed")) assertTrue(y.isString("menu.receivers." + k), l + " " + k);
        }
    }
}
