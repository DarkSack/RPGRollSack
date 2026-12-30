package com.sack.rpgroll.utilities.order;

import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Order.Why;

import java.util.UUID;

/** Pedidos ya empezados, para las pruebas de los menús. */
public final class TestOrders {
    private TestOrders() {}

    public static Order of(UUID who, Plan plan, State state, Why why, long... done) {
        Order o = Order.of(who, plan, false, 0);
        if (state != State.GATHERING) o.state(state);
        o.why = why;
        for (int i = 0; i < done.length; i++) o.made(i, done[i]);
        return o;
    }

    public static void at(Order o, String reason, String what, com.sack.rpgroll.utilities.device.BlockPos at) { o.spot = new Order.Spot(reason, what, at); }

    public static Order cancelled(Order o) {
        o.cancel();
        return o;
    }
}
