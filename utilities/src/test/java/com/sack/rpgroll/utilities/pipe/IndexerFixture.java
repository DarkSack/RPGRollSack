package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Front;

import java.util.List;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;

/** Un indexador en {@code x = 0} con la red y los cofres de {@link EndFixture}. */
class IndexerFixture extends EndFixture {
    final ChunkIndex index = new ChunkIndex();
    int max = 512;
    final NetChests nets = new NetChests(grid, chests, crossings(world, () -> world.now, index), () -> max, () -> world.now);
    /** En {@code x = 0}; las tuberías, desde {@code x = 1}. */
    final Device indexer = put(INDEXER, at(0, 0, 0));

    Device put(DeviceType t, BlockPos p) {
        Device d = device(t, p, OWNER);
        grid.activate(d);
        index.put(d);
        return d;
    }

    Device put(DeviceType t, BlockPos p, int face) {
        Device d = device(t, p, OWNER);
        Front.set(d, face);
        grid.activate(d);
        index.put(d);
        return d;
    }

    void box(BlockPos p) {
        chest(p);
        nets.forget();
    }

    List<BlockPos> found() { return nets.of(indexer).stream().map(NetChests.Found::chest).toList(); }
}
