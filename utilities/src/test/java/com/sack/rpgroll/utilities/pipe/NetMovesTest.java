package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.NetMoves;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.index.Withdraw.Why;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lo mismo que hacen los jugadores con una terminal, pero para una pieza. */
class NetMovesTest extends IndexerFixture {
    final Set<BlockPos> closed = new HashSet<>();
    final NetMoves moves = new NetMoves(nets, chests, STACKS);
    final Map<BlockPos, Integer> out = new HashMap<>();

    @BeforeEach void pipes() {
        for (int x = 1; x <= 5; x++) put(PIPE, at(x, 0, 0));
    }

    private Withdraw.Result take(int n, BlockPos... from) {
        return moves.take(indexer, List.of(from), of(STONE, 1), n, p -> !closed.contains(p), (p, k) -> out.merge(p, k, Integer::sum));
    }

    @Test void itTakesFromEachUntilItHasEnough() {
        chest(at(1, 1, 0), of(STONE, 5));
        chest(at(2, 1, 0), of(STONE, 64), of(DIRT, 3));
        nets.forget();

        assertEquals(new Withdraw.Result(20, Why.OK), take(20, at(1, 1, 0), at(2, 1, 0)));
        assertEquals(Map.of(at(1, 1, 0), 5, at(2, 1, 0), 15), out);
        assertEquals(49, chests.count(at(2, 1, 0), s -> STACKS.kind(s).equals("STONE")));
    }

    @Test void notFromOneThatIsNoLongerJoinedNorAllowed() {
        chest(at(1, 1, 0), of(STONE, 5));
        chest(at(9, 1, 0), of(STONE, 5));
        nets.forget();
        closed.add(at(1, 1, 0));

        assertEquals(new Withdraw.Result(0, Why.NO_PERMISSION), take(5, at(1, 1, 0)));
        assertEquals(new Withdraw.Result(0, Why.CUT), take(5, at(9, 1, 0)));
        assertEquals(Map.of(), out);
    }

    @Test void itStoresWhereADepositWould() {
        drawer(at(1, 1, 0), STONE, 1);
        chest(at(2, 1, 0), of(STONE, 1));
        nets.forget();
        NetMoves.Putting p = moves.putting(indexer, at -> !closed.contains(at), s -> List.of(at(2, 1, 0)));

        assertEquals(64, p.put(of(STONE, 64)));
        assertEquals(Set.of(at(1, 1, 0)), p.touched());
        closed.add(at(2, 1, 0));
        assertEquals(0, moves.putting(indexer, at -> !closed.contains(at), s -> List.of()).put(of(DIRT, 9)), "el cajón es de otra cosa y el cofre no se puede tocar");
    }

    // --- Las máquinas de la red ---

    private Device machine(int x, String faces) {
        Device d = put(TANK, at(x, 1, 0));
        d.data.put("faces", faces);
        return d;
    }

    @Test void theMachinesItCanSendToAndCollectFrom() {
        Device in = machine(1, "IIIIII");
        Device out = machine(2, "OOOOOO");
        machine(3, "XXXXXX");
        assertEquals(Set.of(in, out), nets.around(indexer, d -> d.type == TANK));
        assertEquals(Set.of(in), nets.around(indexer, d -> d == in));
    }

    /** Lo que va tiene que poder volver. */
    @Test void notAcrossSomethingOfOneDirection() {
        put(BRIDGE, at(6, 0, 0), EAST);
        put(PIPE, at(7, 0, 0));
        Device far = put(new Box(9), at(7, 1, 0));
        assertEquals(Set.of(), nets.around(indexer, d -> d.type instanceof Box), "va y no vuelve");

        Device b = grid.at(at(6, 0, 0));
        grid.deactivate(b);
        com.sack.rpgroll.utilities.world.Front.set(b, WEST);
        grid.activate(b);
        assertEquals(Set.of(), nets.around(indexer, d -> d.type instanceof Box), "vuelve y no va");

        put(PIPE, at(5, 0, 1));
        put(BRIDGE, at(6, 0, 1), EAST);
        put(PIPE, at(7, 0, 1));
        assertEquals(Set.of(far), nets.around(indexer, d -> d.type instanceof Box), "uno para ir y otro para volver");
    }
}
