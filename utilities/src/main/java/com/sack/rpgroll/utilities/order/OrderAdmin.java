package com.sack.rpgroll.utilities.order;

import com.google.gson.Gson;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.command.CommandSender;

/** {@code /rpgu admin orders}: los pedidos de todo el servidor, también los de procesadores sin cargar, y cancelarlos. Solo hilo principal. */
public final class OrderAdmin {
    private static final String CANCEL = "/rpgu admin orders cancel ";
    /** Los que enseña como mucho. */
    static final int SHOWN = 20;
    /** Las letras de su número: las primeras del que ya tiene, para que no cambie de una lista a otra. */
    private static final int SHORT = 8;

    /** @param device su procesador si está cargado, o null */
    private record Found(DeviceRow row, Device device, Order order) {
        String number() { return order.id().toString().substring(0, SHORT); }
    }

    private final LangManager lang;
    private final DeviceRepository repo;
    private final Orders orders;
    private final Supplier<Set<String>> types;
    private final Function<UUID, Optional<Device>> loaded;
    private final Function<UUID, String> nameOf;
    private final Function<String, Component> thing;
    private final Executor main;

    /**
     * @param types  los tipos que son un procesador
     * @param loaded un dispositivo cargado, por su id
     * @param thing  el nombre de lo pedido, por su clave
     */
    public OrderAdmin(LangManager lang, DeviceRepository repo, Orders orders, Supplier<Set<String>> types, Function<UUID, Optional<Device>> loaded,
                      Function<UUID, String> nameOf, Function<String, Component> thing, Executor main) {
        this.lang = lang;
        this.repo = repo;
        this.orders = orders;
        this.types = types;
        this.loaded = loaded;
        this.nameOf = nameOf;
        this.thing = thing;
        this.main = main;
    }

    /** @param a lo que sigue a {@code orders} */
    public void handle(CommandSender s, String[] a) {
        if (a.length == 0) find(s, all -> list(s, all));
        else if (a.length <= 3 && a.length > 1 && a[0].equalsIgnoreCase("cancel")) {
            String number = a[1].toLowerCase(Locale.ROOT);
            boolean confirm = a.length == 3 && a[2].equalsIgnoreCase("confirm");
            find(s, all -> cancel(s, all.stream().filter(f -> f.number().equals(number)).toList(), number, confirm));
        } else lang.send(s, "rpgu.orders.usage");
    }

    private void find(CommandSender s, Consumer<List<Found>> then) {
        repo.placed(types.get()).whenCompleteAsync((rows, ex) -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            List<Found> out = new ArrayList<>();
            for (DeviceRow r : rows) {
                Device d = loaded.apply(r.id()).orElse(null);
                Order o = d != null ? orders.of(d).orElse(null) : saved(r);
                if (o != null) out.add(new Found(r, d, o));
            }
            out.sort(Comparator.comparingLong(f -> f.order().at()));
            then.accept(out);
        }, main);
    }

    private static Order saved(DeviceRow r) {
        Map<?, ?> data = r.dataJson() == null ? null : new Gson().fromJson(r.dataJson(), Map.class);
        return data != null && data.get(Orders.KEY) instanceof String raw ? Order.read(raw) : null;
    }

    private void list(CommandSender s, List<Found> all) {
        lang.send(s, "rpgu.orders.head", "count", all.size());
        for (Found f : all.subList(0, Math.min(SHOWN, all.size()))) {
            Order o = f.order();
            Component line = lang.component("rpgu.orders.line", "number", f.number(), "name", nameOf.apply(o.requester()), "count", UtilitiesItems.number(o.amount()),
                    "item", thing.apply(o.key()), "state", state(f), "x", f.row().pos().x(), "y", f.row().pos().y(), "z", f.row().pos().z(), "world", f.row().pos().world());
            s.sendMessage(line.clickEvent(ClickEvent.suggestCommand(CANCEL + f.number())));
        }
        if (all.size() > SHOWN) lang.send(s, "rpgu.orders.more", "count", all.size() - SHOWN);
    }

    private String state(Found f) {
        if (f.device() == null) return lang.raw("rpgu.orders.away");
        Order o = f.order();
        if (o.why() != Order.Why.NONE) return lang.raw("rpgu.orders.stopped");
        return lang.raw("menu.orders." + (o.cancelled() ? "returning" : o.state().name().toLowerCase(Locale.ROOT)));
    }

    private void cancel(CommandSender s, List<Found> all, String number, boolean confirm) {
        if (all.size() != 1) {
            lang.send(s, "rpgu.orders.unknown", "number", number);
            return;
        }
        Found f = all.getFirst();
        if (f.order().cancelled()) {
            lang.send(s, "rpgu.orders.already", "number", number);
        } else if (!confirm) {
            lang.send(s, "rpgu.orders.confirm", "number", number);
        } else if (f.device() != null) {
            orders.cancel(f.device(), s.getName());
            lang.send(s, "rpgu.orders.cancelled", "number", number);
        } else {
            orders.drop(f.order().id(), s.getName());
            lang.send(s, "rpgu.orders.later", "number", number);
        }
    }
}
