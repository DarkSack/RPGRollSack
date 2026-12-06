package com.sack.rpgroll.utilities.energy.generator;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeneratorsTest {
    /** Pilas falsas con material y cantidad (sin servidor no se crea un ItemStack real). */
    static final class MStacks implements Stacks {
        ItemStack of(Material m, int amount) {
            ItemStack s = mock(ItemStack.class);
            when(s.getType()).thenReturn(m);
            when(s.getAmount()).thenReturn(amount);
            return s;
        }
        @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
        @Override public boolean similar(ItemStack a, ItemStack b) { return a.getType() == b.getType(); }
        @Override public int maxStack(ItemStack s) { return s.getType() == Material.LAVA_BUCKET ? 1 : 64; }
        @Override public ItemStack withAmount(ItemStack s, int amount) { return of(s.getType(), amount); }
        @Override public byte[] toBytes(ItemStack s) { return new byte[0]; }
        @Override public ItemStack fromBytes(byte[] b) { return air(); }
        @Override public ItemStack air() { return of(Material.AIR, 0); }
    }

    static final MStacks ST = new MStacks();
    static final EnergyConfig CFG = bundled();

    static EnergyConfig bundled() {
        return EnergyConfig.load(YamlConfiguration.loadConfiguration(new InputStreamReader(
                GeneratorsTest.class.getResourceAsStream("/energy.yml"), StandardCharsets.UTF_8)));
    }

    static Device device(DeviceType t) {
        return new Device(UUID.randomUUID(), t, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(t.inventorySize(), ST));
    }

    /** Los de serie, con las cifras de hoy. */
    static FuelGenerator coal() { return TestBlocks.coal(); }

    static FuelGenerator biomass() {
        return new FuelGenerator(TestBlocks.def("gen_biomass",
                "{type: generator_fuel, tier: 1, re-per-tick: 10, fuels: {WHEAT: 200, CARROT: 200}}"),
                CFG, () -> BlockLook.of("gen_biomass"));
    }

    static final String SOLAR = "{type: solar, tier: 1, re-per-tick: 4}";

    static SolarPanel solar() {
        return new SolarPanel(TestBlocks.def("solar_panel", SOLAR), CFG, () -> BlockLook.of("solar_panel"));
    }

    static LavaGenerator lava() {
        return new LavaGenerator(TestBlocks.def("gen_lava", "{type: generator_lava, tier: 1, re-per-tick: 40, re-per-bucket: 20000}"),
                CFG, () -> BlockLook.of("gen_lava"), m -> ST.of(m, 1));
    }

    static void drain(Device d) { EnergySpec.setStored(d, 0); }

    @Test void specsAreT1Producers() {
        for (DeviceType t : new DeviceType[] {coal(), solar(), lava(), biomass()}) {
            assertEquals(1, t.tier());
            assertEquals(20, t.tickInterval());
            assertEquals(org.bukkit.Material.WAXED_COPPER_GRATE, t.carrier()); // deja pasar la luz: F3
            assertEquals(new EnergySpec(10_000, 0, 100, EnergyRole.PRODUCER, 0), t.energy());
            assertEquals("rpgroll_utilities:" + t.id() + "_on", t.model(DeviceState.ON));
            assertNull(t.model(DeviceState.OFF));
            assertEquals("rpgroll_utilities:" + t.id(), t.itemModel());
        }
        assertEquals(9, coal().inventorySize());
        assertEquals(0, solar().inventorySize());
    }

    @Test void coalBurnsAndProducesExactly() {
        FuelGenerator t = coal();
        Device d = device(t);
        d.inventory.insert(ST.of(Material.COAL, 1), false);
        long total = 0;
        long[] elapsed = {20, 333, 1, 400, 446, 400, 400}; // cada paso cabe en el búfer (500 ticks máx.)
        for (long e : elapsed) {
            d.state = DeviceState.OFF;
            t.tick(d, e);
            total += EnergySpec.stored(d);
            drain(d);
        }
        assertEquals(32_000, total);
        assertEquals(DeviceState.OFF, d.state); // el último tick ya no quemó
        assertEquals(0, d.inventory.get(0).getAmount());
        t.tick(d, 20);
        assertEquals(0, EnergySpec.stored(d));
    }

    @Test void largeElapsedConsumesSeveralItems() {
        FuelGenerator t = biomass();
        Device d = device(t);
        d.inventory.insert(ST.of(Material.WHEAT, 6), false);
        t.tick(d, 1000); // 5 ítems × 200 ticks × 10 RE = 10 000: llena el búfer exacto
        assertEquals(10_000, EnergySpec.stored(d));
        assertEquals(1, d.inventory.get(0).getAmount());
        assertTrue(d.data("burn") == null || d.data("burn").equals("0"));
    }

    @Test void customItemsWithFuelMaterialAreRejected() {
        var pdc = mock(org.bukkit.persistence.PersistentDataContainer.class);
        when(pdc.getKeys()).thenReturn(java.util.Set.of(new org.bukkit.NamespacedKey("rpgroll_utilities", "id")));
        var cases = java.util.Map.of(coal(), Material.COAL, biomass(), Material.WHEAT, lava(), Material.LAVA_BUCKET);
        for (var e : cases.entrySet()) {
            FuelGenerator t = e.getKey();
            Material m = e.getValue();
            ItemStack custom = ST.of(m, 1);
            when(custom.getPersistentDataContainer()).thenReturn(pdc);
            Device d = device(t);
            assertEquals(0, d.inventory.insert(custom, false));
            assertEquals(1, d.inventory.insert(ST.of(m, 1), false)); // el normal sí
        }
    }

    @Test void coalBlockBurnsTenItemsWorth() {
        FuelGenerator t = coal();
        Device d = device(t);
        d.inventory.insert(ST.of(Material.COAL_BLOCK, 1), false);
        t.tick(d, 1);
        assertEquals(20, EnergySpec.stored(d));
        assertEquals("15999", d.data("burn"));
        assertEquals(0, d.inventory.insert(ST.of(Material.DIRT, 5), false));
    }

    @Test void fullBufferPausesBurning() {
        FuelGenerator t = coal();
        Device d = device(t);
        d.inventory.insert(ST.of(Material.COAL, 2), false);
        t.tick(d, 500); // búfer lleno, quedan 1100 de quemado
        t.tick(d, 200);
        assertEquals("1100", d.data("burn")); // no gastó tiempo de quemado
        assertEquals(1, d.inventory.get(0).getAmount()); // ni combustible
        assertEquals(10_000, EnergySpec.stored(d));
        drain(d);
        t.tick(d, 20);
        assertEquals(400, EnergySpec.stored(d));
        assertEquals("1080", d.data("burn"));
    }

    @Test void lavaReturnsAnEmptyBucket() {
        LavaGenerator t = lava();
        Device d = device(t);
        d.inventory.insert(ST.of(Material.LAVA_BUCKET, 1), false);
        t.tick(d, 20);
        assertEquals(800, EnergySpec.stored(d));
        assertEquals("480", d.data("burn"));
        assertEquals(Material.BUCKET, d.inventory.get(0).getType());
        assertEquals(1, d.inventory.get(0).getAmount());
        drain(d);
        t.tick(d, 480);
        assertEquals(10_000, EnergySpec.stored(d)); // 19 200 RE no caben: se llena y se pausa
        assertEquals("230", d.data("burn"));
        assertEquals(1, d.inventory.get(0).getAmount()); // el cubo vacío no se tiró ni se duplicó
        assertEquals(0, d.inventory.insert(ST.of(Material.COAL, 1), false));
        assertEquals(0, d.inventory.insert(ST.of(Material.BUCKET, 1), false)); // el jugador no mete cubos vacíos
    }

    @Test void fullOfLavaStillReturnsTheBucket() {
        LavaGenerator t = lava();
        Device d = device(t);
        for (int i = 0; i < 9; i++) assertEquals(1, d.inventory.insert(ST.of(Material.LAVA_BUCKET, 1), false));
        t.tick(d, 20);
        assertEquals(800, EnergySpec.stored(d));
        assertEquals(Material.BUCKET, d.inventory.get(0).getType());
        for (int i = 1; i < 9; i++) assertEquals(Material.LAVA_BUCKET, d.inventory.get(i).getType());
    }

    @Test void biomassRejectsNonOrganicItems() {
        FuelGenerator t = biomass();
        Device d = device(t);
        assertEquals(0, d.inventory.insert(ST.of(Material.COAL, 4), false));
        assertEquals(0, d.inventory.insert(ST.of(Material.DIAMOND, 4), false));
        assertEquals(3, d.inventory.insert(ST.of(Material.WHEAT, 3), false));
        t.tick(d, 200);
        assertEquals(2_000, EnergySpec.stored(d));
        assertEquals(2, d.inventory.get(0).getAmount());
    }

    @Test void solarOnlyInDaylightOpenSky() {
        AtomicBoolean sun = new AtomicBoolean(true);
        SolarPanel t = new SolarPanel(TestBlocks.def("solar_panel", SOLAR), CFG, () -> BlockLook.of("solar_panel"), v -> sun.get());
        Device d = device(t);
        t.tick(d, 20);
        assertEquals(80, EnergySpec.stored(d));
        assertEquals(DeviceState.ON, d.state);
        sun.set(false);
        t.tick(d, 20);
        assertEquals(80, EnergySpec.stored(d));
        assertEquals(DeviceState.OFF, d.state);

        // condición real: hora, luz de cielo y tormenta
        World w = mock(World.class);
        Block above = mock(Block.class);
        Block here = mock(Block.class);
        when(here.getRelative(BlockFace.UP)).thenReturn(above);
        Location loc = mock(Location.class);
        when(loc.getWorld()).thenReturn(w);
        when(loc.getBlock()).thenReturn(here);
        DeviceView v = mock(DeviceView.class);
        when(v.location()).thenReturn(loc);
        when(w.getTime()).thenReturn(6000L);
        when(above.getLightFromSky()).thenReturn((byte) 15);
        assertTrue(SolarPanel.sunny(v));
        when(w.getTime()).thenReturn(13000L);
        assertFalse(SolarPanel.sunny(v));
        when(w.getTime()).thenReturn(6000L);
        when(above.getLightFromSky()).thenReturn((byte) 14);
        assertFalse(SolarPanel.sunny(v));
        when(above.getLightFromSky()).thenReturn((byte) 15);
        when(w.hasStorm()).thenReturn(true);
        assertFalse(SolarPanel.sunny(v));
    }

    /** La rejilla deja pasar el sol: sin mirar la columna, una pila de paneles produciría entera. */
    @Test void solarPanelUnderAnotherCarrierGetsNoSun() {
        World w = mock(World.class);
        Block above = mock(Block.class);
        Block here = mock(Block.class);
        when(here.getRelative(BlockFace.UP)).thenReturn(above);
        Location loc = mock(Location.class);
        when(loc.getWorld()).thenReturn(w);
        when(loc.getBlock()).thenReturn(here);
        when(loc.getBlockX()).thenReturn(1);
        when(loc.getBlockY()).thenReturn(64);
        when(loc.getBlockZ()).thenReturn(2);
        DeviceView v = mock(DeviceView.class);
        when(v.location()).thenReturn(loc);
        when(w.getTime()).thenReturn(6000L);
        when(above.getLightFromSky()).thenReturn((byte) 15);
        when(w.getType(eq(1), anyInt(), eq(2))).thenReturn(Material.GLASS);
        when(w.getHighestBlockYAt(1, 2)).thenReturn(67);
        assertTrue(SolarPanel.sunny(v)); // bajo vidrio sí produce
        when(w.getType(1, 67, 2)).thenReturn(Material.WAXED_COPPER_GRATE); // con huecos en medio
        assertFalse(SolarPanel.sunny(v));
        when(w.getHighestBlockYAt(1, 2)).thenReturn(64); // nada encima: él mismo es el más alto
        when(w.getType(1, 64, 2)).thenReturn(Material.WAXED_COPPER_GRATE);
        assertTrue(SolarPanel.sunny(v));
    }

    @Test void copiedCoalGeneratorUsesItsOwnNumbers() {
        FuelGenerator t = new FuelGenerator(TestBlocks.def("gen_coal_mk2",
                "{type: generator_fuel, tier: 1, re-per-tick: 40, fuels: {COAL: 800}}"), CFG, () -> BlockLook.of("gen_coal"));
        assertEquals("gen_coal_mk2", t.id());
        Device d = device(t);
        d.inventory.insert(ST.of(Material.COAL, 1), false);
        t.tick(d, 200);
        assertEquals(8_000, EnergySpec.stored(d)); // 40 RE por tick
        assertEquals("600", d.data("burn"));
        drain(d);
        t.tick(d, 600);
        assertEquals(10_000, EnergySpec.stored(d)); // el búfer de nivel 1 se llena en 250 ticks
        assertEquals("350", d.data("burn"));
    }

    @Test void biomassBurnsTheListedItems() {
        FuelGenerator t = new FuelGenerator(TestBlocks.def("gen_biomass", "{type: generator_fuel, tier: 1, re-per-tick: 10, fuels: {WHEAT: 200}}"),
                CFG, () -> BlockLook.of("gen_biomass"));
        Device d = device(t);
        assertEquals(0, d.inventory.insert(ST.of(Material.APPLE, 1), false));
        assertEquals(1, d.inventory.insert(ST.of(Material.WHEAT, 1), false));
        t.tick(d, 300);
        assertEquals(2_000, EnergySpec.stored(d)); // 200 ticks × 10 RE
        assertEquals(DeviceState.ON, d.state);
    }

    private static Device withLava(LavaGenerator t, long mB) {
        Device d = device(t);
        assertEquals(mB, d.fluids.fill("lava", mB, false));
        return d;
    }

    /** 1 000 mB rinden lo mismo que un cubo: 20 000 RE en 500 ticks. */
    @Test void lavaFromTankLikeABucket() {
        LavaGenerator t = lava();
        Device d = withLava(t, 1_000);
        long total = 0;
        for (int i = 0; i < 30; i++) {
            t.tick(d, 20);
            total += EnergySpec.stored(d);
            drain(d);
        }
        assertEquals(20_000, total);
        assertEquals(0, d.fluids.amount(0));
        assertEquals(DeviceState.OFF, d.state);
    }

    @Test void lessThanABucketOfLavaStays() {
        LavaGenerator t = lava();
        Device d = withLava(t, 999);
        t.tick(d, 20);
        assertEquals(0, EnergySpec.stored(d));
        assertEquals(999, d.fluids.amount(0));
    }

    @Test void bucketGoesFirst() {
        LavaGenerator t = lava();
        Device d = withLava(t, 1_000);
        d.inventory.insert(ST.of(Material.LAVA_BUCKET, 1), false);
        t.tick(d, 20);
        assertEquals(Material.BUCKET, d.inventory.get(0).getType());
        assertEquals(1_000, d.fluids.amount(0));
    }

    @Test void onlyLavaEntersTheLavaGenerator() {
        Device d = device(lava());
        assertEquals(0, d.fluids.fill("water", 1_000, false));
        assertEquals(4_000, d.fluids.fill("lava", 9_000, false));
    }
}
