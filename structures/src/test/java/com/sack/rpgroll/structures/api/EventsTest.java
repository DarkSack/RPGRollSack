package com.sack.rpgroll.structures.api;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.Rotation;
import com.sack.rpgroll.common.structure.SourceBlock;
import com.sack.rpgroll.structures.api.event.StructureBuildCompleteEvent;
import com.sack.rpgroll.structures.api.event.StructureBuildProgressEvent;
import com.sack.rpgroll.structures.api.event.StructureBuildStartEvent;
import com.sack.rpgroll.structures.api.event.StructureMaterialsDepositEvent;
import com.sack.rpgroll.structures.build.BlockWriter;
import com.sack.rpgroll.structures.build.ConstructionEngine;
import com.sack.rpgroll.structures.catalog.BuildOrder;
import com.sack.rpgroll.structures.catalog.MaterialSpec;
import com.sack.rpgroll.structures.catalog.PlacementRules;
import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.catalog.StructureRegistry;
import com.sack.rpgroll.structures.config.PerformanceSettings;
import com.sack.rpgroll.structures.config.StructuresSettings;
import com.sack.rpgroll.structures.config.WorkbenchSettings;
import com.sack.rpgroll.structures.deposit.DepositResult;
import com.sack.rpgroll.structures.deposit.DepositService;
import com.sack.rpgroll.structures.deposit.ReturnService;
import com.sack.rpgroll.structures.integration.BedrockCheck;
import com.sack.rpgroll.structures.material.MaterialRegistry;
import com.sack.rpgroll.structures.preview.PreviewService;
import com.sack.rpgroll.structures.project.Project;
import com.sack.rpgroll.structures.project.ProjectService;
import com.sack.rpgroll.structures.project.ProjectState;
import com.sack.rpgroll.structures.protect.AreaGuard;
import com.sack.rpgroll.structures.storage.Database;
import com.sack.rpgroll.structures.storage.Dialect;
import com.sack.rpgroll.structures.storage.MaterialRow;
import com.sack.rpgroll.structures.storage.Movement;
import com.sack.rpgroll.structures.storage.ProjectRecord;
import com.sack.rpgroll.structures.storage.ProjectRepository;
import com.sack.rpgroll.structures.storage.WorkbenchRepository;
import com.sack.rpgroll.structures.workbench.ProjectsView;
import com.sack.rpgroll.structures.workbench.SerialSigner;
import com.sack.rpgroll.structures.workbench.UpgradeRules;
import com.sack.rpgroll.structures.workbench.WorkbenchDisplay;
import com.sack.rpgroll.structures.workbench.WorkbenchItems;
import com.sack.rpgroll.structures.workbench.WorkbenchService;
import com.sack.rpgroll.structures.workbench.WorkbenchStamp;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Cada evento cancelable, cancelado por un sink falso, no deja nada cambiado; los otros se cuentan. */
class EventsTest {

    static final String KEY = "minecraft:stone";
    static final Logger LOG = Logger.getAnonymousLogger();

    @TempDir Path dir;
    Database db;
    final List<Event> fired = new ArrayList<>();
    /** Cancela todo lo cancelable y apunta lo que pasa por él. */
    final EventSink cancelAll = e -> {
        fired.add(e);
        if (e instanceof Cancellable c) {
            c.setCancelled(true);
            return false;
        }
        return true;
    };
    final EventSink count = e -> {
        fired.add(e);
        return true;
    };

    @BeforeEach void setUp() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", LOG);
    }

    @AfterEach void tearDown() {
        db.close();
    }

    long countOf(Class<? extends Event> type) {
        return fired.stream().filter(type::isInstance).count();
    }

    static Project project(ProjectState state, int required, int deposited, UUID owner) {
        Map<String, MaterialRow> rows = new LinkedHashMap<>();
        rows.put(KEY, new MaterialRow(required, deposited, 0));
        return new Project(new ProjectRecord(UUID.randomUUID(), UUID.randomUUID(), "casa", owner, state, "world", 0,
                0, 0, Rotation.NONE, 0, 0, 0, 100, null, 0, 0), rows);
    }

    static Player player() {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.hasPermission(anyString())).thenReturn(true);
        when(p.isOnline()).thenReturn(true);
        return p;
    }

    // ---- depósito ----

    @Test void cancelledDepositTakesNothingAndWritesNothing() {
        Player p = player();
        PlayerInventory inv = mock(PlayerInventory.class);
        when(p.getInventory()).thenReturn(inv);
        ItemStack stone = mock(ItemStack.class);
        when(stone.getAmount()).thenReturn(64);
        when(stone.isEmpty()).thenReturn(false);
        ItemStack[] slots = {stone};
        when(inv.getStorageContents()).thenReturn(slots);
        MaterialRegistry materials = new MaterialRegistry();
        materials.register(new MaterialProvider() {
            public String type() { return "minecraft"; }
            public boolean knows(String id) { return true; }
            public boolean matches(String id, ItemStack s) { return s == stone && id.equals("stone"); }
            public Optional<ItemStack> sample(String id) { return Optional.empty(); }
        });
        StructureRegistry structures = mock(StructureRegistry.class);
        StructureDefinition def = mock(StructureDefinition.class);
        when(def.materials()).thenReturn(List.of(new MaterialSpec(List.of(KEY), 10, false)));
        when(structures.get("casa")).thenReturn(Optional.of(def));
        ProjectRepository repo = mock(ProjectRepository.class);
        DepositService service = new DepositService(repo, structures, materials, mock(ReturnService.class),
                id -> p, Runnable::run, LOG, cancelAll);
        Project project = project(ProjectState.WAITING_MATERIALS, 10, 0, p.getUniqueId());

        assertEquals(DepositResult.CANCELLED, service.deposit(p, project, null, Integer.MAX_VALUE).join());

        assertSame(stone, slots[0]);
        verify(inv, never()).setItem(anyInt(), any());
        verify(stone, never()).setAmount(anyInt());
        verify(repo, never()).applyMovement(any());
        assertEquals(0, project.materials().get(KEY).deposited());
        assertFalse(project.busy());
        StructureMaterialsDepositEvent e = (StructureMaterialsDepositEvent) fired.getFirst();
        assertEquals(Map.of(KEY, 10), e.getAmounts());
    }

    // ---- cancelar obra ----

    @Test void cancelledCancelKeepsTheProjectAndReturnsNothing() {
        Player p = player();
        ProjectRepository repo = mock(ProjectRepository.class);
        List<Project> finished = new ArrayList<>();
        ReturnService returns = new ReturnService(repo, new MaterialRegistry(), finished::add, id -> p, Runnable::run,
                (who, key) -> {}, null, LOG, cancelAll);
        Project project = project(ProjectState.READY, 10, 10, p.getUniqueId());

        assertFalse(returns.cancel(p, project, 50).join());

        assertEquals(ProjectState.READY, project.state());
        assertEquals(10, project.materials().get(KEY).deposited());
        assertTrue(finished.isEmpty());
        assertFalse(project.busy());
        verify(repo, never()).cancel(any(), any());
        verify(p, never()).getInventory();
        assertEquals(1, fired.size());
    }

    // ---- vista previa ----

    @Test void cancelledPreviewOpensNoSession() {
        Player p = player();
        PreviewService preview = new PreviewService(null, null, mock(ProjectRepository.class), AreaGuard.allowAll(),
                id -> Optional.empty(), BedrockCheck.none(), LOG, cancelAll);

        assertFalse(preview.start(p, UUID.randomUUID(), mock(StructureDefinition.class)));

        assertTrue(preview.session(p).isEmpty());
        assertEquals(1, fired.size());
    }

    // ---- motor ----

    static final class AirWriter implements BlockWriter {
        int writes;

        @Override public boolean chunkLoaded(String world, int x, int z) { return true; }
        @Override public BlockInfo read(String world, int x, int y, int z) {
            return new BlockInfo(Material.AIR, false, null);
        }
        @Override public boolean keepsState(String world, int x, int y, int z) { return false; }
        @Override public void write(String world, int x, int y, int z, SourceBlock b) { writes++; }
    }

    final Map<String, StructureDefinition> defs = new HashMap<>();
    final AirWriter writer = new AirWriter();

    StructureDefinition def(int blocks, int perCycle) {
        BlockData stone = mock(BlockData.class);
        when(stone.getMaterial()).thenReturn(Material.STONE);
        when(stone.clone()).thenReturn(stone);
        List<SourceBlock> list = IntStream.range(0, blocks).mapToObj(i -> new SourceBlock(i, 0, 0, stone, null))
                .toList();
        BlockSource src = new BlockSource() {
            public int width() { return blocks; }
            public int height() { return 1; }
            public int length() { return 1; }
            public List<SourceBlock> blocks() { return list; }
        };
        StructureDefinition d = new StructureDefinition("casa", Map.of(), "casas", null, null, null, src,
                List.of(new MaterialSpec(List.of(KEY), blocks, false)), 0, false, BuildOrder.BOTTOM_UP, List.of(),
                perCycle, 1, new PlacementRules(false, false, List.of(), List.of(), Set.of()),
                "rpgrollstructures.build.casa");
        defs.put("casa", d);
        return d;
    }

    /** Obra READY con todo depositado, en una base de datos de verdad. */
    Project ready(ProjectService service, ProjectRepository repo, StructureDefinition d) {
        World w = mock(World.class);
        when(w.getName()).thenReturn("world");
        UUID owner = UUID.randomUUID();
        Project p = service.create(UUID.randomUUID(), d, owner, new Location(w, 100, 64, 200), Rotation.NONE).join();
        int amount = d.materials().getFirst().amount();
        assertTrue(repo.applyMovement(new Movement(UUID.randomUUID(), p.id(), owner, Movement.Kind.DEPOSIT, KEY,
                amount)).join());
        p.setMaterials(Map.of(KEY, new MaterialRow(amount, amount, 0)));
        p.setState(ProjectState.READY);
        assertTrue(repo.saveProgress(p.id(), ProjectState.READY, 0, 0, 0, null).join());
        return p;
    }

    ConstructionEngine engine(ProjectService service, ProjectRepository repo, EventSink sink) {
        return new ConstructionEngine(service, repo, id -> Optional.ofNullable(defs.get(id)),
                () -> new PerformanceSettings(256, 10, 5, 2, 4096, 64, 300, 100, 60), writer, Runnable::run,
                (p, b) -> {}, p -> {}, () -> 0L, Runnable::run, id -> true, AreaGuard.allowAll(),
                (d, owner, w, box) -> Optional.empty(), LOG, sink);
    }

    @Test void cancelledStartLeavesTheProjectReadyAndCancelledResumeLeavesItPaused() {
        ProjectRepository repo = new ProjectRepository(db, Dialect.SQLITE);
        ProjectService service = new ProjectService(repo, Runnable::run, LOG);
        Project p = ready(service, repo, def(6, 2));
        Player starter = player();

        ConstructionEngine e = engine(service, repo, cancelAll);
        assertEquals(ConstructionEngine.StartResult.CANCELLED, e.start(starter, p));
        assertEquals(ProjectState.READY, p.state());
        assertSame(starter, ((StructureBuildStartEvent) fired.getFirst()).getPlayer());

        p.setState(ProjectState.PAUSED);
        assertEquals(ConstructionEngine.StartResult.CANCELLED, e.resume(p));
        assertEquals(ProjectState.PAUSED, p.state());
        assertNull(((StructureBuildStartEvent) fired.getLast()).getPlayer(), "al reanudar no hay jugador");
        e.tick();
        assertEquals(0, writer.writes);
    }

    @Test void progressOncePerCycleAndCompleteOnce() {
        ProjectRepository repo = new ProjectRepository(db, Dialect.SQLITE);
        ProjectService service = new ProjectService(repo, Runnable::run, LOG);
        StructureDefinition d = def(6, 2);
        Project p = ready(service, repo, d);
        ConstructionEngine e = engine(service, repo, count);

        assertEquals(ConstructionEngine.StartResult.STARTED, e.start(player(), p));
        for (int i = 0; i < 6; i++) {
            e.tick();
            db.submit(c -> null).join();
        }

        assertEquals(ProjectState.COMPLETED, p.state());
        assertEquals(1, countOf(StructureBuildStartEvent.class));
        assertEquals(3, countOf(StructureBuildProgressEvent.class), "6 bloques de 2 en 2");
        assertEquals(1, countOf(StructureBuildCompleteEvent.class));
        StructureBuildProgressEvent last = (StructureBuildProgressEvent) fired.stream()
                .filter(StructureBuildProgressEvent.class::isInstance).reduce((a, b) -> b).orElseThrow();
        assertEquals(6, last.getPlaced());
        assertEquals(6, last.getTotal());
        StructureBuildCompleteEvent done = (StructureBuildCompleteEvent) fired.getLast();
        assertSame(d, done.getBuilt().def());
        assertEquals(p.id(), done.getBuilt().record().project());
    }

    // ---- mejora de mesa ----

    @Test void cancelledUpgradeKeepsTheTierAndChargesNothing() throws Exception {
        WorkbenchRepository repo = new WorkbenchRepository(db, Dialect.SQLITE);
        SerialSigner signer = new SerialSigner(new byte[32]);
        WorkbenchItems items = mock(WorkbenchItems.class);
        Map<ItemStack, WorkbenchStamp> stamps = new HashMap<>();
        when(items.read(any())).thenAnswer(i -> Optional.ofNullable(stamps.get(i.<ItemStack>getArgument(0))));
        when(items.isGenuine(any(), any())).thenReturn(true);
        WorkbenchDisplay display = mock(WorkbenchDisplay.class);
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                tiers:
                  arquitecto:
                    upgrade-cost:
                      - {item: "minecraft:oak_planks", amount: 2}
                """);
        WorkbenchSettings ws = WorkbenchSettings.from(y, s -> {}, m -> true);
        WorkbenchService service = new WorkbenchService(repo, items, signer, mock(LangManager.class), () -> ws,
                () -> new StructuresSettings("es", "", StructuresSettings.BreakPolicy.BLOCK), ProjectsView.none(),
                display, name -> true, Runnable::run, LOG, cancelAll);

        Player p = player();
        PlayerInventory inv = mock(PlayerInventory.class);
        when(p.getInventory()).thenReturn(inv);
        ItemStack planks = mock(ItemStack.class);
        when(planks.getType()).thenReturn(Material.OAK_PLANKS);
        when(planks.getAmount()).thenReturn(64);
        when(inv.getContents()).thenReturn(new ItemStack[] {planks});
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getX()).thenReturn(10);
        when(block.getY()).thenReturn(64);
        when(block.getZ()).thenReturn(10);
        UUID id = UUID.randomUUID();
        WorkbenchStamp stamp = new WorkbenchStamp(id, WorkbenchTier.INGENIERO, 5,
                signer.sign(id, WorkbenchTier.INGENIERO, 5));
        ItemStack item = mock(ItemStack.class);
        stamps.put(item, stamp);
        assertEquals(WorkbenchService.PlaceResult.OK, service.place(p, item, block).join());

        assertInstanceOf(UpgradeRules.Cancelled.class, service.upgrade(p, id, WorkbenchTier.INGENIERO).join());

        assertEquals(WorkbenchTier.INGENIERO, repo.find(id).join().orElseThrow().tier());
        assertEquals(WorkbenchTier.INGENIERO, service.byId(id).orElseThrow().tier());
        verify(planks, never()).setAmount(anyInt());
        verify(inv, never()).setItem(anyInt(), any());
        verify(display, never()).refresh(any());
        assertEquals(1, fired.size());
        // Sin candado colgado: la segunda vuelve a llegar al evento en vez de ignorarse como «en curso».
        fired.clear();
        assertInstanceOf(UpgradeRules.Cancelled.class, service.upgrade(p, id, WorkbenchTier.INGENIERO).join());
        assertEquals(1, fired.size());
    }
}
