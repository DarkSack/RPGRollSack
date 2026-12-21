package com.sack.rpgroll.traders.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class DungeonClearsTest {

    /** Lo que Dungeons tiene guardado de cada jugador, el mismo mapa que él va cambiando. */
    final Map<UUID, Map<String, Long>> saved = new HashMap<>();
    final List<String> progress = new ArrayList<>();
    final DungeonClears clears = new DungeonClears(id -> saved.computeIfAbsent(id, i -> new HashMap<>()),
            (player, type, params, amount) -> progress.add(player.getName() + " " + type + " " + params + " " + amount));
    final Player ana = player("Ana", 1);
    final Player bob = player("Bob", 2);

    static Player player(String name, long id) {
        Player p = mock(Player.class);
        when(p.getName()).thenReturn(name);
        when(p.getUniqueId()).thenReturn(new UUID(0, id));
        return p;
    }

    void clear(Player p, String dungeon, long at) {
        saved.computeIfAbsent(p.getUniqueId(), i -> new HashMap<>()).put(dungeon, at);
    }

    @Test
    void whatWasClearedBeforeDoesNotCount() {
        clear(ana, "cripta", 5);
        clears.tick(List.of(ana));
        clears.tick(List.of(ana));
        assertEquals(List.of(), progress);
    }

    @Test
    void eachClearCountsOnceForEachOneOnline() {
        clears.tick(List.of(ana, bob));
        clear(ana, "cripta", 10);
        clear(bob, "cripta", 10);
        clears.tick(List.of(ana, bob));
        clears.tick(List.of(ana, bob));
        assertEquals(List.of("Ana CLEAR_DUNGEON {dungeon=cripta} 1", "Bob CLEAR_DUNGEON {dungeon=cripta} 1"), progress);
        clear(ana, "cripta", 20); // repetida
        clear(ana, "mina", 20);
        clears.tick(List.of(ana, bob));
        assertEquals(4, progress.size());
        assertEquals(List.of("Ana CLEAR_DUNGEON {dungeon=cripta} 1", "Ana CLEAR_DUNGEON {dungeon=mina} 1"),
                progress.subList(2, 4).stream().sorted().toList());
    }

    @Test
    void leavingAndComingBackAddsNothing() {
        clears.tick(List.of(ana));
        clears.tick(List.of());
        clear(ana, "cripta", 10); // su grupo la completó sin él
        clears.tick(List.of(ana));
        clears.tick(List.of(ana));
        assertEquals(List.of(), progress);
    }
}
