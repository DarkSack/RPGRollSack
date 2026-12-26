package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReceiversMenuTest extends CrossingFixture {
    @BeforeEach void sender() { put(SENDER); }

    private ReceiversMenu menu() {
        ReceiversMenu m = new ReceiversMenu(player, device, lang, index, (p, d) -> allowed, tools, List.copyOf(rows));
        m.open();
        return m;
    }

    private void left(ReceiversMenu m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    @Test void eachOneSaysHowItIs() {
        Device here = receiver(RECEIVER, "w", 10, true);
        Device away = receiver(RECEIVER, "w", 20, false);
        Device far = receiver(RECEIVER, "w", 900, false);
        Device other = receiver(RECEIVER, "w_nether", 1, true);
        ReceiversMenu m = menu();
        assertEquals(List.of(Material.WHITE_CONCRETE, Material.YELLOW_CONCRETE, Material.GRAY_CONCRETE, Material.GRAY_CONCRETE),
                List.of(buttons.get(top[0]), buttons.get(top[1]), buttons.get(top[2]), buttons.get(top[3])));
        assertEquals("menu.receivers.at world w x 20 y 70 z 7", names.get(top[1]));
        assertEquals(List.of("menu.receivers.free", "menu.receivers.link_hint"), lores.get(top[0]));
        assertEquals(List.of("menu.receivers.free", "menu.crossing.why.unloaded", "menu.receivers.link_hint"), lores.get(top[1]));
        assertEquals(List.of("menu.receivers.free", "menu.crossing.why.far"), lores.get(top[2]));
        assertEquals(List.of("menu.receivers.free", "menu.crossing.why.world"), lores.get(top[3]));
        for (int i = 0; i < 4; i++) left(m, i);
        assertEquals(List.of(here.id, away.id), Links.of(device));
        assertEquals(List.of(device, device), relinked);
        assertEquals(Material.LIME_CONCRETE, buttons.get(top[0]));
        assertEquals(List.of("menu.receivers.linked", "menu.receivers.unlink_hint"), lores.get(top[0]));
        left(m, 0);
        assertEquals(List.of(away.id), Links.of(device));
        Links.toggle(device, far.id);                      // enlazado cuando estaba cerca
        Links.toggle(device, other.id);
        m = menu();
        left(m, 2);
        left(m, 3);
        assertEquals(List.of(away.id), Links.of(device));  // lo que no vale se puede soltar
    }

    @Test void aConnectorThatSendsIsNotAReceiver() {
        put(PORTAL);
        Device a = receiver(PORTAL, "w_nether", 5, false);
        Device b = receiver(PORTAL, "w_nether", 6, true);
        LinkType.flip(b);
        LinkType.flip(a);
        rows.set(0, a.toRow());
        rows.add(device.toRow());                          // él mismo no sale
        ReceiversMenu m = menu();
        assertEquals("menu.crossing.why.not_receiving", lores.get(top[0]).get(1));
        assertEquals("menu.crossing.why.not_receiving", lores.get(top[1]).get(1));
        assertNull(names.get(top[2]));
        left(m, 0);
        left(m, 1);
        assertEquals(List.of(), Links.of(device));
    }

    @Test void theNinthIsRefused() {
        for (int i = 0; i < 9; i++) receiver(RECEIVER, "w", i * 2, true);
        ReceiversMenu m = menu();
        for (int i = 0; i < 9; i++) left(m, i);
        assertEquals(8, Links.of(device).size());
        verify(lang).send(player, "menu.receivers.full");
    }

    @Test void fortyFiveByPage() {
        for (int i = 0; i < 50; i++) receiver(RECEIVER, "w", i, false);
        ReceiversMenu m = menu();
        assertNotNull(names.get(top[44]));
        assertNull(names.get(top[45]));
        left(m, 53);
        assertEquals("menu.receivers.at world w x 45 y 70 z 7", names.get(top[0]));
        assertNull(names.get(top[5]));
        left(m, 0);
        assertEquals(List.of(rows.get(45).id()), Links.of(device));
        left(m, 45);
        assertEquals("menu.receivers.at world w x 0 y 70 z 7", names.get(top[0]));
    }

    /** El que ya no existe se quita; el que está en un ítem o es ahora de otro sigue, sin decir dónde. */
    @Test void whatIsGoneIsForgotten() {
        UUID gone = UUID.randomUUID();
        Device item = receiver(RECEIVER, "w", 10, false);
        rows.set(0, new DeviceRow(item.id, RECEIVER.id(), null, item.owner, "TRUSTED", DeviceState.OFF, "{}", false, Map.of()));
        Device foreign = receiver(RECEIVER, "w", 333, new UUID(0, 99), true);
        for (UUID id : List.of(gone, item.id, foreign.id)) Links.toggle(device, id);
        ReceiversMenu m = menu();
        assertEquals(List.of(item.id, foreign.id), Links.of(device));
        assertEquals(List.of("menu.receivers.item", "menu.receivers.other_owner"), List.of(names.get(top[0]), names.get(top[1])));
        assertTrue(names.values().stream().noneMatch(s -> s.contains("333")));
        left(m, 1);
        assertEquals(List.of(item.id), Links.of(device));
        left(m, 1);                                        // soltado, ya no se puede volver a enlazar
        assertEquals(List.of(item.id), Links.of(device));
    }

    @Test void whoLosesTheAccessChangesNothing() {
        receiver(RECEIVER, "w", 10, true);
        ReceiversMenu m = menu();
        allowed = false;
        left(m, 0);
        assertEquals(List.of(), Links.of(device));
        allowed = true;
        when(player.getUniqueId()).thenReturn(new UUID(5, 5)); // la máquina ya no es suya
        left(m, 0);
        assertEquals(List.of(), Links.of(device));
        when(player.hasPermission("rpgutilities.admin")).thenReturn(true);
        left(m, 0);
        assertEquals(1, Links.of(device).size());
        verify(player, atLeastOnce()).closeInventory();
    }

    @Test void itGoesBack() {
        ReceiversMenu m = menu();
        assertEquals("menu.receivers.none", lores.get(top[49]).getFirst());
        left(m, 49);
        assertEquals(new ArrayList<>(List.of(device)), opened);
    }
}
