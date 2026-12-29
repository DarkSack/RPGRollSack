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
    final com.sack.rpgroll.utilities.store.DrawerWall wall = new com.sack.rpgroll.utilities.store.DrawerWall(index, (a, b) -> a.owner.equals(b.owner), () -> world.now);
    final com.sack.rpgroll.utilities.store.ControllerType CONTROLLER = new com.sack.rpgroll.utilities.store.ControllerType(
            com.sack.rpgroll.utilities.block.TestBlocks.def("c", "{type: drawer_controller, tier: 2}"), () -> com.sack.rpgroll.utilities.block.BlockLook.of("c"), wall, STACKS);
    final NetChests nets = new NetChests(grid, chests, crossings(world, () -> world.now, index), wall, () -> max, () -> world.now);
    static final IndexerType TERMINAL = new IndexerType(com.sack.rpgroll.utilities.block.TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"),
            () -> com.sack.rpgroll.utilities.block.BlockLook.of("terminal_storage"));

    /** Todos pueden usarlo todo, salvo los contenedores que se digan. */
    com.sack.rpgroll.utilities.index.TerminalAccess rights(java.util.function.BiPredicate<org.bukkit.entity.Player, BlockPos> mayUse) {
        return new com.sack.rpgroll.utilities.index.TerminalAccess((p, d) -> true, mayUse, index);
    }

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

    /** Un cajón que además está en el índice, para la pared de un controlador. */
    Device piece(BlockPos p, org.bukkit.Material m, int n) {
        Device d = drawer(p, m, n);
        index.put(d);
        wall.changed();
        nets.forget();
        return d;
    }

    List<BlockPos> found() { return nets.of(indexer).stream().map(NetChests.Found::chest).toList(); }
}
