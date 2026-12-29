package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.order.Order.Why;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Cómo se cuenta un pedido, igual en su procesador y en la lista de la terminal. */
final class OrderRows {
    private OrderRows() {}

    static List<Component> about(LangManager lang, Order o) {
        List<Component> out = new ArrayList<>();
        out.add(lang.component("menu.orders.who", "name", DeviceMenu.nameOf(o.requester())));
        out.add(lang.component("menu.orders.state", "state", lang.raw("menu.orders." + (o.cancelled() ? "returning" : o.state().name().toLowerCase(Locale.ROOT)))));
        if (o.state() == Order.State.WORKING) out.add(lang.component("menu.orders.progress", "percent", (int) (o.progress() * 100)));
        if (o.why() != Why.NONE) out.add(lang.component("menu.orders.why." + o.why().name().toLowerCase(Locale.ROOT)));
        return out;
    }
}
