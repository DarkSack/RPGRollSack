package com.sack.rpgroll.utilities.machine;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** El motor, con un trabajo de mentira: convierte una piedra en polvo, distinta según {@code key}. */
class ItemMachineTypeTest extends ItemMachineFixture {
    private String key = "a";
    private boolean fits = true;
    private DeviceState stop;
    private int done;

    @BeforeEach void setUp() {
        place(TestBlocks.def("m", "{type: repairer, tier: 3, slots: {inputs: 2}, ticks: 100, energy: 2000}"), new ItemWork() {
            @Override public Step next(DeviceView d) {
                return stop != null ? Step.wait(stop) : Step.of(new Plan(key, 100, 2000, () -> {
                    if (fits) done++;
                    return fits;
                }));
            }
            @Override public boolean accepts(DeviceView d, int slot, ItemStack item) { return stacks.kind(item).equals("STONE"); }
        });
        EnergySpec.setStored(d, 100_000);
    }

    @Test void worksAndPaysPerTick() {
        type.tick(d, 40);
        assertEquals(DeviceState.PROCESSING, d.state);
        assertEquals(100_000 - 40 * 20, EnergySpec.stored(d));
        assertEquals(40, MachineType.job(d).progress());
        assertEquals(0, done);
        type.tick(d, 60);
        assertEquals(1, done);
        assertNull(d.data("job"));
        assertEquals(98_000, EnergySpec.stored(d));
        assertEquals(2, pushed.size());
    }

    @Test void aLongTickEndsSeveralOperations() {
        type.tick(d, 250);
        assertEquals(2, done);
        assertEquals(50, MachineType.job(d).progress());
    }

    @Test void withoutEnergyItWaitsWithItsProgress() {
        EnergySpec.setStored(d, 200);
        type.tick(d, 40);
        assertEquals(10, MachineType.job(d).progress());
        type.tick(d, 40);
        assertEquals(DeviceState.NO_ENERGY, d.state);
        assertEquals(10, MachineType.job(d).progress());
    }

    @Test void anotherOperationStartsFromZero() {
        type.tick(d, 90);
        key = "b";
        type.tick(d, 20);
        assertEquals(0, done);
        assertEquals(20, MachineType.job(d).progress());
        assertEquals("b", MachineType.job(d).recipe());
    }

    @Test void whatDoesNotFitWaitsFinished() {
        fits = false;
        type.tick(d, 200);
        type.tick(d, 10);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(98_000, EnergySpec.stored(d)); // no se vuelve a cobrar
        fits = true;
        type.tick(d, 10);
        assertEquals(1, done);
    }

    @Test void theStopReasonIsShownAndForgetsTheOperation() {
        type.tick(d, 50);
        stop = DeviceState.OUTPUT_FULL;
        type.tick(d, 10);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertNull(d.data("job"));
    }

    @Test void theOperationSurvivesARestart() {
        type.tick(d, 70);
        Device again = Device.fromRow(d.toRow(), type, stacks);
        type.tick(again, 30);
        assertEquals(1, done);
    }

    @Test void speedAndEfficiencyFitButParallelDoesNot() {
        assertEquals(0, put("PAPER#" + Upgrades.PARALLEL, 1));
        assertEquals(1, put("PAPER#" + Upgrades.SPEED, 1));
        assertEquals(1, put("PAPER#" + Upgrades.EFFICIENCY, 1));
        type.tick(d, 1);
        assertEquals(75, MachineType.job(d).duration());
        assertEquals(24, MachineType.job(d).perTick()); // 20 × 1,4 × 0,85
    }

    @Test void onlyItsInputsTakeItems() {
        assertEquals(128, put("STONE", 1000));
        assertEquals("", at(2));
        assertEquals("", out(0));
        assertFalse(type.wet());
        assertFalse(type.acceptsFluid(d, 0, "water"));
    }
}
