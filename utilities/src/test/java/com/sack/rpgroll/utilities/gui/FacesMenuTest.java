package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.machine.Faces;
import com.sack.rpgroll.utilities.machine.Faces.Mode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FacesMenuTest extends MachineMenuFixture {
    private static final int[] FACES = {10, 11, 12, 14, 15, 16};

    /** Desde el menú de la máquina, como el jugador. */
    private FacesMenu facesMenu() {
        click(machineMenu(), 51, ClickType.LEFT, stacks.air());
        return (FacesMenu) GUIListener.getActiveGUI(player);
    }

    @Test void showsEveryFaceWithItsModeAndNeighbour() {
        machine("furnace", 1, 2, player.getUniqueId()); // al este
        Faces.cycle(device, 0);
        Faces.cycle(device, 5);
        Faces.cycle(device, 5);
        facesMenu();
        List<String> expected = List.of("north OUT", "south IN", "east IN", "west IN", "up IN", "down OFF");
        for (int f = 0; f < 6; f++) {
            String[] p = expected.get(f).split(" ");
            assertEquals("menu.faces.face face face." + p[0] + " mode face_mode." + p[1].toLowerCase(), names.get(top[FACES[f]]));
        }
        assertEquals(Material.ORANGE_STAINED_GLASS, buttons.get(top[10]));
        assertEquals(Material.LIME_STAINED_GLASS, buttons.get(top[11]));
        assertEquals("PAPER#furnace", stacks.kind(top[12]));
        assertEquals(Material.GRAY_STAINED_GLASS, buttons.get(top[16]));
        assertEquals(List.of("menu.faces.nobody", "menu.faces.hint"), lores.get(top[10]));
        // Sin texto de idioma, el nombre de un tipo es su id; aquí la clave vuelve tal cual
        assertEquals(List.of("menu.faces.neighbour type furnace", "menu.faces.hint"), lores.get(top[12]));
    }

    @Test void facesButtonCyclesOnlyThatFace() {
        FacesMenu menu = facesMenu();
        click(menu, 15, ClickType.LEFT, stacks.air());
        for (int f = 0; f < 6; f++) assertEquals(f == 4 ? Mode.OUT : Mode.IN, Faces.mode(device, f));
        assertTrue(device.dirty);
        assertEquals("menu.faces.face face face.up mode face_mode.out", names.get(top[15]));
        click(menu, 15, ClickType.NUMBER_KEY, stacks.air());
        click(menu, 13, ClickType.LEFT, stacks.air());
        assertEquals(Mode.OUT, Faces.mode(device, 4));
    }

    @Test void backReturnsToTheMachine() {
        FacesMenu menu = facesMenu();
        assertSame(device, menu.device());
        click(menu, 22, ClickType.LEFT, stacks.air());
        assertInstanceOf(MachineMenu.class, GUIListener.getActiveGUI(player));
        assertEquals("menu.machine.faces", names.get(top[51]));
    }

    @Test void clickAfterBreakOrFarAwayChangesNothing() {
        for (Runnable r : List.<Runnable>of(() -> index.remove(device.id), () -> device.busy = true,
                () -> location = new Location(null, 1.5, 2.5, 12.0))) {
            location = new Location(null, 1.5, 2.5, 3.5);
            device = machine("crusher", 3, 1, player.getUniqueId());
            FacesMenu menu = facesMenu();
            clearInvocations(player);
            r.run();
            click(menu, 10, ClickType.LEFT, stacks.air());
            assertEquals(Mode.IN, Faces.mode(device, 0));
            verify(player).closeInventory();
        }
    }

    @Test void lostAccessClosesTheMenu() {
        FacesMenu menu = facesMenu();
        allowed = false;
        click(menu, 10, ClickType.LEFT, stacks.air());
        assertEquals(Mode.IN, Faces.mode(device, 0));
        verify(player).closeInventory();
        verify(lang).send(player, "menu.device.gone");
    }

    /** Montada, cada lado enseña el primer dispositivo que lo toca y se llega al menú desde cualquier pieza. */
    @Test void aBigMachineShowsTheNeighboursOfItsSides() {
        machine("furnace", 1, 9, player.getUniqueId());
        com.sack.rpgroll.utilities.device.BlockPos far = new com.sack.rpgroll.utilities.device.BlockPos("w", device.pos.x() + 9, 64, device.pos.z());
        java.util.List<java.util.List<com.sack.rpgroll.utilities.device.BlockPos>> sides = new java.util.ArrayList<>(java.util.Collections.nCopies(6, List.of()));
        sides.set(0, List.of(device.pos.neighbours().get(0), index.all().stream().filter(d -> d != device).findFirst().orElseThrow().pos));
        index.claim(device, java.util.Set.of(far), sides);
        facesMenu();
        assertEquals("PAPER#furnace", stacks.kind(top[10]));
        assertEquals(List.of("menu.faces.nobody", "menu.faces.hint"), lores.get(top[12]));
    }
}
