package com.sack.rpgroll.traders.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.traders.fakes.Pdc;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

class MobsBodyTest {

    static final NamespacedKey DEFINITION = new NamespacedKey("rpgroll-mobs", "mob-definition-id");

    @TempDir Path dir;
    final World world = mock(World.class);
    final Location at = new Location(world, 0, 64, 0);
    final Zombie zombie = Pdc.on(mock(Zombie.class));
    final Map<UUID, ActiveMobState> active = new HashMap<>();
    final MobEngine engine = mock(MobEngine.class);

    @SuppressWarnings("unchecked")
    MobsBody body(Function<String, Optional<MobDefinition>> registered) {
        when(zombie.getUniqueId()).thenReturn(UUID.randomUUID());
        when(zombie.isValid()).thenReturn(true);
        when(world.spawn(any(Location.class), eq(Zombie.class), anyBoolean(), any(Consumer.class))).thenAnswer(i -> {
            i.<Consumer<LivingEntity>>getArgument(3).accept(zombie);
            return zombie;
        });
        when(engine.getActiveMobs()).thenReturn(active);
        when(engine.adopt(any(), any(), anyBoolean())).thenAnswer(i -> {
            active.put(zombie.getUniqueId(), mock(ActiveMobState.class));
            zombie.getPersistentDataContainer().set(DEFINITION, PersistentDataType.STRING, "x");
            return zombie;
        });
        return new MobsBody(engine, registered, dir, Logger.getAnonymousLogger());
    }

    static MobDefinition mob(String extra) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("id: ogro\nbase-entity-type: ZOMBIE\n" + extra);
        return new MobParser().parse(c);
    }

    @Test
    void hostileMobStopsBeingActive() throws Exception {
        MobDefinition d = mob("ai: {goals: [ATTACK_PLAYERS], melee: true}\n");
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            assertTrue(body(id -> Optional.of(d)).spawn(at, "ogro", e -> { }).isPresent());
        }
        assertTrue(active.isEmpty());
        assertFalse(zombie.getPersistentDataContainer().has(DEFINITION));
    }

    @Test
    void modeledBodyHasOneClickBoxWhileItHasItsModel() throws Exception {
        MobDefinition d = mob("model: {model-engine-id: goblin}\n");
        Interaction box = Pdc.on(mock(Interaction.class));
        when(box.isValid()).thenReturn(true);
        when(zombie.getWorld()).thenReturn(world);
        when(zombie.getLocation()).thenReturn(at);
        MobsBody body = body(id -> Optional.of(d));
        java.util.List<Interaction> spawned = new java.util.ArrayList<>();
        when(world.spawn(any(Location.class), eq(Interaction.class), anyBoolean(), any(Consumer.class)))
                .thenAnswer(i -> {
                    i.<Consumer<Interaction>>getArgument(3).accept(box);
                    spawned.add(box);
                    return box;
                });
        UUID instance = UUID.randomUUID();
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            // FMM tarda en arrancar: al principio no hay modelo ni caja.
            body.spawn(at, "ogro", e -> BodyMark.set(e, instance, com.sack.rpgroll.traders.model.BodyDef.PLAIN));
            assertTrue(spawned.isEmpty());
            models.when(() -> ModelsIntegration.ensureAttached(any(), any(), any())).thenReturn(true);
            body.refresh(zombie, "ogro");
            body.refresh(zombie, "ogro");
            assertEquals(1, spawned.size());
            assertEquals(Optional.of(instance), BodyMark.of(box));
            verify(box).setPersistent(false);
            body.removed(zombie);
            verify(box).remove();
        }
    }

    @Test
    void bossBarIsRejected() throws Exception {
        MobDefinition d = mob("bossbar: {enabled: true}\nboss-bar: {enabled: true}\n");
        assertTrue(d.bossBar().enabled());
        assertTrue(body(id -> Optional.of(d)).spawn(at, "ogro", e -> { }).isEmpty());
        verify(engine, never()).adopt(any(), any(), anyBoolean());
    }

    @Test
    void ownFolderIsTheSecondChoice() throws Exception {
        Files.writeString(dir.resolve("ogro.yml"), "id: ogro\nbase-entity-type: ZOMBIE\n");
        Files.writeString(dir.resolve("roto.yml"), "id: roto\n");
        try (MockedStatic<ModelsIntegration> models = mockStatic(ModelsIntegration.class)) {
            MobsBody body = body(id -> Optional.empty());
            assertTrue(body.spawn(at, "ogro", e -> { }).isPresent());
            assertEquals(Optional.empty(), body.spawn(at, "roto", e -> { }));
        }
    }
}
