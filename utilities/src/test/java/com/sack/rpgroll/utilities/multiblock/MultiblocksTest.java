package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Device.Standing;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.fluid.FluidsConfig;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.multiblock.Multiblocks.Need;
import com.sack.rpgroll.utilities.world.Front;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiblocksTest {
    private static final List<String> FULL = List.of("###", "###", "###");
    private static final Pattern CUBE = Pattern.parse(List.of(List.of("#C#", "###", "###"), FULL, FULL), Map.of('#', "frame"));
    private static final BlockPos C = new BlockPos("w", 5, 64, 5); // el cuerpo, de z 5 a 7: todo en el chunk 0 0

    private final FakeStacks stacks = new FakeStacks();
    private final ChunkIndex index = new ChunkIndex();
    private final Deque<Runnable> queue = new ArrayDeque<>();
    private final List<String> log = new ArrayList<>();
    private final Set<UUID> strangers = new HashSet<>();
    private final Set<BlockPos> blocked = new HashSet<>();
    private final UUID owner = UUID.randomUUID();
    private final List<Device> drawn = new ArrayList<>();
    private boolean hides = true;
    private final MachineType big = big(CUBE);
    private final FrameType frame = frame("frame");
    private final Multiblocks all = new Multiblocks(index, queue::add,
            (a, b) -> a.owner.equals(b.owner) || !strangers.contains(a.owner) && !strangers.contains(b.owner),
            p -> !blocked.contains(p), new Multiblocks.Effects() {
                @Override public void formed(Device c, Set<BlockPos> pieces, boolean now) { log.add((now ? "montada " : "cargada ") + pieces.size()); }
                @Override public void broken(Device c, Set<BlockPos> pieces) { log.add("rota " + pieces.size()); }
                @Override public void waiting(Device c) { log.add("espera"); }
                @Override public void redraw(Device d) { drawn.add(d); }
                @Override public boolean hides(Device c) { return hides; }
            });

    static MachineType big(Pattern p) {
        return new MachineType(new MachineSpec("big", 3, 6, false), EnergyConfig.DEFAULTS, () -> null, () -> null, d -> { },
                () -> BlockLook.of("big"), () -> FluidsConfig.NONE, Random::new, false, new Body(p, 16, true));
    }

    static FrameType frame(String id) {
        return new FrameType(TestBlocks.def(id, "{type: frame, tier: 3}"), () -> BlockLook.of(id));
    }

    @BeforeEach void theChunksAreLoaded() {
        ready(0, 0);
    }

    private void ready(int x, int z) {
        all.ready(new ChunkKey("w", x, z));
    }

    private void run() {
        while (!queue.isEmpty()) queue.poll().run();
    }

    private Device device(DeviceType type, BlockPos p, UUID who) {
        return new Device(UUID.randomUUID(), type, p, who, "TRUSTED", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(type.inventorySize(), stacks));
    }

    private Device add(Device d) {
        index.put(d);
        all.arrived(d);
        return d;
    }

    private Device controller(BlockPos p, int front) {
        Device d = device(big, p, owner);
        Front.set(d, front);
        return add(d);
    }

    private void pieces(Device c) {
        cells(c).forEach(p -> { if (index.at(p).isEmpty()) add(device(frame, p, owner)); });
    }

    private Set<BlockPos> cells(Device c) {
        return CUBE.at(c.pos, Front.face(c)).keySet();
    }

    /** Como DeviceService: la rotura avisa antes de quitarla del índice. */
    private void smash(Device d) {
        d.busy = true;
        all.left(d);
        run();
        index.remove(d.id);
        run();
    }

    private void unload(int x, int z) {
        ChunkKey k = new ChunkKey("w", x, z);
        all.gone(k);
        for (Device d : index.in(k)) {
            index.remove(d.id);
            all.left(d);
        }
        run();
    }

    @Test void itFormsWhateverTheOrder() {
        for (int seed = 0; seed < 4; seed++) {
            Device c = device(big, C, owner);
            Front.set(c, seed);
            List<Device> order = new ArrayList<>(cells(c).stream().map(p -> device(frame, p, owner)).toList());
            Collections.shuffle(order, new Random(seed));
            order.add(seed == 0 ? order.size() : seed * 5, c); // en la primera, el controlador es lo último
            Device last = order.removeLast();
            order.forEach(this::add);
            run();
            assertEquals(List.of(), log, "aún falta una");
            add(last);
            run();
            assertEquals(List.of("montada 26"), log);
            assertEquals(Standing.WHOLE, c.standing);
            for (BlockPos p : cells(c)) {
                assertSame(c, index.whole(p).orElseThrow());
                assertEquals("5,64,5", index.at(p).orElseThrow().data("of"));
            }
            assertEquals(9, index.outside(c, 4).size());
            assertNotNull(c.data("whole"));
            List.copyOf(index.all()).forEach(d -> { index.remove(d.id); all.left(d); });
            run();
            log.clear();
        }
    }

    @Test void losingAnyPieceTakesItApartAndPuttingItBackFormsItAgain() {
        Device c = controller(C, 0);
        pieces(c);
        run();
        for (BlockPos p : cells(c)) {
            log.clear();
            smash(index.at(p).orElseThrow());
            assertEquals(List.of("rota 26"), log);
            assertEquals(Standing.INCOMPLETE, c.standing);
            assertNull(c.data("whole"));
            assertEquals(Map.of(p, Need.MISSING), all.missing(c));
            assertEquals(Map.of("frame", 1), all.missingPieces(c));
            assertTrue(cells(c).stream().flatMap(q -> index.at(q).stream()).allMatch(d -> d.data("of") == null));
            assertTrue(cells(c).stream().flatMap(q -> index.whole(q).stream()).noneMatch(d -> d == c));
            add(device(frame, p, owner));
            run();
            assertEquals(List.of("rota 26", "montada 26"), log);
        }
    }

    /** La base rechazó la rotura: la pieza nunca salió del índice y vuelve a avisar. */
    @Test void aFailedBreakFormsItAgain() {
        Device c = controller(C, 0);
        pieces(c);
        run();
        Device piece = index.at(cells(c).iterator().next()).orElseThrow();
        piece.busy = true;
        all.left(piece);
        run();
        assertEquals(Standing.INCOMPLETE, c.standing);
        piece.busy = false;
        all.arrived(piece);
        run();
        assertEquals(Standing.WHOLE, c.standing);
    }

    @Test void breakingTheControllerLeavesThePieces() {
        Device c = controller(C, 0);
        pieces(c);
        run();
        log.clear();
        c.busy = true;
        all.left(c);
        assertNull(c.data("whole")); // el ítem ligado se guarda justo después: no puede recordar que estaba montada
        run();
        index.remove(c.id);
        assertEquals(List.of("rota 26"), log);
        assertTrue(index.all().stream().allMatch(d -> d.data("of") == null));
        controller(C, 0);
        run();
        assertEquals(List.of("rota 26", "montada 26"), log);
    }

    @Test void onlyTheRightPieceOfSomeoneTrustedCounts() {
        Device c = controller(C, 0);
        pieces(c);
        BlockPos p = new BlockPos("w", 6, 65, 6);
        index.remove(index.at(p).orElseThrow().id);
        Device other = add(device(frame("other"), p, owner));
        run();
        assertEquals(Map.of(p, Need.BLOCKED), all.missing(c));
        index.remove(other.id);
        UUID stranger = UUID.randomUUID();
        strangers.add(stranger);
        add(device(frame, p, stranger));
        run();
        assertEquals(Map.of(p, Need.FOREIGN), all.missing(c));
        assertEquals(List.of(), log);
        strangers.clear(); // ahora confían: nadie avisa, lo ve el repaso
        all.sweep();
        run();
        assertEquals(List.of("montada 26"), log);
        strangers.add(stranger);
        all.sweep();
        run();
        assertEquals(List.of("montada 26", "rota 26"), log);
    }

    @Test void anUnconfirmedPieceOrAStrangeBlockDoesNotCount() {
        Device c = controller(C, 0);
        pieces(c);
        BlockPos p = new BlockPos("w", 5, 65, 5);
        Device piece = index.at(p).orElseThrow();
        piece.state = DeviceState.PENDING;
        run();
        assertEquals(Map.of(p, Need.MISSING), all.missing(c));
        index.remove(piece.id);
        blocked.add(p);
        assertEquals(Map.of(p, Need.BLOCKED), all.missing(c));
    }

    @Test void aPieceBelongsToOneMachineOnly() {
        Device a = controller(C, 0); // z 5 a 7
        pieces(a);
        run();
        Device b = controller(new BlockPos("w", 7, 64, 5), 0); // comparte la columna x = 6
        pieces(b);
        run();
        assertEquals(Standing.WHOLE, a.standing);
        assertEquals(Standing.INCOMPLETE, b.standing);
        assertEquals(9, all.missing(b).size());
        assertEquals(Set.of(Need.FOREIGN), new HashSet<>(all.missing(b).values()));
        smash(a); // la columna queda libre
        assertEquals(Map.of(), all.missing(b));
        assertEquals(Standing.WHOLE, b.standing);
    }

    @Test void thePiecesOfABrokenOneServeAnother() {
        Device a = controller(C, 0);
        pieces(a);
        run();
        Device b = controller(new BlockPos("w", 5, 64, 8), 1); // espalda con espalda: comparten z 6 y 7
        add(device(frame, new BlockPos("w", 4, 64, 8), owner));
        pieces(b);
        run();
        assertEquals(Standing.INCOMPLETE, b.standing);
        smash(a);
        assertEquals(Standing.WHOLE, b.standing); // la suya va de z 6 a 8
    }

    // ---- chunks ----

    /** En la esquina de cuatro chunks: x 15 a 17, z 15 a 17. */
    private Device corner() {
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) ready(x, z);
        Device c = controller(new BlockPos("w", 16, 64, 15), 0);
        pieces(c);
        run();
        return c;
    }

    @Test void anUnloadedChunkStopsItWithoutTakingItApart() {
        Device c = corner();
        assertEquals(List.of("montada 26"), log);
        List<Device> away = List.copyOf(index.in(new ChunkKey("w", 0, 1)));
        unload(0, 1);
        assertEquals(Standing.WAITING, c.standing);
        assertNotNull(c.data("whole"));
        assertEquals(List.of("montada 26", "espera"), log);
        assertEquals("16,64,15", index.at(new BlockPos("w", 17, 65, 16)).orElseThrow().data("of"));
        away.forEach(this::add); // van llegando: hasta que el chunk esté listo no falta nada
        run();
        assertEquals(Standing.WAITING, c.standing);
        ready(0, 1);
        run();
        assertEquals(List.of("montada 26", "espera", "cargada 26"), log);
    }

    @Test void loadingInAnyOrderFormsItOnce() {
        Device c = corner();
        Map<ChunkKey, List<Device>> saved = new HashMap<>();
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) saved.put(new ChunkKey("w", x, z), List.copyOf(index.in(new ChunkKey("w", x, z))));
        for (int seed = 0; seed < 6; seed++) {
            saved.keySet().forEach(k -> unload(k.cx(), k.cz()));
            log.clear();
            List<ChunkKey> order = new ArrayList<>(saved.keySet());
            Collections.shuffle(order, new Random(seed));
            for (ChunkKey k : order) {
                saved.get(k).forEach(this::add);
                all.ready(k);
                run();
            }
            assertEquals(List.of("cargada 26"), log.stream().filter(s -> !s.equals("espera")).toList(), "orden " + seed);
            assertEquals(Standing.WHOLE, c.standing);
        }
    }

    @Test void whatVanishedWhileUnloadedShowsUpOnLoad() {
        Device c = controller(C, 0);
        pieces(c);
        run();
        List<Device> saved = new ArrayList<>(index.in(C.chunk()));
        unload(0, 0);
        log.clear();
        Device gone = saved.stream().filter(d -> d != c).findFirst().orElseThrow(); // la quitó WorldEdit
        saved.remove(gone);
        saved.forEach(this::add);
        ready(0, 0);
        run();
        assertEquals(List.of("rota 26"), log);
        assertEquals(Standing.INCOMPLETE, c.standing);
        assertNull(c.data("whole"));
    }

    /** El controlador desapareció con su chunk descargado: sus piezas vuelven a verse. */
    @Test void piecesWithoutTheirControllerShowAgain() {
        Device c = controller(C, 0);
        pieces(c);
        run();
        List<Device> saved = new ArrayList<>(index.in(C.chunk()));
        saved.remove(c);
        unload(0, 0);
        drawn.clear();
        saved.forEach(this::add);
        run();
        assertEquals(List.of(), drawn); // el chunk aún no está listo
        ready(0, 0);
        run();
        assertEquals(Set.copyOf(saved), Set.copyOf(drawn));
        assertTrue(saved.stream().allMatch(d -> d.data("of") == null));
    }

    /** Se redibuja lo que cambia y nada más: una carga normal no toca ningún modelo. */
    @Test void onlyWhatChangesIsDrawn() {
        Device c = corner();
        assertEquals(27, drawn.size());
        drawn.clear();
        List<Device> away = List.copyOf(index.in(new ChunkKey("w", 0, 1)));
        unload(0, 1);
        away.forEach(this::add);
        ready(0, 1);
        run();
        assertEquals(Standing.WHOLE, c.standing);
        assertEquals(List.of(), drawn);
        hides = false; // hide-pieces: false tras reiniciar
        unload(0, 1);
        away.forEach(this::add);
        ready(0, 1);
        run();
        assertEquals(26, drawn.size());
        assertTrue(cells(c).stream().allMatch(p -> index.at(p).orElseThrow().data("of") == null));
        drawn.clear();
        smash(index.at(new BlockPos("w", 16, 65, 15)).orElseThrow());
        assertEquals(List.of(c), drawn);
        assertEquals(Standing.INCOMPLETE, c.standing);
    }

    @Test void manyChangesAreOneCheck() {
        Device c = controller(C, 0);
        pieces(c);
        assertEquals(1, queue.size());
        run();
        assertEquals(Standing.WHOLE, c.standing);
    }

    @Test void theFrontFacesWhoPlacesIt() {
        assertEquals(0, Front.facing(0)); // mira al sur
        assertEquals(1, Front.facing(180));
        assertEquals(3, Front.facing(-90)); // mira al este
        assertEquals(2, Front.facing(90));
        assertTrue(Front.has(big));
        assertEquals(0, Front.looking(big, 0, 80)); // la inclinación no cuenta
    }
}
