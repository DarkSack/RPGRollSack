package com.sack.rpgroll.quests.player;

import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QuestPendingMoneyTest {
    @TempDir Path folder;

    @Test
    void preservesCompletionAndRemovesOnlyMoneyThatWasPaid() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getDataFolder()).thenReturn(folder.toFile());
        QuestPlayerStateStore store = new QuestPlayerStateStore(plugin);
        UUID uuid = UUID.randomUUID();
        QuestPlayerState state = new QuestPlayerState(uuid);
        state.completeQuest("camino_1", 1000);
        state.pendingMoney().add(25);
        assertTrue(store.save(state));

        QuestPlayerState reloaded = store.load(uuid);
        assertTrue(reloaded.hasCompleted("camino_1"));
        assertFalse(reloaded.pendingMoney().retry(amount -> false));
        assertEquals(List.of(25.0), reloaded.pendingMoney().snapshot());
        assertTrue(reloaded.pendingMoney().retry(amount -> amount == 25));
        assertTrue(store.save(reloaded));
        assertTrue(store.load(uuid).pendingMoney().snapshot().isEmpty());
        assertTrue(store.load(uuid).hasCompleted("camino_1"));
    }
}
