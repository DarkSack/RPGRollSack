package com.sack.rpgroll.cooking.industrial;

import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.nutrition.NutrientTable;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.station.AutoCook;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.machine.MachineType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Las máquinas con las recetas de verdad de Cooking, sin servidor. */
class CookingMachineTest {

    private static final ContentRegistry CONTENT = ContentRegistry.load(Path.of("../cooking/src/main/resources"), ref -> ref.type().equals("minecraft"));
    private static final Stacks STACKS = new Stacks() {
        @Override
        public boolean empty(ItemStack s) {
            return s == null || s.getAmount() == 0;
        }

        @Override
        public boolean similar(ItemStack a, ItemStack b) {
            return a.isSimilar(b);
        }

        @Override
        public int maxStack(ItemStack s) {
            return s.getMaxStackSize();
        }

        @Override
        public ItemStack withAmount(ItemStack s, int amount) {
            return Live.stack(Live.ref(s), amount);
        }

        @Override
        public byte[] toBytes(ItemStack s) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ItemStack fromBytes(byte[] b) {
            throw new UnsupportedOperationException();
        }

        @Override
        public ItemStack air() {
            return Live.stack(ItemRef.parse("minecraft:air"), 0);
        }
    };

    private final List<String> cooked = new ArrayList<>();
    private final Kitchen kitchen = new Kitchen(CONTENT, new Effort(CONTENT), new NutrientTable(CONTENT, new Effort(CONTENT)),
            new ItemMatcher(Set.of(), ref -> Optional.empty(), item -> false), Live::create, below -> null, Map.of());
    private int pushed;

    private Device place(String id) {
        MachineDef def = MachineDef.STOCK.stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
        CookingMachine type = new CookingMachine(def, () -> Optional.of(kitchen), (owner, r) -> cooked.add(r.id()), new CookingMachine.Base(
                item -> Live.ref(item).id().startsWith("upgrade") ? Live.ref(item).id() : null,
                item -> Optional.ofNullable(Map.of("water_bucket", "water", "milk_bucket", "milk", "lava_bucket", "lava").get(Live.ref(item).id())),
                () -> Live.stack(ItemRef.parse("minecraft:bucket"), 1), d -> pushed++));
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), new UUID(0, 1), "PRIVATE", DeviceState.OFF, new HashMap<>(),
                new DeviceInventory(type.inventorySize(), STACKS));
        EnergySpec.setStored(d, 100_000);
        return d;
    }

    private static int put(Device d, String ref, int amount) {
        return d.inventory.insert(Live.stack(ItemRef.parse(ref), amount), false);
    }

    /** Como llega por una tubería. */
    private static int pipe(Device d, String ref, int amount) {
        ItemStack item = Live.stack(ItemRef.parse(ref), amount);
        return d.inventory.insert(item, false, ((CookingMachine) d.type).pipeSlots(d, item));
    }

    private static Map<ItemRef, Integer> range(Device d, int from, int to) {
        Map<ItemRef, Integer> out = new HashMap<>();
        for (int i = from; i < to; i++) {
            ItemStack s = d.inventory.get(i);
            if (s.getAmount() > 0) {
                out.merge(Live.ref(s), s.getAmount(), Integer::sum);
            }
        }
        return out;
    }

    private static int out(Device d, String ref) {
        return range(d, MachineType.OUTPUT, MachineType.UPGRADE).getOrDefault(ItemRef.parse(ref), 0);
    }

    private static int in(Device d, String ref) {
        return range(d, 0, 6).getOrDefault(ItemRef.parse(ref), 0);
    }

    private static Recipe recipe(String id) {
        return CONTENT.recipe(id).orElseThrow();
    }

    @Test
    void theMillGrindsAtItsSpeedAndPaysPerTick() {
        Device d = place("mill_electric");
        Recipe flour = recipe("flour");
        assertEquals(8, put(d, "minecraft:wheat", 8));
        int ticks = (int) Math.ceil(flour.ticks() / 1.5);
        d.type.tick(d, ticks - 1);
        assertEquals(DeviceState.PROCESSING, d.state);
        assertEquals(8, in(d, "minecraft:wheat")); // hasta el final no se gasta nada
        assertEquals(10_000 - 10L * (ticks - 1), EnergySpec.stored(d));
        d.type.tick(d, 1);
        assertEquals(flour.amount(), out(d, "rpgcooking:flour"));
        assertEquals(8 - flour.parts().getFirst().amount(), in(d, "minecraft:wheat"));
        assertEquals(List.of("flour"), cooked);
        assertNull(d.data("job"));
        assertEquals(2, pushed);
    }

    @Test
    void withoutEnergyItWaitsWithItsProgress() {
        Device d = place("mill_electric");
        put(d, "minecraft:wheat", 8);
        EnergySpec.setStored(d, 50);
        d.type.tick(d, 40);
        assertEquals(5, MachineType.job(d).progress());
        d.type.tick(d, 40);
        assertEquals(DeviceState.NO_ENERGY, d.state);
        assertEquals(5, MachineType.job(d).progress());
    }

    @Test
    void parallelUpgradesCookSeveralAtOnce() {
        Device d = place("mill_electric");
        int each = recipe("flour").parts().getFirst().amount();
        put(d, "minecraft:wheat", each * 3);
        assertEquals(1, put(d, "rpgcooking:upgrade_parallel", 1) + put(d, "minecraft:cobblestone", 1));
        d.type.tick(d, 1);
        assertEquals(2, MachineType.job(d).operations());
        d.type.tick(d, MachineType.job(d).duration() - 1);
        assertEquals(List.of("flour", "flour"), cooked);
        assertEquals(each, in(d, "minecraft:wheat"));
    }

    @Test
    void aFullOutputLosesNothing() {
        Device d = place("mill_electric");
        put(d, "minecraft:wheat", 8);
        for (int i = 0; i < 6; i++) {
            d.inventory.set(MachineType.OUTPUT + i, Live.stack(ItemRef.parse("minecraft:stone"), 64));
        }
        d.type.tick(d, 5000);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(8, in(d, "minecraft:wheat"));
        assertEquals(List.of(), cooked);
    }

    /** Cada receta de cada máquina, con lo justo dentro: sale lo que dice, se gasta todo y el líquido baja lo que toca. */
    @Test
    void everyRecipeOfEveryMachineCooks() {
        int done = 0;
        List<String> big = new ArrayList<>();
        for (MachineDef def : MachineDef.STOCK) {
            for (Recipe r : CONTENT.recipes()) {
                if (!def.stations().contains(r.station()) || r.unlock() != null) {
                    continue;
                }
                if (CookPlan.costs(r).size() > 6) {
                    big.add(r.id());
                    continue;
                }
                Device d = place(def.id());
                for (var part : CookPlan.costs(r)) {
                    assertEquals(part.amount(), put(d, part.options().getFirst().toString(), part.amount()), r.id() + " " + part);
                }
                d.data(MachineType.PICK, r.id());
                if (def.wet()) {
                    d.fluids.fill("water", 4000, false);
                    d.fluids.fill("milk", 4000, false);
                }
                cooked.clear();
                d.type.tick(d, (long) Math.ceil(r.ticks() / 1.5));
                assertEquals(List.of(r.id()), cooked, r.id());
                assertTrue(out(d, r.output().toString()) >= r.amount(), r.id());
                assertEquals(Map.of(), range(d, 0, 6), r.id());
                if (def.wet()) {
                    assertEquals(4000 - CookingMachine.mB(r.water()), d.fluids.amount(0), r.id());
                    assertEquals(4000 - CookingMachine.mB(r.milk()), d.fluids.amount(1), r.id());
                }
                done++;
            }
        }
        assertEquals(List.of("guacamole"), big);
        assertTrue(done > 100, "solo " + done);
    }

    @Test
    void whatMustBeLearnedIsNotForMachines() {
        Recipe locked = CONTENT.recipes().stream().filter(r -> r.unlock() != null && r.station().id().equals("oven")).findFirst().orElseThrow();
        Device d = place("oven_electric");
        d.data(MachineType.PICK, locked.id());
        CookPlan.costs(locked).forEach(p -> put(d, p.options().getFirst().toString(), p.amount()));
        d.type.tick(d, 5000);
        assertFalse(cooked.contains(locked.id()));
    }

    @Test
    void bucketsFillItsTanks() {
        Device d = place("kitchen_industrial");
        assertEquals(1, put(d, "minecraft:milk_bucket", 1));
        assertEquals(1, Live.ref(d.inventory.get(MachineType.BUCKET_IN)).id().equals("milk_bucket") ? 1 : 0);
        d.type.tick(d, 10);
        assertEquals(1000, d.fluids.amount(1));
        assertEquals("bucket", Live.ref(d.inventory.get(MachineType.BUCKET_OUT)).id());
        assertEquals(0, put(d, "minecraft:lava_bucket", 1));
        assertEquals(0, put(place("mill_electric"), "minecraft:water_bucket", 1));
        assertEquals(0, d.fluids.fill("lava", 1000, false));
    }

    @Test
    void aBucketIsThreeMeasures() {
        Device d = place("kitchen_industrial");
        d.fluids.fill("milk", 1000, false);
        CookPlan.costs(recipe("oatmeal")).forEach(p -> put(d, p.options().getFirst().toString(), p.amount() * 4));
        d.type.tick(d, 20_000);
        assertEquals(List.of("oatmeal", "oatmeal", "oatmeal"), cooked);
        assertEquals(DeviceState.NO_INPUT, tickAgain(d));
    }

    private static DeviceState tickAgain(Device d) {
        d.type.tick(d, 1);
        return d.state;
    }

    @Test
    void withoutWaterItDoesNotStart() {
        Recipe wet = CONTENT.recipes().stream().filter(r -> r.water() > 0 && r.unlock() == null && r.station().id().equals("pot")).findFirst().orElseThrow();
        Device d = place("kitchen_industrial");
        d.data(MachineType.PICK, wet.id());
        CookPlan.costs(wet).forEach(p -> put(d, p.options().getFirst().toString(), p.amount()));
        d.type.tick(d, 5000);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(List.of(), cooked);
    }

    /** Con una receta elegida, por la tubería solo entra lo suyo y nunca se queda sin sitio para lo que falta. */
    @Test
    void pipesBringOnlyWhatThePickedRecipeNeeds() {
        Recipe r = CONTENT.recipes().stream().filter(x -> x.station().id().equals("prep") && x.unlock() == null)
                .max(java.util.Comparator.comparingInt(x -> CookPlan.costs(x).size())).orElseThrow();
        Device d = place("kitchen_industrial");
        d.data(MachineType.PICK, r.id());
        assertEquals(0, pipe(d, "minecraft:bone", 1));
        String first = CookPlan.costs(r).getFirst().options().getFirst().toString();
        pipe(d, first, 64);
        pipe(d, first, 64);
        for (var part : CookPlan.costs(r).subList(1, CookPlan.costs(r).size())) {
            assertTrue(pipe(d, part.options().getFirst().toString(), 64) >= part.amount(), part.toString());
        }
        d.type.tick(d, r.ticks());
        assertTrue(cooked.contains(r.id()));
    }

    @Test
    void theClockGoesThroughWhatCanBeMadeWithWhatIsInside() {
        Device d = place("kitchen_industrial");
        CookingMachine type = (CookingMachine) d.type;
        assertFalse(type.canPick(d));
        CookPlan.costs(recipe("tomato_soup")).forEach(p -> put(d, p.options().getFirst().toString(), p.amount()));
        assertTrue(type.canPick(d));
        assertNull(type.picked(d, x -> null));
        type.pick(d, 1);
        assertNotNull(type.picked(d, x -> null));
        assertEquals("tomato_soup", d.data(MachineType.PICK));
        type.pick(d, -1);
        assertNull(d.data(MachineType.PICK));
    }

    /** Sin cocinero no pasa de Excelente, ni con los mejores ingredientes. */
    @Test
    void qualityStopsAtExcellent() {
        List<Quality> made = new ArrayList<>();
        Kitchen grading = new Kitchen(CONTENT, kitchen.effort(), kitchen.nutrients(), kitchen.matcher(), new Kitchen.Items() {
            @Override
            public Optional<ItemStack> create(ItemRef ref, int amount) {
                return Live.create(ref, amount);
            }

            @Override
            public ItemStack graded(ItemStack item, Quality quality) {
                made.add(quality);
                return item;
            }
        }, kitchen.heat(), Map.of());
        ItemStack best = Live.stack(ItemRef.own("tomato"), 2);
        var data = best.getPersistentDataContainer();
        org.mockito.Mockito.when(data.get(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(org.bukkit.persistence.PersistentDataType.INTEGER)))
                .thenReturn(Quality.LEGENDARY.ordinal());
        AutoCook.results(grading, recipe("tomato_soup"), List.of(best));
        AutoCook.results(grading, recipe("tomato_soup"), List.of(Live.stack(ItemRef.own("tomato"), 2)));
        assertEquals(List.of(Quality.EXCELLENT, Quality.COMMON), made);
    }

    @Test
    void theConfigChangesTheNumbersAndIgnoresNonsense() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("speed", 3);
        y.set("energy", -4);
        MachineDef def = MachineDef.STOCK.getFirst().with(y);
        assertEquals(3, def.speed());
        assertEquals(30, def.energy());
        assertEquals(MachineDef.STOCK.getFirst(), MachineDef.STOCK.getFirst().with(null));
    }
}
