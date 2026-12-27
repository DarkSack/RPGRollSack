package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.chest.ChestWorld.Kind;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.machine.Filter;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Lo que ve alguien con el menú abierto. */
class SessionTest extends IndexerFixture {
    final Set<BlockPos> closed = new HashSet<>();
    final Player player = mock(Player.class);
    int asked;
    long nanos;
    final Session session = new Session(player, indexer, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, (p, at) -> {
        asked++;
        nanos += 300;
        return !closed.contains(at);
    }, STACKS, () -> nanos, null);

    private List<String> seen() {
        return session.stock().lines("", Stock.Order.AMOUNT).stream().map(l -> l.total() + " " + STACKS.kind(l.item())).toList();
    }

    @Test void itReadsThemLittleByLittleAndStartsAgain() {
        for (int x = 1; x <= 10; x++) {
            put(PIPE, at(x, 0, 0));
            chest(at(x, 1, 0), of(STONE, 1));
        }
        nets.forget();
        assertFalse(session.step(1_000));
        assertFalse(session.complete());
        assertEquals(List.of(4, 10), List.of(session.read(), session.total()));
        assertEquals(List.of("4 STONE"), seen());
        assertFalse(session.step(1_000));
        assertTrue(session.step(1_000));
        assertTrue(session.complete());
        assertEquals(List.of("10 STONE"), seen());
        assertEquals(10, asked);
        boxes.get(at(3, 1, 0))[0] = of(DIRT, 5);
        boxes.remove(at(4, 1, 0));
        nets.forget();
        assertTrue(session.step(100_000));       // otra vuelta
        assertEquals(List.of("8 STONE", "5 DIRT"), seen());
        assertEquals(10, asked, "a las protecciones se les pregunta una vez por cofre");
        assertTrue(session.complete(), "releer no vuelve a decir que lee");
    }

    @Test void onlyWhatTheyMayUseAndWhatArrives() {
        put(PIPE, at(1, 0, 0));
        Device r = put(RECEIVER, at(2, 0, 0));
        Device s = put(SENDER, at(10, 0, -8));
        put(PIPE, at(11, 0, -8));
        Links.toggle(s, r.id);
        Filter.mark(s, 0, of(IRON_INGOT, 1), ITEMS, STACKS);
        grid.refresh(s);
        chest(at(11, 1, -8), of(IRON_INGOT, 3), of(GOLD_INGOT, 4));
        chest(at(1, 1, 0), of(STONE, 5));
        chest(at(1, -1, 0), of(DIRT, 6));
        closed.add(at(1, -1, 0));
        nets.forget();
        assertTrue(session.step(1_000_000));
        assertEquals(List.of("5 STONE", "3 IRON_INGOT"), seen());
        assertEquals(List.of(at(1, 1, 0), at(11, 1, -8)), session.chests(), "el protegido ni se cuenta");
    }

    @Test void theOneTheyJustTookFromIsReadAgain() {
        put(PIPE, at(1, 0, 0));
        chest(at(1, 1, 0), of(STONE, 5));
        nets.forget();
        session.step(1_000_000);
        boxes.get(at(1, 1, 0))[0] = of(STONE, 2);
        session.reread(List.of(at(1, 1, 0)));
        assertEquals(List.of("2 STONE"), seen());
        kinds.put(at(1, 1, 0), Kind.LOCKED);
        session.reread(List.of(at(1, 1, 0)));
        assertEquals(List.of(), seen());
    }
}
