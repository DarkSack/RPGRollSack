package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.overhaul.variant.EntitySupport;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSpawn;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** El tope por jugador vale en toda la zona de aparición vanilla (24-128 bloques), no solo cerca. */
class PlayerCapDistanceTest {

    private static final int FAR = 100;

    private final SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final UUID playerId = UUID.randomUUID();
    private boolean fits = true;

    private Optional<VariantDefinition> spawnFarFromThePlayer() {

        VariantDefinition variant = new VariantDefinition("desert_creeper", "CREEPER", "creeper", null,
                VariantConditions.none(), new VariantSpawn(1, Set.of("NATURAL"), 1, null), null, null, null, null,
                null, null, false, null, null, null, null, true, null, null);
        VariantManager variants = mock(VariantManager.class);
        when(variants.forType("CREEPER")).thenReturn(List.of(variant));

        VanillaEntityCatalog catalog = mock(VanillaEntityCatalog.class);
        when(catalog.support("CREEPER")).thenReturn(EntitySupport.VARIANTS);

        VariantApplier applier = mock(VariantApplier.class);
        when(applier.variantId(any())).thenReturn(Optional.empty());
        when(applier.apply(any(), any())).thenReturn(true);

        when(world.getName()).thenReturn("world");
        when(world.getPlayers()).thenReturn(List.of(player));
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));

        Creeper creeper = mock(Creeper.class);
        when(creeper.getType()).thenReturn(EntityType.CREEPER);
        when(creeper.getLocation()).thenReturn(new Location(world, FAR, 64, 0));

        SpawnContextFactory contexts = mock(SpawnContextFactory.class);
        when(contexts.of(any(), any(), any())).thenReturn(mock(SpawnContext.class));

        SpawnRuleEngine spawns = new SpawnRuleEngine(variants, () -> catalog, applier, mock(VariantRuntime.class), caps,
                mock(ExtraSpawnManager.class), contexts, mock(MobInstanceService.class), type -> true);
        spawns.filter((entity, candidate) -> fits);
        return spawns.tryApply(creeper, "NATURAL");
    }

    /** Una cría, con una variante que no las admite, sigue siendo vanilla. */
    @Test
    void aMobThatDoesNotFitStaysVanilla() {
        fits = false;
        assertFalse(spawnFarFromThePlayer().isPresent());
    }

    @Test
    void capCountsSpawnsFarFromThePlayer() {

        assertTrue(spawnFarFromThePlayer().isPresent());

        for (int i = 0; i < PerformanceSettings.DEFAULTS.perPlayer(); i++) {
            caps.add(UUID.randomUUID(), 1000L + i, "world", "creeper", playerId);
        }
        assertFalse(spawnFarFromThePlayer().isPresent());
    }
}
