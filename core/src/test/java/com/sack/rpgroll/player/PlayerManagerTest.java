package com.sack.rpgroll.player;

import com.sack.rpgroll.RPGRoll;
import com.sack.rpgroll.player.repository.PlayerRepository;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlayerManagerTest {
    private final UUID uuid = UUID.randomUUID();
    private final RPGRoll plugin = mock(RPGRoll.class);
    private final PlayerRepository repository = mock(PlayerRepository.class);
    private final PlayerManager manager = new PlayerManager(plugin, repository);

    private RPGPlayer player() {
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        RPGPlayer player = mock(RPGPlayer.class);
        when(player.getUUID()).thenReturn(uuid);
        when(player.getUsername()).thenReturn("Sack");
        return player;
    }

    @Test
    void failedSaveAndQuitKeepTheLatestStateUntilItPersists() {
        RPGPlayer updated = player();
        when(repository.update(updated)).thenReturn(false, false, true);
        manager.savePlayer(updated);
        manager.unloadPlayer(uuid);
        assertSame(updated, manager.getCache().getByUUID(uuid).orElseThrow());
        manager.retryPendingSaves();
        assertTrue(manager.getCache().getByUUID(uuid).isEmpty());
        verify(repository, times(3)).update(updated);
    }

    @Test
    void reconnectUsesPendingProgressAndKeepsTheActiveSessionAfterRetry() {
        RPGPlayer updated = player();
        when(repository.update(updated)).thenReturn(false, false, true);
        manager.savePlayer(updated);
        manager.unloadPlayer(uuid);
        Player bukkit = mock(Player.class);
        when(bukkit.getUniqueId()).thenReturn(uuid);
        assertSame(updated, manager.loadOrCreate(bukkit));
        manager.retryPendingSaves();
        assertSame(updated, manager.getCache().getByUUID(uuid).orElseThrow());
        verify(repository, never()).findByUUID(uuid);
    }
}
