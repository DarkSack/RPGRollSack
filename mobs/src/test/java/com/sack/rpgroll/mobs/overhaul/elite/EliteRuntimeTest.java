package com.sack.rpgroll.mobs.overhaul.elite;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.overhaul.FakeMob;

import org.bukkit.Bukkit;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class EliteRuntimeTest {

    private final EliteWorld w = new EliteWorld("{id: giant, multipliers: {health: 1.5}}", "{id: armored, add: {armor: 6}}");
    private final FakeMob<Zombie> zombie = w.zombie(20);

    @AfterEach
    void tearDown() {
        w.close();
    }

    private void add(FakeMob<Zombie> mob) {
        EntityAddToWorldEvent event = mock(EntityAddToWorldEvent.class);
        when(event.getEntity()).thenReturn(mob.entity);
        w.runtime.onAdd(event);
    }

    private void remove(FakeMob<Zombie> mob) {
        EntityRemoveFromWorldEvent event = mock(EntityRemoveFromWorldEvent.class);
        when(event.getEntity()).thenReturn(mob.entity);
        w.runtime.onRemove(event);
    }

    private void rescan() {
        when(w.world.getLivingEntities()).thenReturn(List.of(zombie.entity));
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getWorlds).thenReturn(List.of(w.world));
            w.runtime.rescan();
        }
    }

    @Test
    void aReloadedChunkDoesNotGrowAgain() {
        w.applier.apply(zombie.entity, w.all("giant", "armored"));
        add(zombie);
        assertEquals(Set.of(zombie.entity.getUniqueId()), w.runtime.loaded());
        assertEquals(1, w.caps.tracked());
        zombie.health = 7;
        remove(zombie);
        assertTrue(w.runtime.loaded().isEmpty());
        assertEquals(0, w.caps.tracked());
        add(zombie);
        rescan();
        assertEquals(7, zombie.health);
        assertEquals(30, zombie.value("max_health"));
        assertEquals(8, zombie.value("armor"));
        assertEquals(w.all("giant", "armored"), w.runtime.of(zombie.entity));
    }

    @Test
    void turningThemOffCleansTheLoadedOnes() {
        w.applier.apply(zombie.entity, w.all("giant"));
        add(zombie);
        w.enabled = false;
        rescan();
        assertEquals(20, zombie.value("max_health"));
        assertEquals(20, zombie.health);
        assertTrue(w.runtime.of(zombie.entity).isEmpty());
        assertTrue(w.runtime.loaded().isEmpty());
        assertEquals(0, w.caps.tracked());
        assertTrue(zombie.data.isEmpty());
    }

    @Test
    void aDeletedFileIsForgotten() {
        w.applier.apply(zombie.entity, w.all("giant", "armored"));
        add(zombie);
        zombie.health = 4;
        w.files.remove("giant");
        rescan();
        assertEquals(List.of("armored"), w.applier.ids(zombie.entity));
        assertEquals(20, zombie.value("max_health"));
        assertEquals(8, zombie.value("armor"));
        assertEquals(4, zombie.health);
        w.files.clear();
        rescan();
        assertTrue(w.runtime.loaded().isEmpty());
        assertEquals(2, zombie.value("armor"));
    }

    @Test
    void normalOnesAreNotCounted() {
        add(zombie);
        assertTrue(w.runtime.loaded().isEmpty());
        assertEquals(List.of(), w.runtime.of(zombie.entity));
    }

    // ============ /mobadmin overhaul elite ============

    @Test
    void theCommandReplacesThePrevious() {
        w.runtime.set(zombie.entity, w.all("giant"));
        w.runtime.set(zombie.entity, w.all("armored"));
        assertEquals(List.of("armored"), w.applier.ids(zombie.entity));
        assertEquals(w.all("armored"), w.runtime.of(zombie.entity));
        assertEquals(20, zombie.value("max_health"));
        assertEquals(8, zombie.value("armor"));
        assertEquals(1, w.caps.tracked());
    }

    @Test
    void noneCleans() {
        w.runtime.set(zombie.entity, w.all("giant"));
        w.runtime.set(zombie.entity, List.of());
        assertTrue(zombie.data.isEmpty());
        assertEquals(20, zombie.value("max_health"));
        assertTrue(w.runtime.loaded().isEmpty());
    }
}
