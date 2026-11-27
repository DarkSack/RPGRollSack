package com.sack.rpgroll.structures.api;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.structures.catalog.BuildOrder;
import com.sack.rpgroll.structures.catalog.PlacementRules;
import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.catalog.StructureLoader;
import com.sack.rpgroll.structures.catalog.StructureRegistry;
import com.sack.rpgroll.structures.config.CategorySettings;
import com.sack.rpgroll.structures.material.MaterialRegistry;
import com.sack.rpgroll.structures.module.ModuleRegistry;
import com.sack.rpgroll.structures.project.ProjectService;
import com.sack.rpgroll.structures.storage.WorkbenchRecord;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StructuresApiImplTest {

    final StructureRegistry registry = new StructureRegistry();
    final List<WorkbenchRecord> benches = new ArrayList<>();
    final UUID me = UUID.randomUUID();
    final Player player = mock(Player.class);
    StructuresApiImpl api;

    static StructureDefinition def(String id, WorkbenchTier tier, List<String> worlds) {
        BlockSource src = mock(BlockSource.class);
        return new StructureDefinition(id, Map.of(), "casas", tier, null, null, src, List.of(), 0, true,
                BuildOrder.BOTTOM_UP, List.of(), 1, 1, new PlacementRules(false, false, worlds, List.of(), Set.of()),
                "rpgrollstructures.build." + id);
    }

    WorkbenchRecord bench(UUID owner, WorkbenchTier tier) {
        return new WorkbenchRecord(UUID.randomUUID(), owner, "world", 0, 64, 0, tier, 1, false, 0);
    }

    @BeforeEach void setUp() {
        registry.replace(new StructureLoader.LoadResult(List.of(def("torre", WorkbenchTier.INGENIERO, List.of()),
                def("casa", WorkbenchTier.CONSTRUCTOR, List.of("world"))), List.of()));
        when(player.getUniqueId()).thenReturn(me);
        when(player.hasPermission(anyString())).thenReturn(true);
        World w = mock(World.class);
        when(w.getName()).thenReturn("world");
        when(player.getWorld()).thenReturn(w);
        api = new StructuresApiImpl(registry, () -> CategorySettings.from(new YamlConfiguration(), s -> {}),
                mock(ProjectService.class), new MaterialRegistry(), new ModuleRegistry(), () -> benches);
    }

    @Test void missingGivesTheTierReasonWithALevelOneBench() {
        benches.add(bench(me, WorkbenchTier.CONSTRUCTOR));
        benches.add(bench(UUID.randomUUID(), WorkbenchTier.ARQUITECTO)); // de otro: no cuenta
        assertEquals(List.of("catalog.locked-tier"), api.missing(player, "torre"));
        assertEquals(List.of(), api.missing(player, "casa"));
    }

    @Test void draftsAreNotInTheApiCatalog() {
        StructureDefinition d = def("borrador", WorkbenchTier.CONSTRUCTOR, List.of());
        StructureDefinition draft = new StructureDefinition(d.id(), d.names(), d.category(), d.tier(), d.icon(),
                d.schematic(), d.blocks(), d.materials(), d.money(), d.instant(), d.order(), d.customOrder(),
                d.blocksPerCycle(), d.ticksPerCycle(), d.placement(), d.permission(), null, null, null, null, "",
                true);
        registry.replace(new StructureLoader.LoadResult(List.of(draft, def("casa", WorkbenchTier.CONSTRUCTOR,
                List.of())), List.of()));
        benches.add(bench(me, WorkbenchTier.ARQUITECTO));
        assertEquals(List.of("casa"), api.structures().stream().map(StructureDefinition::id).toList());
        assertTrue(api.structure("borrador").isEmpty());
        assertEquals(List.of("catalog.unknown"), api.missing(player, "borrador"));
    }

    @Test void missingWithTheRightBenchIsEmpty() {
        benches.add(bench(me, WorkbenchTier.INGENIERO));
        assertEquals(List.of(), api.missing(player, "torre"));
    }

    @Test void missingNamesPermissionWorldAndUnknown() {
        benches.add(bench(me, WorkbenchTier.ARQUITECTO));
        when(player.hasPermission("rpgrollstructures.build")).thenReturn(false);
        World nether = mock(World.class);
        when(nether.getName()).thenReturn("nether");
        when(player.getWorld()).thenReturn(nether);
        assertEquals(List.of("catalog.locked-permission", "preview.world-not-allowed"), api.missing(player, "casa"));
        assertEquals(List.of("catalog.unknown"), api.missing(player, "nada"));
    }

    @Test void catalogAndCategories() {
        assertEquals(List.of("casa", "torre"), api.structures().stream().map(StructureDefinition::id).toList());
        assertTrue(api.structure("torre").isPresent());
        assertEquals("casas", api.categories().getFirst());
        assertEquals("1.0.0", StructuresApi.VERSION);
    }
}
