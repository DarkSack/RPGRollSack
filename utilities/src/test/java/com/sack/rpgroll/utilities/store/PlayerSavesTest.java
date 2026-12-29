package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlayerSavesTest extends StoreFixture {
    private final List<String> order = new ArrayList<>();
    private final AuditLog audit = mock(AuditLog.class);
    private final PlayerSaves saves = new PlayerSaves(() -> order.add("base"), audit, stacks::kind);
    private final Device d = drawer(single());

    @Test void fiveChangesInASecondSaveOnceAndAfterTheDatabase() {
        doAnswer(i -> order.add("jugador")).when(player).saveData();
        for (int i = 0; i < 5; i++) saves.moved(player, d, of("STONE", 1), 10);
        assertFalse(saves.saved(player));
        saves.second();
        assertEquals(List.of("base", "jugador"), order);
        assertTrue(saves.saved(player));
        saves.second();
        assertEquals(2, order.size());
    }

    @Test void whatMovedIsAuditedAddedUp() {
        Player ana = player("Ana");
        saves.moved(player, d, of("STONE", 1), 10);
        saves.moved(player, d, of("STONE", 1), 5);
        saves.moved(player, d, of("STONE", 1), -4);
        saves.moved(player, d, of("DIRT", 1), -7);
        saves.moved(ana, d, of("STONE", 1), 1);
        saves.second();
        verify(audit).record("Sack", "store.put", d.id.toString(), "15 STONE");
        verify(audit).record("Sack", "store.take", d.id.toString(), "4 STONE");
        verify(audit).record("Sack", "store.take", d.id.toString(), "7 DIRT");
        verify(audit).record("Ana", "store.put", d.id.toString(), "1 STONE");
        verifyNoMoreInteractions(audit);
    }

    /** El volcado periódico puede guardarle antes de que acabe su segundo. */
    @Test void whatMovedIsAuditedEvenIfSomethingElseSavedThePlayer() {
        saves.moved(player, d, of("STONE", 1), 10);
        saves.players();
        saves.second();
        verify(audit).record("Sack", "store.put", d.id.toString(), "10 STONE");
        assertTrue(order.isEmpty(), "no había nada que mandar a la base");
    }

    @Test void whoLeftIsNotSavedAgain() {
        saves.touch(player);
        when(player.isConnected()).thenReturn(false);
        saves.second();
        verify(player, never()).saveData();
    }
}
