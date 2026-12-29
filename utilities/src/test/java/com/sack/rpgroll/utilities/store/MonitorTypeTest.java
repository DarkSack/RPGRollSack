package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.store.MonitorType.Signal;
import com.sack.rpgroll.utilities.world.Front;
import com.sack.rpgroll.utilities.world.ZoneWorld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class MonitorTypeTest {
    private final FakeStacks stacks = new FakeStacks();
    private final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false, m -> stacks.of(m.name(), 1), stacks);
    private final ZoneWorld world = mock(ZoneWorld.class);
    private final List<String> asked = new ArrayList<>();
    private final List<Device> drawn = new ArrayList<>();
    private OptionalLong count = OptionalLong.empty();
    private int power;
    private final MonitorType type = new MonitorType(TestBlocks.def("storage_monitor", "{type: monitor, tier: 2}"), () -> BlockLook.of("storage_monitor"), (d, s) -> {
        asked.add(s);
        return count;
    }, world, () -> items, stacks, drawn::add);
    private final Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, stacks));

    @BeforeEach void redstone() {
        when(world.power(any())).thenAnswer(i -> power);
        doAnswer(i -> power = i.getArgument(1)).when(world).power(any(), anyInt());
    }

    private int with(long n) {
        count = OptionalLong.of(n);
        type.tick(d, 20);
        return power;
    }

    private void set(Signal s, long at) {
        while (MonitorType.signal(d) != s) type.cycle(d, 1);
        type.at(d, at);
    }

    @Test void aboveOrBelow() {
        type.pick(d, stacks.of("STONE", 5));
        assertEquals(0, with(1_000), "apagada");
        set(Signal.ABOVE, 100);
        assertEquals(15, with(100));
        assertEquals(DeviceState.ON, d.state());
        assertEquals(0, with(99));
        assertEquals(DeviceState.OFF, d.state());
        set(Signal.BELOW, 100);
        assertEquals(0, with(100));
        assertEquals(15, with(99));
        set(Signal.OFF, 100);
        assertEquals(0, power, "cambiarlo se nota en el acto");
    }

    @Test void withoutAnItemItNeverSignals() {
        set(Signal.BELOW, 100);
        assertEquals(0, with(0));
        assertTrue(asked.isEmpty());
        type.pick(d, stacks.of("STONE", 5));
        assertEquals(15, with(0));
        type.pick(d, stacks.air());
        assertEquals(0, power);
        assertTrue(stacks.empty(type.what(d)));
    }

    /** Sin un recuento entero no se sabe: ni la señal ni la cifra cambian. */
    @Test void theLastOneStaysWhileItIsNotKnown() {
        type.pick(d, stacks.of("STONE", 5));
        assertEquals(-1, type.number(d, 0));
        set(Signal.ABOVE, 100);
        type.tick(d, 20);
        assertEquals(0, power);
        with(500);
        count = OptionalLong.empty();
        type.tick(d, 20);
        assertEquals(15, power);
        assertEquals(500, type.number(d, 0));
        type.pick(d, stacks.of("DIRT", 1));
        assertEquals(0, power, "lo contado era de otra cosa");
        assertEquals(-1, type.number(d, 0));
        with(500);
        type.silence(d);
        assertEquals(0, power);
    }

    @Test void itsFrontIsDrawnOnlyWhenItChanges() {
        type.pick(d, stacks.of("STONE", 5));
        drawn.clear();
        with(7);
        with(7);
        assertEquals(1, drawn.size());
        with(8);
        assertEquals(2, drawn.size());
        assertEquals("STONE", stacks.kind(type.shown(d, 0)));
        assertEquals(1, type.panels(d));
        assertTrue(Front.has(type));
    }

    @Test void theAmountStaysInItsLimits() {
        assertEquals(1, MonitorType.at(d));
        type.at(d, 0);
        assertEquals(1, MonitorType.at(d));
        type.at(d, Long.MAX_VALUE);
        assertEquals(MonitorType.MAX, MonitorType.at(d));
        d.data("monitor_at", "x");
        assertEquals(1, MonitorType.at(d));
    }
}
