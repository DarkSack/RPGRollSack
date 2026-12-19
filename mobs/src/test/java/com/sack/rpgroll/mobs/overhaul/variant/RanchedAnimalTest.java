package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnManager;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContext;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnRuleEngine;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Los animales de RPGRoll-Ranching tienen raza, modelo y clics propios: Mobs no los toca. */
class RanchedAnimalTest {

    private final World world = mock(World.class);
    private final Cow cow = mock(Cow.class);
    private final PersistentDataContainer data = mock(PersistentDataContainer.class);
    private final VariantManager variants = mock(VariantManager.class);
    private final VariantApplier applier = mock(VariantApplier.class);
    private final SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
    private final VariantRuntime runtime = new VariantRuntime(variants, applier, caps);
    private final VariantDefinition variant = new VariantDefinition("highland_cow", "COW", "cow", null, null,
            new VariantSpawn(1, Set.of("NATURAL"), 1, null), null, null, null, null, null, null, false, null, null,
            null, null, true, null, null);

    @BeforeEach
    void setUp() {
        when(world.getName()).thenReturn("world");
        when(world.getPlayers()).thenReturn(List.of());
        when(cow.getUniqueId()).thenReturn(UUID.randomUUID());
        when(cow.getType()).thenReturn(EntityType.COW);
        when(cow.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(cow.getPersistentDataContainer()).thenReturn(data);
        when(variants.forType("COW")).thenReturn(List.of(variant));
        when(variants.get("highland_cow")).thenReturn(Optional.of(variant));
        when(applier.variantId(cow)).thenReturn(Optional.empty());
        when(applier.apply(any(), any())).thenReturn(true);
    }

    private void ranched() {
        when(data.has(new NamespacedKey("rpgrollranching", "tracked"))).thenReturn(true);
    }

    private boolean gets(String catalog) throws Exception {
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.loadFromString("cow: {support: variants}\n" + catalog);
        VanillaEntityCatalog types = VanillaEntityCatalog.parse(yaml);
        SpawnContextFactory contexts = mock(SpawnContextFactory.class);
        when(contexts.of(any(), any(), any())).thenReturn(mock(SpawnContext.class));
        return new SpawnRuleEngine(variants, () -> types, applier, runtime, caps, mock(ExtraSpawnManager.class),
                contexts, mock(MobInstanceService.class), type -> true).tryApply(cow, "NATURAL").isPresent();
    }

    @Test
    void aRanchedAnimalGetsNoVariant() throws Exception {
        assertTrue(gets(""));
        ranched();
        assertFalse(gets(""));
        assertTrue(gets("protect-ranching: false"));
    }

    @Test
    void losesItWhenMarkedLater() {
        when(applier.variantId(cow)).thenReturn(Optional.of("highland_cow"));
        runtime.track(cow);
        assertEquals(1, caps.tracked());
        assertFalse(runtime.releaseRanched(cow));

        ranched();
        assertTrue(runtime.releaseRanched(cow));
        verify(applier).strip(cow);
        assertEquals(0, caps.tracked());
        assertEquals(Set.of(), runtime.loaded());
    }

    @Test
    void loadedAlreadyMarkedLosesItToo() {
        when(applier.variantId(cow)).thenReturn(Optional.of("highland_cow"));
        ranched();
        runtime.track(cow);
        verify(applier).strip(cow);
        verify(applier, never()).attachVisuals(any(), any());
        assertEquals(0, caps.tracked());
    }

    @Test
    void keepsItWithTheProtectionOff() {
        when(applier.variantId(cow)).thenReturn(Optional.of("highland_cow"));
        ranched();
        runtime.protectRanching(() -> false);
        runtime.track(cow);
        verify(applier, never()).strip(any());
        assertEquals(1, caps.tracked());
    }
}
