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
            (a, b) -> moved.add(List.of(a, b)), (a, b) -> false);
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
        pusher.push(crusher);
        assertEquals(0, made());
        assertEquals(2, fed());
        assertEquals(List.of(List.of(crusher, furnace)), moved);
        assertTrue(crusher.dirty && furnace.dirty);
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
}
