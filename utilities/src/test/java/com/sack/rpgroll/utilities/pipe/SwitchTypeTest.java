package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.world.FakeWorld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class SwitchTypeTest {
    private final FakeWorld world = new FakeWorld();
    private final DeviceGrid grid = new DeviceGrid(Pipes::part, Pipes::closed);
    private final SwitchType type = new SwitchType(TestBlocks.def("transport_switch", "{type: switch, tier: 1}"),
            () -> BlockLook.of("transport_switch"), world, d -> {
        grid.deactivate(d);
        grid.activate(d);
    });
    private final Device d = device(type, 1, 0, 0);

    /** tubería · interruptor · tubería */
    @BeforeEach void line() {
        grid.activate(device(PIPE, 0, 0, 0));
        grid.activate(d);
        grid.activate(device(PIPE, 2, 0, 0));
    }

    private boolean joined() {
        return grid.graph().networksOf(at(0, 0, 0)).equals(grid.graph().networksOf(at(2, 0, 0)));
    }

    private void tick(boolean powered) {
        world.powered = powered;
        type.tick(d, 10);
    }

    @Test void aClickSplitsTheNetworkAndJoinsItAgain() {
        assertTrue(joined());
        type.toggle(d);
        assertFalse(joined());
        assertEquals(DeviceState.OFF, d.state);
        type.toggle(d);
        assertTrue(joined());
        assertEquals(DeviceState.ON, d.state);
    }

    @Test void theSignalTurnsItAround() {
        tick(false);
        assertEquals(DeviceState.ON, d.state);
        assertTrue(joined());
        tick(true);
        assertFalse(joined());
        type.toggle(d);                                // cerrado en reposo: con señal, abierto
        assertTrue(joined());
        tick(false);
        assertFalse(joined());
    }

    @Test void nothingIsRedoneWhileTheSignalDoesNotChange() {
        tick(true);
        long v = grid.version();
        for (int i = 0; i < 5; i++) tick(true);
        assertEquals(v, grid.version());
    }

    @Test void itComesBackAsItWas() {
        type.toggle(d);
        grid.deactivate(d);
        Device again = new Device(d.id, type, d.pos, d.owner, d.access, d.state, new HashMap<>(d.data), new DeviceInventory(0, STACKS));
        grid.activate(again);
        assertFalse(joined());
        type.toggle(again);
        assertTrue(joined());
    }

    @Test void itIsAPieceOfPipe() {
        assertTrue(type.plainDrop());
        assertEquals(LimitGroup.CABLE, type.limitGroup());
        assertTrue(Pipes.pipe(d));
        type.toggle(d);
        for (int face = 0; face < 6; face++) assertTrue(Pipes.arm(device(PIPE, 0, 0, 0), d, face, () -> CONFIG)); // cerrado sigue pegado a las suyas
        assertNotEquals(type.model(DeviceState.ON), type.model(DeviceState.OFF));
    }
}
