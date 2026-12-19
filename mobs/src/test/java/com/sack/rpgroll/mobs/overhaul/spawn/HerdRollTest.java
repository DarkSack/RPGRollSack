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
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Una manada sale entera de la misma variante: se sortea la zona de 2×2 chunks, no cada animal. */
class HerdRollTest {

    @Test
    void sameZoneSameResult() {
        double value = HerdRoll.value(42, 10, 20, "highland_cow");
        assertEquals(value, HerdRoll.value(42, 11, 21, "highland_cow"));
        assertNotEquals(value, HerdRoll.value(42, 12, 20, "highland_cow"));
        assertNotEquals(value, HerdRoll.value(43, 10, 20, "highland_cow"));
    }

    @Test
    void negativeChunksShareTheirZone() {
        assertEquals(HerdRoll.value(42, -2, -2, "v"), HerdRoll.value(42, -1, -1, "v"));
        assertNotEquals(HerdRoll.value(42, -1, 0, "v"), HerdRoll.value(42, 0, 0, "v"));
    }

    @Test
    void theProportionHolds() {
        int hits = 0;
        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                double value = HerdRoll.value(20261219, (x - 50) * 2, (z - 50) * 2, "highland_cow");
                assertTrue(value >= 0 && value < 1);
                hits += value < 0.2 ? 1 : 0;
            }
        }
        assertEquals(0.2, hits / 10_000.0, 0.02);
    }

    /** Dos variantes al 50 % en el mismo bioma: coinciden en una de cada cuatro zonas, no en la mitad. */
    @Test
    void variantsRollApart() {
        int both = 0;
        for (int i = 0; i < 10_000; i++) {
            both += HerdRoll.value(7, i * 2, 0, "a") < 0.5 && HerdRoll.value(7, i * 2, 0, "b") < 0.5 ? 1 : 0;
        }
        assertEquals(0.25, both / 10_000.0, 0.02);
    }

    private static VariantDefinition cow(String id, boolean herd) {
        return new VariantDefinition(id, "COW", "cow", null, null,
                new VariantSpawn(0.5, Set.of("NATURAL"), 1, null, herd), null, null, null, null, null, null, false,
                null, null, null, null, true, null, null);
    }

    /** Qué sale en 24 vacas de la misma zona. */
    private static Set<String> herd(int zone, boolean herd) {

        List<VariantDefinition> cows = List.of(cow("a", herd), cow("b", herd));
        VariantManager variants = mock(VariantManager.class);
        when(variants.forType("COW")).thenReturn(cows);
        VanillaEntityCatalog catalog = mock(VanillaEntityCatalog.class);
        when(catalog.support("COW")).thenReturn(EntitySupport.VARIANTS);
        VariantApplier applier = mock(VariantApplier.class);
        when(applier.variantId(any())).thenReturn(Optional.empty());
        when(applier.apply(any(), any())).thenReturn(true);
        SpawnContextFactory contexts = mock(SpawnContextFactory.class);
        when(contexts.of(any(), any(), any())).thenReturn(mock(SpawnContext.class));
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(world.getSeed()).thenReturn(99L);
        when(world.getPlayers()).thenReturn(List.of());

        SpawnRuleEngine engine = new SpawnRuleEngine(variants, () -> catalog, applier, mock(VariantRuntime.class),
                new SpawnCaps(PerformanceSettings.DEFAULTS), mock(ExtraSpawnManager.class), contexts,
                mock(MobInstanceService.class), type -> true);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 24; i++) {
            Cow cow = mock(Cow.class);
            when(cow.getType()).thenReturn(EntityType.COW);
            when(cow.getLocation()).thenReturn(new Location(world, zone * 32 + i, 64, zone * 32 + 31 - i));
            seen.add(engine.tryApply(cow, "NATURAL").map(VariantDefinition::id).orElse("vanilla"));
        }
        return seen;
    }

    @Test
    void wholeHerdGetsTheSame() {
        Set<String> across = new HashSet<>();
        for (int zone = -10; zone < 10; zone++) {
            Set<String> seen = herd(zone, true);
            assertEquals(1, seen.size(), "zona " + zone + ": " + seen);
            across.addAll(seen);
        }
        assertEquals(Set.of("a", "b", "vanilla"), across);
    }

    @Test
    void eachRollsEveryAnimal() {
        assertTrue(herd(3, false).size() > 1);
    }
}
