package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.world.ZoneWorld.Animal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FeederTest extends ZoneFixture {
    @BeforeEach void place() {
        var def = TestBlocks.def("f", "{type: feeder, tier: 2, radius: 5, energy: 100, max-animals: 24}");
        place(def, new Feeder(def, world, () -> items, stacks));
    }

    private boolean loving(Animal a) {
        Animal now = world.find(a.id());
        return now.age() == 0 && !now.ready();
    }

    @Test void aPairOfAdultsFallsInLove() {
        put("WHEAT", 5);
        Animal a = world.animal("COW", 0, 1);
        Animal b = world.animal("COW", 0, 2);
        Animal resting = world.animal("COW", 3000, 3);
        pass();
        assertTrue(loving(a) && loving(b));
        assertEquals(3000, world.find(resting.id()).age());
        assertEquals("WHEAT x3", at(0));
        assertEquals(10_000 - 200, EnergySpec.stored(d));
        assertEquals(DeviceState.PROCESSING, d.state);
        pass(); // ya están en celo
        assertEquals("WHEAT x3", at(0));
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void withoutAMateItEatsNothing() {
        put("WHEAT", 5);
        put("CARROT", 5);
        world.animal("COW", 0, 1);
        world.animal("PIG", 0, 1);
        pass();
        assertEquals("WHEAT x5", at(0));
        assertEquals("CARROT x5", at(1));
    }

    @Test void theOddOneOutEatsNothing() {
        put("WHEAT", 6);
        for (int i = 0; i < 3; i++) world.animal("COW", 0, 1);
        pass();
        assertEquals("WHEAT x4", at(0));
        world.animal("COW", 0, 1); // con otra ya hay segunda pareja
        pass();
        assertEquals("WHEAT x2", at(0));
    }

    @Test void eachEatsItsOwn() {
        put("CARROT", 5);
        world.animal("COW", 0, 1);
        world.animal("COW", 0, 1);
        world.animal("PIG", 0, 1);
        world.animal("PIG", 0, 1);
        pass();
        assertEquals("CARROT x3", at(0));
    }

    @Test void theYoungGrowOnceAMinute() {
        put("WHEAT", 5);
        Animal calf = world.animal("COW", -24_000, 1);
        Animal almost = world.animal("COW", -199, 1); // un bocado ya no le quitaría ni un segundo
        pass();
        assertEquals(-21_600, world.find(calf.id()).age());
        assertEquals(-199, world.find(almost.id()).age());
        assertEquals("WHEAT x4", at(0));
        for (int i = 0; i < 59; i++) pass();
        assertEquals("WHEAT x4", at(0));
        pass();
        assertEquals("WHEAT x3", at(0));
    }

    @Test void aFullZoneBreedsNoMoreButFeedsTheYoung() {
        put("WHEAT", 20);
        for (int i = 0; i < 23; i++) world.animal("COW", 0, 1);
        Animal calf = world.animal("COW", -24_000, 1);
        pass();
        assertEquals("WHEAT x19", at(0));
        assertEquals(-21_600, world.find(calf.id()).age());
        world.animals.removeFirst(); // cabe una cría más: una pareja y nada más
        pass();
        assertEquals("WHEAT x17", at(0));
        pass();
        assertEquals("WHEAT x17", at(0));
    }

    @Test void neverThoseOfAnotherPlugin() {
        put("WHEAT", 5);
        for (int i = 0; i < 2; i++) world.animals.add(new Animal(UUID.randomUUID(), new BlockPos("w", 1, 64, 0), "COW", 0, true, true));
        world.animals.add(new Animal(UUID.randomUUID(), new BlockPos("w", 1, 64, 0), "COW", -24_000, false, true));
        pass();
        assertEquals("WHEAT x5", at(0));
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(0, world.asked);
    }

    @Test void neverWithoutPermission() {
        put("WHEAT", 5);
        world.animal("COW", 0, 1);
        world.animal("COW", 0, 1);
        world.locked.add(new BlockPos("w", 1, 64, 0));
        pass();
        assertEquals("WHEAT x5", at(0));
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(1, world.asked);
    }

    @Test void aCancelledCourtshipSpendsNothing() {
        put("WHEAT", 5);
        world.animal("COW", 0, 1);
        world.animal("COW", 0, 1);
        world.cancelled = true;
        pass();
        assertEquals("WHEAT x5", at(0));
        assertEquals(10_000, EnergySpec.stored(d));
    }

    @Test void onlyPlainFoodGoesIn() {
        assertEquals(0, put("STONE", 1));
        assertEquals(0, put("WHEAT#renombrado", 1));
        assertEquals(0, put("TROPICAL_FISH_BUCKET", 1)); // se perdería el cubo
        assertEquals(1, put("CARROT", 1));
    }
}
