package com.sack.rpgroll.utilities.gui;

import java.util.function.BiConsumer;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.order.Asks;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.Plan.Step;
import com.sack.rpgroll.utilities.order.Plan.Verdict;
import com.sack.rpgroll.utilities.order.Way;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Lo que gastaría y haría un pedido, antes de empezarlo. */
final class PlanMenu extends OrderGui {
    static final String ID = "plan";
    private static final int PAGE = 45;
    private static final int PREV = 45;
    static final int BACK = 46;
    static final int POCKET = 47;
    static final int LESS = 48;
    static final int START = 49;
    static final int AMOUNT = 50;
    static final int FORGET = 51;
    static final int INFO = 52;
    private static final int NEXT = 53;

    private enum Kind { MISSING, SPENDS, MAKES, SPARE }

    private record Row(Kind kind, String key, long amount, Way way) {}

    private final String key;
    /** El procesador con un pedido parado al que se le vuelve a pedir lo que falta, o null si es uno nuevo; {@code order}, el suyo. */
    private final Device stuck;
    private final Order order;
    private long amount;
    private boolean pocket;
    /** Null mientras se calcula. */
    private Plan plan;
    private Map<String, Long> stock = Map.of();
    private List<Row> rows = List.of();
    private int page;

    PlanMenu(Place at, String key, long amount) {
        super(at, ID, at.lang().component("menu.plan.title"), 54);
        this.key = key;
        this.amount = amount;
        this.stuck = null;
        this.order = null;
    }

    /** Lo que le falta a un pedido parado: la cantidad ya no se elige. */
    PlanMenu(Place at, Device stuck, Order order) {
        super(at, ID, at.lang().component("menu.plan.again_title"), 54);
        this.key = order.key();
        this.amount = at.kit().orders().rest(stuck, order);
        this.stuck = stuck;
        this.order = order;
    }

    /** Si ya no es ese pedido o ya no está parado. */
    private boolean over() { return stuck != null && (kit.orders().of(stuck).orElse(null) != order || !kit.orders().stuck(stuck)); }

    private void ask(BiConsumer<Plan, Map<String, Long>> then) {
        if (stuck == null) {
            kit.asks().plan(player, terminal, session, key, amount, then);
            return;
        }
        amount = kit.orders().rest(stuck, order);
        kit.asks().again(player, terminal, session, stuck, order, then);
    }

    @Override
    public void open() {
        super.open();
        if (plan == null) calculate();
    }

    private void calculate() {
        plan = null;
        rows = List.of();
        if (showing()) build();
        if (over()) {
            lang.send(player, "menu.plan.why.over");
            at.back().run();
            return;
        }
        ask((p, had) -> {
            if (showing()) show(p, had);
        });
    }

    private void show(Plan p, Map<String, Long> had) {
        plan = p;
        stock = had;
        List<Row> out = new ArrayList<>();
        sorted(p.missing()).forEach(e -> out.add(new Row(Kind.MISSING, e.getKey(), e.getValue(), null)));
        sorted(p.spends()).forEach(e -> out.add(new Row(Kind.SPENDS, e.getKey(), e.getValue(), null)));
        for (Step s : p.steps()) {
            Way w = kit.ways().get().byId(s.way()).orElse(null);
            if (w == null) continue; // se acaba de recargar
            String made = w.gives().containsKey(key) ? key : main(w);
            out.add(new Row(Kind.MAKES, made, s.times() * w.gives().get(made), w));
        }
        sorted(p.spare()).forEach(e -> out.add(new Row(Kind.SPARE, e.getKey(), e.getValue(), null)));
        rows = List.copyOf(out);
        build();
    }

    private static List<Map.Entry<String, Long>> sorted(Map<String, Long> all) {
        return all.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
    }

    /** Lo que se busca con esa manera, y no el cubo que sobra. */
    static String main(Way w) {
        return w.gives().keySet().stream().filter(k -> !k.equals("BUCKET") && !k.equals("GLASS_BOTTLE")).sorted().findFirst().orElse(w.gives().keySet().iterator().next());
    }

    @Override
    public void build() {
        fill(PAGE);
        page = Math.clamp(page, 0, Math.max(0, (rows.size() - 1) / PAGE));
        Set<String> banned = Asks.banned(terminal);
        for (int i = 0; i < PAGE && page * PAGE + i < rows.size(); i++) setItem(i, icon(rows.get(page * PAGE + i), banned));
        if (page > 0) setItem(PREV, arrow("menu.table.prev"));
        if ((page + 1) * PAGE < rows.size()) setItem(NEXT, arrow("menu.table.next"));
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.back")).build());
        setItem(AMOUNT, thing(key, amount, stuck != null ? List.of(lang.component("menu.plan.rest", "count", UtilitiesItems.number(amount)))
                : List.of(lang.component("menu.plan.amount", "count", UtilitiesItems.number(amount)), lang.component("menu.plan.amount_hint"))));
        if (stuck == null && kit.rights().may(player, terminal, Right.TAKE)) setItem(POCKET, button(pocket ? Material.PLAYER_HEAD : Material.CHEST, pocket ? "menu.plan.pocket" : "menu.plan.store"));
        if (!banned.isEmpty() || !Asks.preferred(terminal).isEmpty()) {
            setItem(FORGET, button(Material.MILK_BUCKET, "menu.plan.forget", "count", banned.size() + Asks.preferred(terminal).size()));
        }
        setItem(START, start());
        if (plan == null) return;
        if (stuck == null && plan.verdict() == Verdict.MISSING) setItem(LESS, button(Material.HOPPER, "menu.plan.less"));
        if (!plan.steps().isEmpty()) {
            List<Component> about = new ArrayList<>(List.of(
                    lang.component("menu.plan.time", "time", time(plan.seconds(kit.ways().get(), s -> kit.orders().speed(terminal, s), kit.perSecond().getAsInt()))),
                    lang.component("menu.plan.energy", "count", UtilitiesItems.number(plan.energy() + own()))));
            setItem(INFO, new ItemBuilder(Material.CLOCK).setName(lang.component("menu.plan.info")).setLore(about).build());
        }
    }

    /** Lo que gasta el procesador en lo del juego, que no está en sus recetas. */
    private long own() {
        long n = 0;
        for (Step s : plan.steps()) if (kit.ways().get().byId(s.way()).filter(w -> !w.grid().isEmpty()).isPresent()) n += s.times();
        return n * kit.orders().craftEnergy();
    }

    private ItemStack start() {
        if (plan == null) return button(Material.CLOCK, "menu.plan.calculating");
        return switch (plan.verdict()) {
            case OK -> button(Material.LIME_DYE, stuck == null ? "menu.plan.start" : "menu.plan.again");
            case MISSING -> button(Material.RED_DYE, "menu.plan.missing");
            case CANNOT -> button(Material.BARRIER, "menu.plan.cannot");
            case TOO_BIG -> button(Material.BARRIER, "menu.plan.too_big");
        };
    }

    private ItemStack icon(Row r, Set<String> banned) {
        List<Component> lore = new ArrayList<>();
        String n = UtilitiesItems.number(r.amount());
        switch (r.kind()) {
            case MISSING -> {
                lore.add(lang.component("menu.plan.row.missing", "count", n));
                if (banned.contains(r.key())) lore.add(lang.component("menu.plan.unban_hint"));
            }
            case SPENDS -> {
                lore.add(lang.component("menu.plan.row.spends", "count", n));
                lore.add(lang.component("menu.plan.row.after", "count", UtilitiesItems.number(stock.getOrDefault(r.key(), 0L) - r.amount())));
                lore.add(lang.component("menu.plan.ban_hint"));
            }
            case MAKES -> {
                lore.add(lang.component("menu.plan.row.makes", "count", n));
                lore.add(lang.component("menu.plan.row.where", "where", WaysMenu.where(lang, r.way())));
                if (r.way().id().equals(Asks.preferred(terminal).get(r.key()))) lore.add(lang.component("menu.plan.preferred"));
                lore.add(lang.component("menu.plan.ways_hint"));
            }
            case SPARE -> lore.add(lang.component("menu.plan.row.spare", "count", n));
        }
        return thing(r.key(), r.amount(), lore);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (gone() || click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < PAGE) {
            if (page * PAGE + raw < rows.size()) row(rows.get(page * PAGE + raw), click);
            return;
        }
        switch (raw) {
            case PREV -> page--;
            case NEXT -> page++;
            case BACK -> {
                at.back().run();
                return;
            }
            case POCKET -> pocket = stuck == null && !pocket && kit.rights().may(player, terminal, Right.TAKE);
            case AMOUNT -> {
                if (stuck != null) return;
                CraftablesMenu.amount(this, key, n -> {
                    amount = n;
                    plan = null;
                    if (showing()) calculate(); else open();
                });
                return;
            }
            case FORGET -> {
                Asks.forget(terminal);
                calculate();
                return;
            }
            case LESS -> {
                less();
                return;
            }
            case START -> {
                begin();
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }

    private void row(Row r, ClickType click) {
        if (r.kind() == Kind.MAKES && click == ClickType.LEFT) {
            new WaysMenu(at.back(this::again), r.key(), way -> {
                if (!Asks.prefer(terminal, r.key(), way)) lang.send(player, "menu.plan.why.many");
                plan = null;
                open();
            }).open();
        } else if (click == ClickType.RIGHT && (r.kind() == Kind.SPENDS || r.kind() == Kind.MISSING && Asks.banned(terminal).contains(r.key()))) {
            if (!Asks.ban(terminal, r.key(), r.kind() == Kind.SPENDS)) lang.send(player, "menu.plan.why.many");
            calculate();
        }
    }

    private void less() {
        if (stuck != null || plan == null || plan.verdict() != Verdict.MISSING) return;
        plan = null;
        build();
        kit.asks().most(player, terminal, session, key, amount, (n, had) -> {
            if (!showing()) return;
            if (n == 0) lang.send(player, "menu.plan.why.none");
            else amount = n;
            calculate();
        });
    }

    /** Vuelve a calcular con lo de ahora: si sale otra cosa, la enseña en vez de empezar. */
    private void begin() {
        Plan seen = plan;
        if (seen == null || seen.verdict() != Verdict.OK) return;
        plan = null; // un segundo clic no hace nada
        build();
        if (over()) {
            calculate(); // lo dice y vuelve
            return;
        }
        ask((now, had) -> {
            if (!showing() || gone()) return;
            if (!now.spends().equals(seen.spends()) || !now.steps().equals(seen.steps())) {
                lang.send(player, "menu.plan.why.changed");
                show(now, had);
                return;
            }
            Orders.Did did = stuck == null ? kit.orders().start(player, terminal, session, now, pocket)
                    : over() ? Orders.Did.NO_PERMISSION : kit.orders().again(player, terminal, session, stuck, now);
            if (did != Orders.Did.OK) {
                lang.send(player, "menu.plan.why." + did.name().toLowerCase(Locale.ROOT));
                show(now, had);
                return;
            }
            lang.send(player, "menu.plan.started", "count", UtilitiesItems.number(amount), "item", name(kit, key));
            at.back().run();
        });
    }
}
