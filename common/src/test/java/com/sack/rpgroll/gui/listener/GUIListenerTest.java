package com.sack.rpgroll.gui.listener;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GUIListenerTest {

    @Test
    void dragThatReachesTheMenuIsBlocked() {
        // Menú de 36 casillas: 0-35 son del menú, 36 en adelante del inventario del jugador.
        assertTrue(GUIListener.touchesMenu(Set.of(12, 40), 36));
        assertTrue(GUIListener.touchesMenu(Set.of(35), 36));
        assertFalse(GUIListener.touchesMenu(Set.of(36, 50, 62), 36));
    }

    /** Un arrastre sobre esas casillas, con un menú de 36 abierto; las veces que se le ofrece. */
    private static int offered(boolean cancelled, Integer... raw) {
        org.bukkit.entity.Player p = org.mockito.Mockito.mock(org.bukkit.entity.Player.class);
        org.mockito.Mockito.when(p.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
        org.bukkit.inventory.Inventory top = org.mockito.Mockito.mock(org.bukkit.inventory.Inventory.class);
        org.mockito.Mockito.when(top.getSize()).thenReturn(36);
        com.sack.rpgroll.gui.InventoryGUI gui = org.mockito.Mockito.mock(com.sack.rpgroll.gui.InventoryGUI.class);
        org.mockito.Mockito.when(gui.getInventory()).thenReturn(top);
        org.bukkit.inventory.InventoryView view = org.mockito.Mockito.mock(org.bukkit.inventory.InventoryView.class);
        org.mockito.Mockito.when(view.getTopInventory()).thenReturn(top);
        var e = org.mockito.Mockito.mock(org.bukkit.event.inventory.InventoryDragEvent.class);
        org.mockito.Mockito.when(e.getWhoClicked()).thenReturn(p);
        org.mockito.Mockito.when(e.getView()).thenReturn(view);
        org.mockito.Mockito.when(e.getRawSlots()).thenReturn(Set.of(raw));
        org.mockito.Mockito.when(e.isCancelled()).thenReturn(cancelled);
        GUIListener.registerGUI(p, gui);
        new GUIListener(null).onInventoryDrag(e);
        GUIListener.unregisterGUI(p);
        int n = org.mockito.Mockito.mockingDetails(gui).getInvocations().stream().filter(i -> i.getMethod().getName().equals("handleDrag")).toList().size();
        var order = org.mockito.Mockito.inOrder(e, gui);
        if (n > 0) {
            order.verify(e).setCancelled(true);
            order.verify(gui).handleDrag(e);
        } else {
            org.mockito.Mockito.verify(e, org.mockito.Mockito.never()).setCancelled(true);
        }
        return n;
    }

    @Test
    void theMenuIsAskedAboutADragOnceItIsCancelled() {
        org.junit.jupiter.api.Assertions.assertEquals(1, offered(false, 12, 40));
        org.junit.jupiter.api.Assertions.assertEquals(0, offered(false, 36, 50));
    }
}
