package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnManager;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRule;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnRuleEngine;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Una criatura original nace ya siéndolo, se va sola y nunca enseña a la vanilla que lleva debajo. */
class OriginalsTest {

    private static final NamespacedKey VARIANT = new NamespacedKey("rpgroll-mobs", "variant");

    private final World world = mock(World.class);
    private final Location at = new Location(world, 0, 64, 0);
    private final Cow cow = mock(Cow.class);
    private final Map<NamespacedKey, Object> data = new HashMap<>();
    private final VariantManager variants = mock(VariantManager.class);
    private final VariantApplier applier = mock(VariantApplier.class);
    private final ExtraSpawnManager extras = mock(ExtraSpawnManager.class);
    private final SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
    private final VariantRuntime runtime = new VariantRuntime(variants, applier, caps);
    private final SpawnRuleEngine engine = new SpawnRuleEngine(variants, VanillaEntityCatalog::empty, applier, runtime,
            caps, extras, mock(SpawnContextFactory.class), mock(MobInstanceService.class), type -> false);
    private VariantDefinition deer;
    private MockedStatic<ModelsIntegration> models;
    private MockedStatic<Bukkit> bukkit;

    @BeforeEach
    void setUp() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: deer, entity: COW, original: true, model: {id: rpgroll_deer}}");
        deer = new VariantParser().parse(yaml);

        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(call -> data.put(call.getArgument(0), call.getArgument(2))).when(pdc)
                .set(any(NamespacedKey.class), any(PersistentDataType.class), any());
        when(pdc.has(any(NamespacedKey.class))).thenAnswer(call -> data.containsKey(call.<NamespacedKey>getArgument(0)));

        when(world.getName()).thenReturn("world");
        when(world.getPlayers()).thenReturn(List.of());
        when(cow.getUniqueId()).thenReturn(UUID.randomUUID());
        when(cow.getType()).thenReturn(EntityType.COW);
        when(cow.getWorld()).thenReturn(world);
        when(cow.getLocation()).thenReturn(at);
        when(cow.isValid()).thenReturn(true);
        when(cow.getPersistentDataContainer()).thenReturn(pdc);
        when(applier.variantKey()).thenReturn(VARIANT);
        when(applier.variantId(cow)).thenAnswer(call -> Optional.ofNullable((String) data.get(VARIANT)));
        when(applier.apply(any(), any())).thenReturn(true);
        when(variants.get("deer")).thenReturn(Optional.of(deer));
        born(() -> { });

        models = mockStatic(ModelsIntegration.class);
        models.when(() -> ModelsIntegration.canShow("rpgroll_deer")).thenReturn(true);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(world));
    }

    @AfterEach
    void tearDown() {
        models.close();
        bukkit.close();
    }

    /** @param onSpawn lo que ve quien escucha CreatureSpawnEvent: el servidor ya pasó por el Consumer */
    private void born(Runnable onSpawn) {
        when(world.spawnEntity(eq(at), eq(EntityType.COW), eq(SpawnReason.CUSTOM), any())).thenAnswer(call -> {
            call.<Consumer<Entity>>getArgument(3).accept(cow);
            onSpawn.run();
            return cow;
        });
    }

    private Optional<?> spawn() {
        return engine.spawnVariant(deer, EntityType.COW, at);
    }

    /** Quien pregunte al aparecer (rareza, tamaño, otros plugins) ya la ve como lo que es, y el cliente no ve la vaca. */
    @Test
    void isMarkedBeforeItAppears() {
        born(() -> {
            assertEquals("deer", data.get(VARIANT));
            assertTrue(Originals.is(cow));
            verify(cow).setAdult();
            models.verify(() -> ModelsIntegration.conceal(cow));
        });
        assertTrue(spawn().isPresent());
    }

    /** Un zombi «líder» trae hasta el cuádruple de vida y llama a otros al golpearlo, por encima de lo que diga el YAML. */
    @Test
    void aZombieBasedOneIsNeverALeader() {
        Drowned drowned = mock(Drowned.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(drowned.getPersistentDataContainer()).thenReturn(pdc);
        AttributeInstance health = mock(AttributeInstance.class);
        AttributeInstance reinforcements = mock(AttributeInstance.class);
        try (MockedStatic<VariantApplier> attributes = mockStatic(VariantApplier.class)) {
            attributes.when(() -> VariantApplier.instance(drowned, "max_health")).thenReturn(health);
            attributes.when(() -> VariantApplier.instance(drowned, "spawn_reinforcements")).thenReturn(reinforcements);
            Originals.born(drowned, VARIANT, "crocodile");
        }
        verify(health).removeModifier(NamespacedKey.minecraft("leader_zombie_bonus"));
        verify(reinforcements).removeModifier(NamespacedKey.minecraft("leader_zombie_bonus"));
    }

    @Test
    void isNotSaved() {
        spawn();
        verify(cow).setPersistent(false);
    }

    @Test
    void noModelNoCreature() {
        models.when(() -> ModelsIntegration.canShow("rpgroll_deer")).thenReturn(false);
        assertTrue(spawn().isEmpty());
        verify(world, never()).spawnEntity(any(), any(), any(), any());
    }

    /** Sin esto quedaría una vaca invisible. */
    @Test
    void aCancelledApplyLeavesNothing() {
        when(applier.apply(any(), any())).thenReturn(false);
        assertTrue(spawn().isEmpty());
        verify(cow).remove();
    }

    @Test
    void aSpawnCancelledByAnotherPluginLeavesNothing() {
        when(cow.isValid()).thenReturn(false);
        assertTrue(spawn().isEmpty());
        verify(applier, never()).apply(any(), any());
    }

    private void loaded() {
        spawn();
        when(world.getLivingEntities()).thenReturn(List.of(cow));
    }

    /** Alguien borró su archivo y recargó. */
    @Test
    void anOrphanGoesAway() {
        loaded();
        when(variants.get("deer")).thenReturn(Optional.empty());
        runtime.rescan();
        verify(cow).remove();
    }

    @Test
    void aNamedOrphanStays() {
        loaded();
        when(cow.customName()).thenReturn(Component.text("Bambú"));
        when(variants.get("deer")).thenReturn(Optional.empty());
        runtime.rescan();
        verify(cow, never()).remove();
        verify(applier).strip(cow);
    }

    @Test
    void switchedOffTheyLeaveUnlessTheyAreSomeones() {
        loaded();
        runtime.originals(() -> false);
        when(cow.isLeashed()).thenReturn(true);
        runtime.rescan();
        verify(cow, never()).remove();
        when(cow.isLeashed()).thenReturn(false);
        runtime.rescan();
        verify(cow).remove();
    }

    @Test
    void whoIsKeptIsSaved() {
        Originals.keep(cow);
        verify(cow).setPersistent(true);
        when(cow.isPersistent()).thenReturn(true);
        assertEquals(false, Originals.leaves(cow));
    }

    /** Ni lejos de los jugadores ni con más modelos de la cuenta alrededor se ve la vaca. */
    @Test
    void itsBaseIsNeverShown() {
        models.when(() -> ModelsIntegration.ensureAttached(any(), any(), any(), anyDouble())).thenReturn(true);
        runtime.attachModel(cow, deer);
        assertEquals(1, runtime.modeled().size());
        models.verify(() -> ModelsIntegration.reveal(any()), never());
    }

    @Test
    void withoutItsModelItLeaves() {
        models.when(() -> ModelsIntegration.canShow("rpgroll_deer")).thenReturn(false);
        runtime.attachModel(cow, deer);
        verify(cow).remove();
    }

    /** FreeMinecraftModels tarda en arrancar: la que tiene nombre espera escondida. */
    @Test
    void aKeptOneWaitsForItsModel() {
        models.when(() -> ModelsIntegration.canShow("rpgroll_deer")).thenReturn(false);
        models.when(ModelsIntegration::isAvailable).thenReturn(true);
        when(cow.isPersistent()).thenReturn(true);
        runtime.attachModel(cow, deer);
        verify(cow, never()).remove();
        models.verify(() -> ModelsIntegration.conceal(cow));

        models.when(ModelsIntegration::isAvailable).thenReturn(false);
        runtime.attachModel(cow, deer);
        models.verify(() -> ModelsIntegration.reveal(cow));
    }

    /** Su regla no depende de replace-vanilla, sino de su propio interruptor. */
    @Test
    void originalsOffStopsTheRules() {
        Location near = mock(Location.class);
        when(near.getWorld()).thenReturn(world);
        when(near.getBlock()).thenReturn(mock(Block.class));
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(cow);
        when(event.getSpawnReason()).thenReturn(SpawnReason.NATURAL);
        when(event.getLocation()).thenReturn(near);
        ExtraSpawnRule rule = mock(ExtraSpawnRule.class);
        when(rule.variant()).thenReturn("deer");
        when(extras.onNaturalSpawn(any(), any(), any(), any())).thenReturn(List.of(rule));

        engine.originals(() -> false);
        try (MockedStatic<SpawnContextFactory> biomes = mockStatic(SpawnContextFactory.class)) {
            engine.onSpawned(event);
            verify(rule, never()).groupMin();
            engine.originals(() -> true);
            engine.onSpawned(event);
            verify(rule).groupMin();
        }
    }
}
