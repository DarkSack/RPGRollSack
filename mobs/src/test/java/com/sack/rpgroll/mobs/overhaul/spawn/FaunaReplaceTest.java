package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSpawn;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@code fauna.replace: false}: los animales nuevos salen vanilla y los hostiles siguen como siempre. */
class FaunaReplaceTest {

    private final World world = mock(World.class);
    private final VariantManager variants = mock(VariantManager.class);
    private final VariantApplier applier = mock(VariantApplier.class);
    private final ExtraSpawnManager extras = mock(ExtraSpawnManager.class);
    private final SpawnContextFactory contexts = mock(SpawnContextFactory.class);
    private final VanillaEntityCatalog catalog = mock(VanillaEntityCatalog.class);

    private final SpawnRuleEngine engine = new SpawnRuleEngine(variants, () -> catalog, applier,
            mock(VariantRuntime.class), new SpawnCaps(PerformanceSettings.DEFAULTS), extras, contexts,
            mock(MobInstanceService.class), type -> !type.equals("COW"));

    private static VariantDefinition variant(String type) {
        return new VariantDefinition("my_" + type, type, null, null, null,
                new VariantSpawn(1, Set.of("NATURAL", "CHUNK_GEN"), 1, null), null, null, null, null, null, null, false,
                null, null, null, null, true, null, null);
    }

    @BeforeEach
    void setUp() {
        for (String type : List.of("COW", "CREEPER")) {
            VariantDefinition variant = variant(type);
            when(variants.forType(type)).thenReturn(List.of(variant));
            when(variants.get(variant.id())).thenReturn(Optional.of(variant));
        }
        when(catalog.support(any())).thenReturn(EntitySupport.VARIANTS);
        when(applier.variantId(any())).thenReturn(Optional.empty());
        when(applier.apply(any(), any())).thenReturn(true);
        when(world.getName()).thenReturn("world");
        when(world.getPlayers()).thenReturn(List.of());
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(contexts.of(any(), any(), any())).thenReturn(mock(SpawnContext.class));
    }

    private <T extends LivingEntity> T entity(Class<T> kind, EntityType type) {
        T entity = mock(kind);
        when(entity.getType()).thenReturn(type);
        when(entity.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        return entity;
    }

    private CreatureSpawnEvent natural(LivingEntity entity) {
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(entity);
        when(event.getSpawnReason()).thenReturn(CreatureSpawnEvent.SpawnReason.NATURAL);
        return event;
    }

    @Test
    void replaceOffStopsNewAnimalsOnly() {
        Cow cow = entity(Cow.class, EntityType.COW);
        Creeper creeper = entity(Creeper.class, EntityType.CREEPER);
        engine.onSpawn(natural(cow));
        engine.onGenerated(cow);
        engine.onSpawn(natural(creeper));
        verify(applier, never()).apply(eq(cow), any());
        verify(applier).apply(eq(creeper), any());
    }

    /** Una regla extra hostil puede colgar de un animal: los creepers de los campos de champiñones. */
    @Test
    void anAnimalStillBringsHostileExtras() {
        Location at = mock(Location.class);
        when(at.getWorld()).thenReturn(world);
        when(at.getBlock()).thenReturn(mock(Block.class));
        CreatureSpawnEvent event = natural(entity(Cow.class, EntityType.COW));
        when(event.getLocation()).thenReturn(at);
        ExtraSpawnRule hostile = mock(ExtraSpawnRule.class);
        when(hostile.variant()).thenReturn("my_CREEPER");
        ExtraSpawnRule animal = mock(ExtraSpawnRule.class);
        when(animal.variant()).thenReturn("my_COW");
        when(extras.onNaturalSpawn(any(), any(), any(), any())).thenReturn(List.of(hostile, animal));

        try (MockedStatic<SpawnContextFactory> biomes = mockStatic(SpawnContextFactory.class)) {
            engine.onSpawned(event);
        }
        // Cuántas nacen solo se mira al crearlas.
        verify(hostile).groupMin();
        verify(animal, never()).groupMin();
    }
}
