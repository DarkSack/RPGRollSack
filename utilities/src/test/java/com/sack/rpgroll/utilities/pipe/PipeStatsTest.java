package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class PipeStatsTest {
    private long now;
    private final PipeStats stats = new PipeStats(() -> now);
    private final Device a = device(PIPE, 0, 0, 0);
    private final Device b = device(PIPE, 1, 0, 0);

    @Test void itAddsUpTheLastMinuteOfEachOne() {
        stats.record(a, 16);
        now = 10;
        stats.record(a, 16);
        stats.record(b, 5);
        assertEquals(32, stats.lastMinute(a));
        assertEquals(5, stats.lastMinute(b));
        now = 600;
        stats.record(a, 1);
        assertEquals(33, stats.lastMinute(a));
        now = 1_199;
        assertEquals(33, stats.lastMinute(a));
        now = 1_200;                                   // los primeros diez segundos ya no cuentan
        assertEquals(1, stats.lastMinute(a));
        now = 100_000;
        assertEquals(0, stats.lastMinute(a));
        stats.record(a, 7);
        assertEquals(7, stats.lastMinute(a));
    }

    @Test void whatNeverMovedIsZero() {
        now = 12_345_678;
        assertEquals(0, stats.lastMinute(a));
        stats.record(a, 3);
        assertEquals(3, stats.lastMinute(a));
    }

    /** Un tope para todo el servidor, que se renueva en cada tick. */
    @Test void sparksAreFewAndCanBeOff() {
        List<Boolean> shown = new ArrayList<>();
        boolean[] on = {true};
        PipeFx fx = new PipeFx(() -> on[0], () -> now, (d, out) -> shown.add(out));
        for (int i = 0; i < 50; i++) fx.moved(a, i % 2 == 0);
        assertEquals(PipeFx.PER_TICK, shown.size());
        now++;
        fx.moved(b, true);
        assertEquals(PipeFx.PER_TICK + 1, shown.size());
        on[0] = false;
        now++;
        fx.moved(b, true);
        assertEquals(PipeFx.PER_TICK + 1, shown.size());
    }

    @Test void aViewCountsWhatHangsFromTheNetworksOfAPiece() {
        EndFixture f = new EndFixture();
        f.tubes(1, 3);
        Device out = f.end("extractor", 0, EndFixture.WEST);
        Device in = f.end("inserter", 4, EndFixture.EAST);
        f.grid.activate(device(new Box(9), 2, 0, 1));
        assertEquals(new Pipes.View(3, List.of(out, in), List.of(), List.of(), List.of(), 0, 0, 1), Pipes.view(f.grid, at(2, 0, 0)));
        assertEquals(new Pipes.View(3, List.of(out, in), List.of(), List.of(), List.of(), 0, 0, 1), Pipes.view(f.grid, at(4, 0, 0)));
        f.grid.activate(device(new com.sack.rpgroll.utilities.store.DrawerType(com.sack.rpgroll.utilities.block.TestBlocks.def("d", "{type: drawer, tier: 1, bins: 1, capacity: 2048}"),
                () -> com.sack.rpgroll.utilities.block.BlockLook.of("d"), STACKS, null, d -> { }), 2, 0, -1));
        assertEquals(new Pipes.View(3, List.of(out, in), List.of(), List.of(), List.of(), 0, 1, 1), Pipes.view(f.grid, at(2, 0, 0)), "un cajón no es una máquina");
        assertNull(Pipes.view(f.grid, at(9, 9, 9)));
        Device alone = device(new Box(9), 8, 0, 0);
        f.grid.activate(alone);
        assertNull(Pipes.view(f.grid, alone.pos));
    }

    /** El centro del extremo es 0 y su cofre está en la cara: en la junta misma, los dos bloques tapan el destello. */
    @Test void theSparkIsOutsideBothBlocks() {
        for (int face = 0; face < 6; face++) {
            for (int pick = 0; pick < 3; pick++) {
                double[] at = PipeFx.spot(face, pick);
                int along = face < 2 ? 2 : face < 4 ? 0 : 1;
                int out = 0;
                for (int axis = 0; axis < 3; axis++) if (axis != along && Math.abs(at[axis]) > 0.5) out++;
                assertEquals(1, out, face + " " + pick);
                assertEquals(0.5, Math.abs(at[along]), 0.01, face + " " + pick);
                assertTrue(face > 3 || at[1] >= 0, "de lado, nunca bajo el suelo");
            }
        }
    }
}
