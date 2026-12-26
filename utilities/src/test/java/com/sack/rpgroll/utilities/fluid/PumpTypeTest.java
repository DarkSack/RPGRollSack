package com.sack.rpgroll.utilities.fluid;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.FluidRole;
import com.sack.rpgroll.utilities.api.TankSpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockFile;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.DeviceRow.FluidAmount;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.Material;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PumpTypeTest {
    static BlockDef def(String id, String text) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(e);
        }
        BlockFile.Result r = BlockFile.parse(id, y, t -> EnergyConfig.DEFAULTS.tier(t).capacity());
        assertNotNull(r.def(), r.reason());
        return r.def();
    }

    /** Un mundo de mentira: fuentes sueltas, zonas protegidas y chunks sin cargar. */
    private static final class FakeWorld implements PumpWorld {
        final Map<BlockPos, Material> sources = new HashMap<>();
        final Set<BlockPos> locked = new HashSet<>();
        final List<BlockPos> removed = new ArrayList<>();
        boolean online = true;
        boolean loaded = true;
        int reads;
        int asked;

        @Override public boolean loaded(BlockPos p) { return loaded || p.chunk().equals(POS.chunk()); }
        @Override public Material source(BlockPos p) {
            assertTrue(loaded(p), "se leyó un chunk sin cargar");
            reads++;
            return sources.get(p);
        }
        @Override public boolean online(UUID owner) { return online; }
        @Override public boolean canBreak(UUID owner, BlockPos p) {
            asked++;
            return online && !locked.contains(p);
        }
        @Override public void remove(BlockPos p) {
            assertNotNull(sources.remove(p));
            removed.add(p);
        }
    }

    private static final BlockPos POS = new BlockPos("w", 15, 64, 8); // al borde de su chunk
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false,
            m -> stacks.of(m.name(), 1), stacks);
    private final FakeWorld world = new FakeWorld();
    private final List<Object> pushed = new ArrayList<>();
    private final PumpType type = new PumpType(def("pump", "type: pump\ntier: 2\n"), EnergyConfig.DEFAULTS,
            () -> new BlockLook("a:off", "a:on", "menu"), () -> BucketsTest.FLUIDS, () -> items, pushed::add, world);
    private final Device pump = new Device(UUID.randomUUID(), type, POS, UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
            new HashMap<>(), new DeviceInventory(type.inventorySize(), stacks));

    PumpTypeTest() {
        EnergySpec.setStored(pump, 10_000);
    }

    private static BlockPos at(int x, int y, int z) {
        return new BlockPos("w", POS.x() + x, POS.y() + y, POS.z() + z);
    }

    private void ticks(int n) {
        for (int i = 0; i < n; i++) type.tick(pump, 10);
    }

    @Test void shape() {
        assertEquals(List.of(new TankSpec(FluidRole.OUTPUT, 8_000)), type.tanks());
        assertEquals(new EnergySpec(100_000, 500, 0, EnergyRole.CONSUMER, 0), type.energy());
        assertEquals("a:on", type.model(DeviceState.PROCESSING));
        assertNull(type.model(DeviceState.NO_INPUT));
        assertTrue(type.accepts(pump, 0, stacks.of("BUCKET", 1)));
        assertFalse(type.accepts(pump, 0, stacks.of("WATER_BUCKET", 1))); // solo da
    }

    @Test void takesNearestSourceAndCharges() {
        world.sources.put(at(0, -2, 0), Material.WATER);
        world.sources.put(at(0, -1, 0), Material.WATER);
        ticks(1);
        assertEquals(List.of(at(0, -1, 0)), world.removed);
        assertEquals("water", pump.fluids.fluid(0));
        assertEquals(1_000, pump.fluids.amount(0));
        assertEquals(9_800, EnergySpec.stored(pump));
        assertEquals(DeviceState.PROCESSING, pump.state);
        assertEquals(List.of(pump), pushed);
    }

    @Test void respectsInterval() {
        for (int y = 1; y <= 4; y++) world.sources.put(at(0, -y, 0), Material.WATER);
        ticks(2);
        assertEquals(1, world.removed.size()); // interval 20: una cada dos ticks de la bomba
        assertEquals(DeviceState.PROCESSING, pump.state);
        ticks(1);
        assertEquals(2, world.removed.size());
        type.tick(pump, 400); // aunque pase mucho tiempo, una por vez
        assertEquals(3, world.removed.size());
    }

    @Test void pumpSkipsProtectedSource() {
        world.sources.put(at(0, -1, 0), Material.WATER);
        world.sources.put(at(0, -2, 0), Material.WATER);
        world.locked.add(at(0, -1, 0));
        ticks(1);
        assertEquals(List.of(at(0, -2, 0)), world.removed);
        assertTrue(world.sources.containsKey(at(0, -1, 0)));
    }

    /** Preguntar a las protecciones es caro: un lago ajeno no se consulta entero en un tick. */
    @Test void fewProtectionQuestionsPerTick() {
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                world.sources.put(at(x, -1, z), Material.WATER);
                world.locked.add(at(x, -1, z));
            }
        }
        ticks(1);
        assertEquals(PumpType.QUESTIONS, world.asked);
        ticks(40);
        assertTrue(world.removed.isEmpty());
        assertTrue(world.asked >= 289, "sigue donde se quedó: " + world.asked);
    }

    @Test void pumpWaitsForItsOwner() {
        world.sources.put(at(0, -1, 0), Material.WATER);
        world.online = false;
        ticks(5);
        assertTrue(world.removed.isEmpty());
        assertEquals(0, world.reads);
        assertEquals(DeviceState.LOCKED, pump.state);
        world.online = true;
        ticks(1);
        assertEquals(1, world.removed.size());
    }

    @Test void pumpSkipsUnloadedChunks() {
        world.loaded = false;
        world.sources.put(at(1, 0, 0), Material.WATER); // el chunk de al lado
        world.sources.put(at(0, -5, 0), Material.WATER);
        ticks(1);
        assertEquals(List.of(at(0, -5, 0)), world.removed);
    }

    @Test void fullTankStops() {
        pump.fluids.load(Map.of(0, new FluidAmount("water", 7_500)));
        world.sources.put(at(0, -1, 0), Material.WATER);
        ticks(1);
        assertEquals(DeviceState.OUTPUT_FULL, pump.state);
        assertEquals(0, world.reads);
        assertEquals(List.of(pump), pushed); // sigue empujando: si no, no se vaciaría nunca
        pump.fluids.drain(0, 500, false);
        ticks(1);
        assertEquals(8_000, pump.fluids.amount(0));
    }

    @Test void noEnergyStops() {
        EnergySpec.setStored(pump, 199);
        world.sources.put(at(0, -1, 0), Material.WATER);
        ticks(1);
        assertEquals(DeviceState.NO_ENERGY, pump.state);
        assertEquals(0, world.reads);
    }

    @Test void atMost512ReadsPerTick() {
        ticks(1);
        assertEquals(512, world.reads);
        ticks(1);
        assertEquals(1_024, world.reads);
    }

    @Test void idleAfterAFullEmptyLap() {
        ticks(10); // 4 913 posiciones de 512 en 512
        assertEquals(4_913, world.reads);
        assertEquals(DeviceState.NO_INPUT, pump.state);
        ticks(19);
        assertEquals(4_913, world.reads);
        world.sources.put(at(0, -1, 0), Material.WATER);
        ticks(1);
        assertEquals(1, world.removed.size());
    }

    @Test void lavaAndWaterAreBothTaken() {
        world.sources.put(at(0, -1, 0), Material.LAVA);
        world.sources.put(at(0, -2, 0), Material.WATER);
        world.sources.put(at(0, -3, 0), Material.LAVA);
        ticks(3);
        assertEquals("lava", pump.fluids.fluid(0));
        assertEquals(2_000, pump.fluids.amount(0)); // con lava dentro, el agua se salta
        assertTrue(world.sources.containsKey(at(0, -2, 0)));
        pump.fluids.drain(0, 2_000, false);
        ticks(2);
        assertEquals("water", pump.fluids.fluid(0));
    }

    @Test void itOnlyUsesLiquidsOfTheWorld() {
        assertTrue(type.usesFluid(pump, "water"));
        assertFalse(type.usesFluid(pump, Experience.FLUID)); // no cuelga de los conductos de experiencia
        assertFalse(type.usesFluid(pump, "distilled_water"));
    }

    @Test void afterASourceItStartsAgainFromTheNearest() {
        world.sources.put(at(0, -16, 0), Material.WATER);
        while (world.removed.isEmpty()) ticks(1);
        world.sources.put(at(0, -1, 0), Material.WATER); // el juego la rellenó
        world.reads = 0;
        ticks(2);
        assertEquals(2, world.removed.size());
        assertTrue(world.reads <= 2);
    }
}
