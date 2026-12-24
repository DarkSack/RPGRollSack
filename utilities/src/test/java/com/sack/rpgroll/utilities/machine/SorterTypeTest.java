package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.MachineSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceListener;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Con vecinos de verdad: tres dispositivos que admiten cualquier cosa, al este, al oeste y al norte. */
class SorterTypeTest {
    private static final int NORTH = 0;
    private static final int EAST = 2;
    private static final int WEST = 3;

    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.of(stacks.of("PAPER#" + id, 1)),
            s -> Optional.of(stacks.kind(s)).filter(k -> k.startsWith("PAPER#")).map(k -> k.substring(6)),
            s -> stacks.kind(s).startsWith("PAPER#"), m -> stacks.of(m.name(), 1), stacks);
    private final ChunkIndex index = new ChunkIndex();
    private final TrustRepository trust = mock(TrustRepository.class);
    private final ItemPusher pusher = new ItemPusher(index,
            (a, b) -> DeviceListener.canAccess(a.owner, b.owner, b.access, trust, true)
                    && DeviceListener.canAccess(b.owner, a.owner, a.access, trust, true), (a, b) -> { }, (a, b) -> false);
    private final UUID owner = UUID.randomUUID();
    private SorterType type;
    private Device sorter;
    private final Device east = box(1, 0, 3, owner);
    private final Device west = box(-1, 0, 3, owner);
    private final Device north = box(0, -1, 3, owner);

    SorterTypeTest() {
        stacks.max = k -> k.startsWith("PAPER#upgrade_") || k.contains("SWORD") ? 1 : 64;
        sorter(16);
        for (int f : new int[] {NORTH, EAST, WEST}) Faces.cycle(sorter, f);
    }

    private void sorter(int rate) {
        BlockDef def = TestBlocks.def("auto_sorter", "{type: sorter, tier: 2, slots: {inputs: 6}, energy: 10, rate: " + rate + "}");
        type = new SorterType(def, EnergyConfig.DEFAULTS, () -> items, stacks, pusher, () -> BlockLook.of("auto_sorter"));
        sorter = device(type, 0, 0, owner);
        EnergySpec.setStored(sorter, 10_000);
    }

    private Device box(int x, int z, int slots, UUID owner) {
        return device(new DeviceType() {
            @Override public String id() { return "box"; }
            @Override public int tier() { return 1; }
            @Override public int inventorySize() { return slots; }
        }, x, z, owner);
    }

    private Device device(DeviceType t, int x, int z, UUID owner) {
        Device d = new Device(UUID.randomUUID(), t, new BlockPos("w", x, 64, z), owner, "PRIVATE", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(t.inventorySize(), stacks));
        index.put(d);
        return d;
    }

    private void put(String kind, int amount) { assertEquals(amount, sorter.inventory.insert(stacks.of(kind, amount), false)); }

    private void mark(int face, int i, String kind) { assertTrue(type.mark(sorter, face, i, stacks.of(kind, 1))); }

    private static final int MANY = 40;

    private void run() { for (int i = 0; i < MANY; i++) type.tick(sorter, 10); }

    private int count(Device d, String kind) {
        int n = 0;
        for (int i = 0; i < d.inventory.size(); i++) {
            ItemStack s = d.inventory.get(i);
            if (s.getAmount() > 0 && stacks.kind(s).equals(kind)) n += s.getAmount();
        }
        return n;
    }

    @Test void eachItemGoesToItsFaceAndTheRestToTheOneWithoutMarks() {
        mark(EAST, 0, "STONE");
        mark(EAST, 7, "PAPER#dust_iron");
        mark(WEST, 3, "DIRT");
        put("STONE", 20);
        put("DIRT", 5);
        put("PAPER#dust_iron", 3);
        put("SAND", 4);
        run();
        assertEquals(List.of(20, 3, 0, 0), List.of(count(east, "STONE"), count(east, "PAPER#dust_iron"), count(east, "DIRT"), count(east, "SAND")));
        assertEquals(5, count(west, "DIRT"));
        assertEquals(4, count(north, "SAND"));
        assertEquals(DeviceState.NO_INPUT, sorter.state);
        assertEquals(10_000 - 32 * 10, EnergySpec.stored(sorter));
    }

    @Test void aFullFaceSendsTheRestToTheRest() {
        mark(EAST, 0, "STONE");
        for (int i = 0; i < 3; i++) east.inventory.insert(stacks.of("DIRT", 64), false);
        put("STONE", 10);
        run();
        assertEquals(10, count(north, "STONE") + count(west, "STONE"));
    }

    @Test void withoutARestItWaitsWithoutHoldingTheOthers() {
        mark(EAST, 0, "STONE");
        mark(WEST, 0, "DIRT");
        mark(NORTH, 0, "CLAY");
        put("SAND", 64);
        put("STONE", 5);
        run();
        assertEquals(5, count(east, "STONE"));
        assertEquals(64, count(sorter, "SAND"));
        assertEquals(DeviceState.OUTPUT_FULL, sorter.state);
        assertEquals(10_000 - 50, EnergySpec.stored(sorter));
    }

    @Test void aNamedSwordOnlyGoesWhereItWasMarked() {
        mark(EAST, 0, "IRON_SWORD");
        mark(WEST, 0, "IRON_SWORD#Excalibur");
        put("IRON_SWORD#Excalibur", 1);
        put("IRON_SWORD", 1);
        put("IRON_SWORD#Otra", 1);
        run();
        assertEquals(1, count(east, "IRON_SWORD"));
        assertEquals(1, count(west, "IRON_SWORD#Excalibur"));
        assertEquals(1, count(north, "IRON_SWORD#Otra"));
    }

    @Test void aMarkOnAClosedFaceDoesNothing() {
        Faces.cycle(sorter, EAST); // de salida a cerrada
        mark(EAST, 0, "STONE");
        put("STONE", 5);
        run();
        assertEquals(0, count(east, "STONE"));
        assertEquals(5, count(north, "STONE") + count(west, "STONE"));
    }

    @Test void nothingForAStranger() {
        for (Device d : List.of(east, west, north)) index.remove(d.id);
        Device other = box(1, 0, 3, UUID.randomUUID());
        put("STONE", 5);
        run();
        assertEquals(0, count(other, "STONE"));
        assertEquals(DeviceState.OUTPUT_FULL, sorter.state);
        assertEquals(10_000, EnergySpec.stored(sorter));
    }

    @Test void neverMoreThanItsRateNorItsEnergy() {
        mark(EAST, 0, "STONE");
        put("STONE", 64);
        put("SAND", 64);
        type.tick(sorter, 10);
        assertEquals(16, count(east, "STONE") + count(north, "SAND") + count(west, "SAND"));
        EnergySpec.setStored(sorter, 35);
        type.tick(sorter, 10);
        assertEquals(19, count(east, "STONE") + count(north, "SAND") + count(west, "SAND"));
        assertEquals(5, EnergySpec.stored(sorter));
        type.tick(sorter, 10);
        assertEquals(DeviceState.NO_ENERGY, sorter.state);
        assertEquals(19, count(east, "STONE") + count(north, "SAND") + count(west, "SAND"));
    }

    @Test void speedMovesMoreAndCostsMore() {
        sorter.inventory.insertAll(List.of(stacks.of("PAPER#" + Upgrades.SPEED, 1)), MachineType.UPGRADE, MachineType.UPGRADE + 1, false);
        put("SAND", 64);
        type.tick(sorter, 10);
        assertEquals(22, count(north, "SAND") + count(west, "SAND")); // 16 / 0,75, hacia arriba
        assertEquals(10_000 - 22 * 14, EnergySpec.stored(sorter));
        assertFalse(type.accepts(sorter, MachineType.UPGRADE, stacks.of("PAPER#" + Upgrades.PARALLEL, 1)));
        assertFalse(type.accepts(sorter, MachineType.OUTPUT, stacks.of("STONE", 1)));
    }

    @Test void marksTooBigAreRejected() {
        String big = "STONE#" + "x".repeat(12_000);
        mark(EAST, 0, big);
        assertTrue(type.mark(sorter, EAST, 1, stacks.of(big + "y", 1)) && !type.mark(sorter, EAST, 2, stacks.of(big + "z", 1))
                || !type.mark(sorter, EAST, 1, stacks.of(big + "y", 1)));
        assertTrue(sorter.data(SorterType.SORT).length() <= Samples.MAX_CHARS);
        assertTrue(type.mark(sorter, EAST, 0, stacks.air()));
        assertNull(SorterType.marks(sorter, EAST).getFirst());
    }

    /** Un clasificador puede alimentar a una máquina: sus entradas filtran como siempre. */
    @Test void feedsAMachine() {
        index.remove(east.id);
        MachineType crusher = new MachineType(new MachineSpec("crusher", 1, 1, false), EnergyConfig.DEFAULTS,
                () -> new com.sack.rpgroll.utilities.recipe.MachineRecipes(List.of(new com.sack.rpgroll.utilities.recipe.UtilRecipe("c",
                        "crusher", 1, 0, List.of(new com.sack.rpgroll.utilities.recipe.UtilRecipe.Part("RAW_IRON", 1)),
                        new com.sack.rpgroll.utilities.recipe.UtilRecipe.Part("dust_iron", 2), 100, 100))), () -> items, d -> { });
        Device machine = device(crusher, 1, 0, owner);
        mark(EAST, 0, "RAW_IRON");
        mark(EAST, 1, "STONE");
        put("RAW_IRON", 5);
        put("STONE", 5); // marcada ahí, pero la máquina no la quiere: al resto
        run();
        assertEquals(5, count(machine, "RAW_IRON"));
        assertEquals(5, count(north, "STONE") + count(west, "STONE"));
    }
}
