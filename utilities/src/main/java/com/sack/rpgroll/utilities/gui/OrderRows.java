package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Cómo se cuenta un pedido, igual en su procesador y en la lista de la terminal. */
final class OrderRows {
    private OrderRows() {}

    static List<Component> about(LangManager lang, OrderGui.Kit kit, Order o) {
        List<Component> out = new ArrayList<>();
        out.add(lang.component("menu.orders.who", "name", DeviceMenu.nameOf(o.requester())));
        out.add(lang.component("menu.orders.state", "state", lang.raw("menu.orders." + (o.cancelled() ? "returning" : o.state().name().toLowerCase(Locale.ROOT)))));
        if (o.state() == Order.State.WORKING) out.add(lang.component("menu.orders.progress", "percent", (int) (o.progress() * 100)));
        if (o.why() != Why.NONE) stopped(lang, kit, o, out);
        return out;
    }

    /** Por qué está parado y, si es por una máquina, cuál y dónde. */
    private static void stopped(LangManager lang, OrderGui.Kit kit, Order o, List<Component> out) {
        Order.Spot s = o.spot();
        String key = "menu.orders.why." + o.why().name().toLowerCase(Locale.ROOT);
        if (s == null) {
            out.add(lang.component(key));
            return;
        }
        String what = s.what().isEmpty() ? "" : o.why() == Why.LIQUID ? kit.fluid().apply(s.what()) : UtilitiesItems.typeName(lang, s.what());
        out.add(lang.component(s.reason().isEmpty() ? key : key + "_" + s.reason(), "what", what));
        if (s.at() != null) out.add(lang.component("menu.orders.where", "x", s.at().x(), "y", s.at().y(), "z", s.at().z()));
    }
}
