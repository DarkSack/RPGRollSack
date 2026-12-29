package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Plan.Step;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class OrderTest {
    private static Order order(int steps) {
        List<Step> all = IntStream.range(0, steps).mapToObj(i -> new Step("way_" + i, 3 + i, List.of("OAK_LOG", "gear"))).toList();
        return Order.of(new UUID(0, 1), new Plan("CHEST", 9, Plan.Verdict.OK, all, Map.of("OAK_LOG", 18L), Map.of(), Map.of(), 0), true, 77);
    }

    @Test void itComesBackAsItWas() {
        Order o = order(500);
        o.got("OAK_LOG", 8);
        o.state(State.WORKING);
        o.made(499, 2);
        Order back = Order.read(o.write());
        assertEquals(o.id(), back.id());
        assertEquals(List.of(new UUID(0, 1), "CHEST", 9L, 77L, State.WORKING, true, false, o.steps(), Map.of("OAK_LOG", 10L)),
                List.of(back.requester(), back.key(), back.amount(), back.at(), back.state(), back.pocket(), back.cancelled(), back.steps(), back.want()));
        assertEquals(2, back.done(499));
        assertEquals(500, back.left(499));
        assertEquals(o.write(), back.write());
    }

    @Test void whatMakesNoSenseIsNotAnOrder() {
        String good = order(1).write();
        for (String bad : List.of("", "{", "7", "null", "{}", "[]", good.replace("\"done\":[0]", "\"done\":[]"), good.replace("GATHERING", "NADA"), good.replace("\"steps\"", "\"pasos\""),
                good.replace("\"want\"", "\"quiere\""))) assertNull(Order.read(bad), bad);
    }

    @Test void howFarItIs() {
        Order o = order(1);
        assertEquals(0, o.progress());
        o.state(State.WORKING);
        o.made(0, 1);
        assertEquals(1 / 3.0, o.progress(), 1e-9);
        o.cancel();
        assertEquals(1, o.progress());
        assertEquals(Map.of(), o.want());
    }
}
