package com.sack.rpgroll.utilities.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** En 26.3 la caché de nombres no tiene a quien no ha entrado desde el arranque: se buscan también sus datos guardados. */
class PlayersTest {
    static OfflinePlayer player(String name, UUID id, boolean played) {
        OfflinePlayer p = mock(OfflinePlayer.class);
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(id);
        when(p.hasPlayedBefore()).thenReturn(played);
        return p;
    }

    @Test void theCacheGoesFirst() {
        OfflinePlayer ana = player("Ana", UUID.randomUUID(), true);
        try (MockedStatic<Bukkit> b = mockStatic(Bukkit.class)) {
            b.when(() -> Bukkit.getOfflinePlayerIfCached("Ana")).thenReturn(ana);
            assertSame(ana, Players.find("Ana"));
            b.verify(Bukkit::getOfflinePlayers, never());
        }
    }

    @Test void aPlayerOutOfTheCacheIsFoundByNameInAnyCase() {
        OfflinePlayer ana = player("Ana", UUID.randomUUID(), true);
        OfflinePlayer[] all = {player(null, UUID.randomUUID(), true), ana};
        try (MockedStatic<Bukkit> b = mockStatic(Bukkit.class)) {
            b.when(() -> Bukkit.getOfflinePlayerIfCached(anyString())).thenReturn(null);
            b.when(Bukkit::getOfflinePlayers).thenReturn(all);
            assertSame(ana, Players.find("aNA"));
        }
    }

    @Test void aUuidOfSomeoneWhoPlayedWorks() {
        UUID id = UUID.randomUUID();
        OfflinePlayer ana = player("Ana", id, true);
        try (MockedStatic<Bukkit> b = mockStatic(Bukkit.class)) {
            b.when(() -> Bukkit.getOfflinePlayer(id)).thenReturn(ana);
            assertSame(ana, Players.find(id.toString()));
        }
    }

    @Test void nobodyGivesNull() {
        UUID id = UUID.randomUUID();
        OfflinePlayer stranger = player(null, id, false);
        OfflinePlayer[] all = {player("Bea", UUID.randomUUID(), true)};
        try (MockedStatic<Bukkit> b = mockStatic(Bukkit.class)) {
            b.when(() -> Bukkit.getOfflinePlayer(id)).thenReturn(stranger);
            b.when(Bukkit::getOfflinePlayers).thenReturn(all);
            assertNull(Players.find("Ana"));
            assertNull(Players.find(id.toString()));
        }
    }
}
