package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceListener;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.MachineRecipes;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.recipe.UtilRecipe;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemPusherTest {
    private static final int EAST = 2;
    private static final int WEST = 3;
    private static final String DUST = "PAPER#dust_iron";

    private final FakeStacks stacks = new FakeStacks();
    private int reads; // cuántas veces se miró qué es un ítem
    private final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> {
                reads++;
                return Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6));
            },
            s -> stacks.kind(s).startsWith("PAPER#"), m -> stacks.of(m.name(), 1), stacks);
    private final MachineRecipes recipes = new MachineRecipes(List.of(
            new UtilRecipe("smelt", "furnace", 1, 0, List.of(new Part("dust_iron", 1)), new Part("IRON_INGOT", 1), 1600, 200)));
    private final ChunkIndex index = new ChunkIndex();
    private final TrustRepository trust = mock(TrustRepository.class);
    private final List<List<Device>> moved = new ArrayList<>();
    private final ItemPusher pusher = new ItemPusher(index,
            (a, b) -> DeviceListener.canAccess(a.owner, b.owner, b.access, trust, true)
                    && DeviceListener.canAccess(b.owner, a.owner, a.access, trust, true),
            (a, b) -> moved.add(List.of(a, b)), (a, b) -> 0);
    private final UUID owner = UUID.randomUUID();
    private final Device crusher = device(machine("crusher"), 0, owner);
    private final Device furnace = device(machine("furnace"), 1, owner);

    private MachineType machine(String id) {
        return new MachineType(new MachineSpec(id, 1, 1, false), EnergyConfig.DEFAULTS, () -> recipes, () -> items, d -> { });
    }

    private Device device(DeviceType type, int x, UUID owner) {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", x, 64, 0), owner, "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));
        index.put(d);
        return d;
    }

    private void made(String kind, int amount) {
        assertTrue(crusher.inventory.insertAll(List.of(stacks.of(kind, amount)), MachineType.OUTPUT, MachineType.UPGRADE, false));
        Faces.cycle(crusher, EAST);
        crusher.dirty = false;
    }

    private int made() { return crusher.inventory.get(MachineType.OUTPUT).getAmount(); }
    private int fed() { return furnace.inventory.get(MachineType.INPUT).getAmount(); }

    @Test void pushesIntoTheMachineNextDoor() {
        made(DUST, 2);
        assertEquals(2, pusher.push(crusher));
        assertEquals(0, made());
        assertEquals(2, fed());
        assertEquals(List.of(List.of(crusher, furnace)), moved);
        assertTrue(crusher.dirty && furnace.dirty);
    }

    /** Primero la vecina pegada, y el resto por la red; sin red, nada más. */
    @Test void whatTheNeighbourDoesNotTakeGoesThroughThePipe() {
        List<String> sent = new ArrayList<>();
        ItemPusher piped = new ItemPusher(index, (a, b) -> true, (a, b) -> { }, (a, b) -> 0, (from, face, s) -> {
            sent.add(face + " " + s.getAmount() + " " + stacks.kind(s));
            return Math.min(3, s.getAmount());
        });
        assertEquals(60, furnace.inventory.insert(stacks.of(DUST, 60), false));
        made(DUST, 10);
        assertEquals(7, piped.push(crusher, (face, slot) -> slot == MachineType.OUTPUT, 9));
        assertEquals(List.of(EAST + " 5 " + DUST), sent);
        assertEquals(64, fed());
        assertEquals(3, made());
        Faces.cycle(crusher, EAST);                       // cerrada: ni a la vecina ni a la red
        piped.push(crusher);
        assertEquals(1, sent.size());
    }

    /** Un extremo de tubería solo guarda su tarjeta: nadie se la mete. */
    @Test void nothingIsPushedIntoTheEndOfAPipe() {
        index.remove(furnace.id);
        Device end = device(new com.sack.rpgroll.utilities.pipe.EndType(TestBlocks.def("inserter", "{type: inserter, tier: 1}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("inserter"), (d, t) -> { }, s -> true), 1, owner);
        made(DUST, 2);
        pusher.push(crusher);
        assertEquals(2, made());
        assertEquals(0, end.inventory.get(0).getAmount());
    }

    @Test void onlyOutputFacesPush() {
        made(DUST, 2);
        Faces.cycle(crusher, EAST); // OFF
        pusher.push(crusher);
        Faces.cycle(crusher, EAST); // IN
        pusher.push(crusher);
        assertEquals(2, made());
        assertTrue(moved.isEmpty());
    }

    @Test void onlyTheOutputLeaves() {
        Faces.cycle(crusher, EAST);
        crusher.inventory.insertAll(List.of(stacks.of(DUST, 5)), MachineType.INPUT, 1, false);
        pusher.push(crusher);
        assertEquals(0, fed());
    }

    @Test void respectsTheOtherFace() {
        made(DUST, 2);
        Faces.cycle(furnace, WEST); // OUT
        pusher.push(crusher);
        Faces.cycle(furnace, WEST); // OFF
        pusher.push(crusher);
        assertEquals(2, made());
        assertEquals(0, fed());
        Faces.cycle(furnace, WEST); // IN
        pusher.push(crusher);
        assertEquals(2, fed());
    }

    @Test void movesOnlyWhatFits() {
        assertEquals(61, furnace.inventory.insert(stacks.of(DUST, 61), false));
        made(DUST, 10);
        pusher.push(crusher);
        assertEquals(7, made());
        assertEquals(64, fed());
        moved.clear();
        furnace.dirty = false;
        pusher.push(crusher); // ya no cabe nada
        assertEquals(7, made());
        assertTrue(moved.isEmpty());
        assertFalse(furnace.dirty);
    }

    /** Una cadena parada por llena es lo normal: casi no debe costar. */
    @Test void aFullNeighbourCostsLittle() {
        assertEquals(64, furnace.inventory.insert(stacks.of(DUST, 64), false));
        for (int i = 0; i < 5; i++) assertTrue(crusher.inventory.insertAll(List.of(stacks.of(DUST, 64)), 6, 12, false));
        made(DUST, 64);
        reads = 0;
        pusher.push(crusher);
        assertEquals(64, made());
        assertTrue(moved.isEmpty());
        assertTrue(reads <= 6 * MachineType.UPGRADES, "lecturas: " + reads); // solo las ranuras de mejora, vacías
    }

    @Test void strangersNeedMutualAccess() {
        UUID other = UUID.randomUUID();
        Device theirs = device(machine("furnace"), 1, other);
        made(DUST, 2);
        pusher.push(crusher);
        theirs.access = "PUBLIC"; // ahora sí en una dirección, pero no en la otra
        pusher.push(crusher);
        assertEquals(2, made());
        crusher.access = "TRUSTED";
        when(trust.isTrusted(owner, other)).thenReturn(true);
        pusher.push(crusher);
        assertEquals(0, made());
        assertEquals(2, theirs.inventory.get(0).getAmount());
    }

    @Test void neverPushesIntoPendingOrBusy() {
        made(DUST, 2);
        furnace.state = DeviceState.PENDING;
        pusher.push(crusher);
        furnace.state = DeviceState.OFF;
        furnace.busy = true;
        pusher.push(crusher);
        assertEquals(2, made());
        assertEquals(0, fed());
    }

    @Test void filterOfAnyDeviceApplies() {
        Device generator = device(TestBlocks.coal(), 1, owner);
        made(DUST, 2);
        pusher.push(crusher);
        assertEquals(2, made());
        crusher.inventory.extract(MachineType.OUTPUT, 2, false);
        crusher.inventory.insertAll(List.of(stacks.of(Material.COAL.name(), 3)), MachineType.OUTPUT, MachineType.UPGRADE, false);
        pusher.push(crusher);
        assertEquals(0, made());
        assertEquals(3, generator.inventory.get(0).getAmount());
    }

    @Test void aRuleChoosesSlotsAndFacesUpToAMaximum() {
        Faces.cycle(crusher, EAST);
        assertTrue(crusher.inventory.insertAll(List.of(stacks.of(DUST, 10)), 0, 1, false)); // una entrada
        assertEquals(0, pusher.push(crusher, (face, slot) -> face == WEST, 64));
        assertEquals(0, pusher.push(crusher, (face, slot) -> slot == 1, 64));
        assertEquals(4, pusher.push(crusher, (face, slot) -> face == EAST && slot == 0, 4));
        assertEquals(4, fed());
        assertEquals(6, crusher.inventory.get(0).getAmount());
        assertEquals(List.of(List.of(crusher, furnace)), moved);
        assertEquals(6, pusher.push(crusher, (face, slot) -> slot == 0, Integer.MAX_VALUE));
    }

    @Test void nothingNextDoorIsFine() {
        index.remove(furnace.id);
        made(DUST, 2);
        pusher.push(crusher);
        assertEquals(2, made());
    }

    @Test void hiddenOutputsAreNotPushed() {
        index.remove(crusher.id); // la pequeña ocupa su sitio, al oeste del horno
        Device small = device(new MachineType(new MachineSpec("small", 1, 1, 2, false), EnergyConfig.DEFAULTS, () -> recipes,
                () -> items, d -> { }), 0, owner);
        Faces.cycle(small, EAST);
        assertTrue(small.inventory.insertAll(List.of(stacks.of(DUST, 3)), 9, 10, false)); // escondida
        pusher.push(small);
        assertEquals(3, small.inventory.get(9).getAmount());
        assertEquals(0, fed());
        assertTrue(small.inventory.insertAll(List.of(stacks.of(DUST, 2)), 7, 8, false)); // visible
        pusher.push(small);
        assertEquals(2, fed());
        assertEquals(3, small.inventory.get(9).getAmount());
    }

    // ---- máquinas de varios bloques (4E) ----

    private static BlockPos p(int x, int z) {
        return new BlockPos("w", x, 64, z);
    }

    /** {@code who} ocupa también {@code pieces}; por el este y el oeste la tocan esas posiciones. */
    private void whole(Device who, java.util.Set<BlockPos> pieces, List<BlockPos> east, List<BlockPos> west) {
        who.standing = Device.Standing.WHOLE;
        index.claim(who, pieces, List.of(List.of(), List.of(), east, west, List.of(), List.of()));
    }

    @Test void aSmallOneFeedsTheBigOneThroughAnyPiece() {
        furnace.standing = Device.Standing.WAITING;
        index.remove(furnace.id);
        Device big = device(machine("furnace"), 5, owner);
        whole(big, java.util.Set.of(p(1, 0), p(1, 1)), List.of(), List.of(p(0, 0), p(0, 1)));
        made(DUST, 2);
        pusher.push(crusher);
        assertEquals(2, big.inventory.get(MachineType.INPUT).getAmount());
        for (Device.Standing s : List.of(Device.Standing.INCOMPLETE, Device.Standing.WAITING)) {
            assertTrue(crusher.inventory.insertAll(List.of(stacks.of(DUST, 2)), MachineType.OUTPUT, MachineType.UPGRADE, false));
            big.standing = s;
            pusher.push(crusher);
            assertEquals(2, big.inventory.get(MachineType.INPUT).getAmount(), s.name());
            crusher.inventory.extract(MachineType.OUTPUT, 64, false);
        }
    }

    @Test void theBigOneFeedsEachNeighbourOfThatSideOnce() {
        Device far = device(machine("furnace"), 2, owner);
        whole(crusher, java.util.Set.of(p(0, 1)), List.of(p(1, 0), p(1, 1), p(2, 0)), List.of());
        index.claim(furnace, java.util.Set.of(p(1, 1)), java.util.Collections.nCopies(6, List.of()));
        assertTrue(crusher.inventory.insertAll(List.of(stacks.of(DUST, 64), stacks.of(DUST, 6)), MachineType.OUTPUT, MachineType.UPGRADE, false));
        Faces.cycle(crusher, EAST);
        pusher.push(crusher);
        assertEquals(64, fed());
        assertEquals(6, far.inventory.get(MachineType.INPUT).getAmount());
        assertEquals(List.of(List.of(crusher, furnace), List.of(crusher, far)), moved);
    }

    /** Fase 6A. */
    @Test void aMachineFillsTheDrawerNextToItWithWhatItHolds() {
        var type = new com.sack.rpgroll.utilities.store.DrawerType(TestBlocks.def("cajon", "{type: drawer, tier: 1, bins: 1, capacity: 70}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("cajon"), stacks, null, d -> { });
        index.remove(furnace.id);
        Device drawer = device(type, 1, owner);
        made(DUST, 64);
        pusher.push(crusher);
        assertEquals(0, drawer.bins.amount(0));
        drawer.bins.add(0, stacks.of(DUST, 1), 10, false);
        pusher.push(crusher);
        assertEquals(70, drawer.bins.amount(0));
        assertEquals(4, made());
        assertEquals(List.of(List.of(crusher, drawer)), moved);
    }

    /** Fase 6C. */
    @Test void withAnOrdersTurnNothingComesFromNextDoor() {
        for (Turn.Phase phase : Turn.Phase.values()) {
            made(DUST, 2);
            Turn.set(furnace, new Turn.Held(owner, owner, phase, "", 0, 0, 0));
            pusher.push(crusher);
            assertEquals(2, made(), phase.name());
            Turn.set(furnace, null);
            pusher.push(crusher);
            assertEquals(2, fed());
            furnace.inventory.extract(MachineType.INPUT, 64, false);
            Faces.cycle(crusher, EAST);
            Faces.cycle(crusher, EAST);
        }
    }

    @Test void whatItMakesForAnOrderStaysInsideAndItsOwnGoesOut() {
        made(DUST, 2);
        Turn.set(crusher, new Turn.Held(owner, owner, Turn.Phase.HELD, "", 0, 0, 0));
        pusher.push(crusher);
        assertEquals(2, made());
        Turn.set(crusher, new Turn.Held(owner, owner, Turn.Phase.ASKED, "", 0, 0, 0));
        pusher.push(crusher);
        assertEquals(0, made());
    }
}
