package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.Deposit;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.Stock.Line;
import com.sack.rpgroll.utilities.index.Stock.Order;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.ControllerType;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Consumer;

/** El menú del indexador, el del controlador de cajones y el de la terminal: lo que hay entre todos los suyos, y un clic lo saca; en la terminal, también lo guarda. */
public final class IndexerMenu extends InventoryGUI implements DeviceGui, IndexerMenus.Live {
    private static final int PAGE = 45;
    private static final int PREV = 45;
    static final int ORDERS = 46;
    private static final int CHESTS = 47;
    private static final int STORE = 48;
    private static final int SEARCH = 49;
    private static final int ORDER = 50;
    private static final int ACCESS = 51;
    static final int CRAFT = 52;
    private static final int NEXT = 53;
    /** Ticks entre dos vueltas de lectura, y entre dos dibujos mientras lee la primera. */
    private static final int AGAIN = 20;
    private static final int PARTIAL = 10;
    /** Ticks entre dos veces que se mira si aún puede tenerlo abierto. */
    private static final int CHECK = 10;
    /** Cada cuántos ticks se repite un clic que pilló el chunk yéndose o llegando, y hasta cuándo. */
    private static final int RETRY = 5;
    private static final int PATIENCE = 100;

    /** Pide qué buscar sin cerrar el menú. */
    @FunctionalInterface public interface Ask {
        /** @param then en el hilo principal, solo si busca */
        void search(Player player, Device device, String current, Consumer<String> then);
    }

    /** Lo que necesita de su plugin. @param fetch null si no se recuerdan los lejanos; orders, null si no hay pedidos */
    public record Tools(BiFunction<Player, Device, Session> sessions, Withdraw withdraw, Deposit deposit, FarFetch fetch, Stacks stacks, Ask ask,
                        IndexerMenus menus, TerminalAccess rights, PeopleMenu.Tools people, OrderGui.Kit orders) {}

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    /** Por qué ya no puede tenerlo abierto, o null. */
    private final Function<Player, String> gone;
    private final boolean remote;
    private final boolean stows;
    private final Tools tools;
    private final Session session;
    private String query = "";
    private Order order = Order.AMOUNT;
    private int page;
    /** Lo que enseña cada casilla, tal como se dibujó. */
    private List<Line> shown = List.of();
    private long next;
    private long redraw;
    private long check;
    private boolean fetching;
    private long now;
    /** El último clic que no encontró su chunk; null si no hay. Otro clic que tampoco lo encuentre lo sustituye. */
    private Again again;

    private record Again(ItemStack what, int amount, long next, long until) {}

    /** Delante de él. @param device un indexador, una terminal o un controlador de cajones */
    public IndexerMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main, Tools tools) {
        this(player, device, lang, index, trust, main, tools, false, p -> DeviceMenu.invalid(p, device, index, (who, d) -> tools.rights().may(who, d, Right.SEE)));
    }

    /**
     * @param remote si se abre con una inalámbrica
     * @param gone   la clave de por qué ya no puede, o null si puede
     */
    public IndexerMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main, Tools tools,
            boolean remote, Function<Player, String> gone) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(device.type instanceof ControllerType ? "drawer_controller" : TerminalAccess.terminal(device) ? "terminal" : "indexer", lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), 54);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.gone = gone;
        this.remote = remote;
        this.stows = TerminalAccess.terminal(device);
        this.tools = tools;
        this.session = tools.sessions().apply(player, device);
    }

    @Override
    public Device device() {
        return device;
    }

    @Override
    public void open() {
        super.open();
        tools.menus().opened(this);
    }

    @Override
    public void watching(boolean in) {
        if (device.type instanceof IndexerType t) t.watch(device, in);
    }

    /** Lee otro poco; falso si ya no está delante del jugador. */
    @Override
    public boolean tick(long now, long nanos) {
        if (GUIListener.getActiveGUI(player) != this) {
            return false;
        }
        this.now = now;
        if (now >= check) {
            check = now + CHECK;
            if (gone()) {
                return false;
            }
        }
        if (session.arrived()) {
            build();
        }
        if (again != null && now >= again.next()) {
            if (gone()) {
                return false;
            }
            Again a = again;
            again = null;
            take(a.what(), a.amount(), a.until());
        }
        if (now < next) {
            return true;
        }
        if (session.step(nanos)) {
            next = now + AGAIN;
            build();
        } else if (!session.complete() && now >= redraw) {
            redraw = now + PARTIAL;
            build();
        }
        return true;
    }

    private boolean gone() {
        String why = gone.apply(player);
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    /** Si puede seguir usándolo desde donde está, con el menú abierto o no. */
    public static boolean usable(Player p, Device d, ChunkIndex index, BiPredicate<Player, Device> access) {
        return p.isConnected() && DeviceMenu.invalid(p, d, index, access) == null;
    }

    private boolean mine() {
        return device.owner.equals(player.getUniqueId());
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        List<Line> lines = session.stock().lines(query, order);
        page = Math.clamp(page, 0, Math.max(0, (lines.size() - 1) / PAGE));
        shown = lines.stream().skip((long) page * PAGE).limit(PAGE).toList();
        boolean may = may(Right.TAKE);
        for (int i = 0; i < shown.size(); i++) {
            setItem(i, icon(shown.get(i), may));
        }
        if (page > 0) {
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        }
        if ((page + 1) * PAGE < lines.size()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        }
        setItem(CHESTS, chests());
        List<Component> search = new ArrayList<>();
        if (!query.isEmpty()) {
            search.add(lang.component("menu.table.search_current", "query", Component.text(query)));
        }
        search.add(lang.component("menu.table.search_hint"));
        setItem(SEARCH, skin.button(new ItemBuilder(Material.SPYGLASS).setName(lang.component("menu.indexer.search")).setLore(search).build()));
        setItem(ORDER, new ItemBuilder(order == Order.AMOUNT ? Material.HOPPER : Material.NAME_TAG)
                .setName(lang.component(order == Order.AMOUNT ? "menu.indexer.by_amount" : "menu.indexer.by_name"))
                .setLore(List.of(lang.component("menu.filter.mode_hint"))).build());
        if (!remote && AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
        if (orders()) {
            setItem(CRAFT, new ItemBuilder(Material.CRAFTING_TABLE).setName(lang.component("menu.terminal.craft"))
                    .setLore(List.of(lang.component("menu.terminal.craft_hint"))).build());
            setItem(ORDERS, new ItemBuilder(Material.WRITABLE_BOOK).setName(lang.component("menu.terminal.orders"))
                    .setLore(List.of(lang.component("menu.terminal.orders_hint"))).build());
        }
        if (stows && may(Right.PUT)) {
            setItem(STORE, new ItemBuilder(Material.CHEST_MINECART).setName(lang.component("menu.terminal.store"))
                    .setLore(List.of(lang.component("menu.terminal.store_hint"), lang.component("menu.terminal.put_hint"))).build());
        }
    }

    /** Si desde aquí se puede pedir ahora. */
    private boolean orders() {
        return stows && tools.orders() != null && may(Right.ORDER) && !tools.orders().orders().processors(device).isEmpty();
    }

    private OrderGui.Place place() {
        return new OrderGui.Place(player, device, lang, session, tools.orders(), gone, this::reopen);
    }

    private boolean may(Right r) {
        return tools.rights().may(player, device, r);
    }

    /** El objeto de verdad: el cliente pone su nombre en el idioma del jugador. */
    private ItemStack icon(Line l, boolean may) {
        ItemStack icon = tools.stacks().withAmount(l.item(), (int) Math.min(l.total(), tools.stacks().maxStack(l.item())));
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = new ArrayList<>();
        if (meta.hasLore() && meta.lore() != null) {
            lore.addAll(meta.lore());
        }
        lore.add(lang.component("menu.indexer.total", "count", UtilitiesItems.number(l.total())));
        lore.add(lang.component("menu.indexer.in", "count", l.chests()));
        if (l.far() > 0) {
            lore.add(lang.component("menu.indexer.far", "count", UtilitiesItems.number(l.far()), "ago", IndexerChestsMenu.ago(lang, session.seenAt(l.item()))));
        }
        if (may) {
            lore.add(lang.component("menu.indexer.take_hint"));
            lore.add(lang.component("menu.indexer.take_more"));
        }
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack chests() {
        if (!session.complete()) {
            return new ItemBuilder(Material.CHEST).setName(lang.component("menu.indexer.reading", "read", session.read(), "total", session.total()))
                    .setLore(List.of()).build();
        }
        if (fetching || again != null) {
            return new ItemBuilder(Material.ENDER_PEARL).setName(lang.component("menu.indexer.fetching"))
                    .setLore(List.of(lang.component("menu.indexer.fetching_hint"))).build();
        }
        List<Component> lore = new ArrayList<>();
        int left = session.left();
        if (left > 0) {
            lore.add(lang.component("menu.indexer.left", "count", left));
        }
        if (session.farChests() > 0) {
            lore.add(lang.component("menu.indexer.far_chests", "count", session.farChests()));
        }
        int dark = session.dark();
        if (dark > 0) {
            lore.add(lang.component("menu.terminal.dark", "count", dark));
        }
        if (mine()) {
            lore.add(lang.component("menu.indexer.chests_hint"));
        }
        return new ItemBuilder(Material.CHEST).setName(lang.component(device.type instanceof ControllerType ? "menu.indexer.pieces" : "menu.indexer.chests", "count", session.chests().size())).setLore(lore).build();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone()) {
            return;
        }
        ClickType click = event.getClick();
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < shown.size()) {
            switch (click) {
                case LEFT -> take(shown.get(raw).item(), tools.stacks().maxStack(shown.get(raw).item()));
                case RIGHT -> take(shown.get(raw).item(), 1);
                case SHIFT_LEFT, SHIFT_RIGHT -> take(shown.get(raw).item(), Integer.MAX_VALUE);
                default -> { }
            }
            return;
        }
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        switch (raw) {
            case PREV -> page--; // build recorta la página si no existe
            case NEXT -> page++;
            case STORE -> {
                if (stows && may(Right.PUT)) {
                    stored(tools.deposit().all(player, device, session.stock()::holding));
                }
                return;
            }
            case CRAFT -> {
                if (orders()) new CraftablesMenu(place()).open();
                return;
            }
            case ORDERS -> {
                if (orders()) new OrdersMenu(place()).open();
                return;
            }
            case ORDER -> order = order == Order.AMOUNT ? Order.NAME : Order.AMOUNT;
            case SEARCH -> {
                if (click == ClickType.LEFT) {
                    tools.ask().search(player, device, query, text -> {
                        search(text.trim());
                        if (GUIListener.getActiveGUI(player) != this) {
                            reopen();
                        } else if (!gone()) {
                            build();
                        }
                    });
                    return;
                }
                search("");
            }
            case CHESTS -> {
                if (mine()) {
                    new IndexerChestsMenu(player, device, lang, session, this::reopen).open();
                }
                return;
            }
            case ACCESS -> {
                if (!remote && AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main, this::reopen, stows ? tools.people() : null).open();
                }
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }

    /** En una terminal, un clic en lo suyo lo guarda: el izquierdo la pila, el derecho uno. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!stows) {
            super.handlePlayerInventoryClick(event);
            return;
        }
        event.setCancelled(true);
        ClickType c = event.getClick();
        if (c != ClickType.LEFT && c != ClickType.RIGHT || gone()) {
            return;
        }
        stored(tools.deposit().put(player, device, event.getSlot(), c == ClickType.LEFT ? Integer.MAX_VALUE : 1, session.stock()::holding));
    }

    private void stored(Deposit.Result r) {
        session.reread(r.touched());
        if (r.why() == Deposit.Why.FULL) {
            lang.send(player, "menu.terminal.why.full", "count", r.left());
        } else if (r.why() != Deposit.Why.OK) {
            lang.send(player, "menu.terminal.why." + r.why().name().toLowerCase(Locale.ROOT));
        }
        build();
    }

    private void search(String text) {
        query = text;
        page = 0;
    }

    private void take(ItemStack what, int amount) {
        take(what, amount, 0);
    }

    /** @param until hasta cuándo se repite; 0 si es el clic */
    private void take(ItemStack what, int amount, long until) {
        Stock stock = session.stock();
        List<BlockPos> from = stock.holding(what).stream().filter(p -> !stock.far(p)).toList();
        Withdraw.Result r = tools.withdraw().take(player, device, from, what, amount);
        // Solo de los que pudo salir: releerlos todos en un clic se notaría. Los demás se leen antes de un segundo.
        List<BlockPos> touched = new ArrayList<>();
        long left = Math.max(1, r.moved());
        for (BlockPos p : from) {
            if (left <= 0) {
                break;
            }
            touched.add(p);
            left -= stock.amount(p, what);
        }
        session.reread(touched);
        List<Far> far = r.why() == Withdraw.Why.FULL || r.moved() == amount || tools.fetch() == null ? List.of() : session.far(what);
        if (far.isEmpty()) {
            // Al repetir puede no estar ni cerca ni lejos todavía: lo recordado llega de la base.
            boolean away = r.why() == Withdraw.Why.WAITING || until > 0 && r.why() == Withdraw.Why.GONE;
            if (away && (until == 0 || now < until)) {
                again = new Again(what, amount, now + RETRY, until == 0 ? now + PATIENCE : until);
                next = 0; // que se entere ya de que no está
            } else {
                say(away ? Withdraw.Why.WAITING.name() : r.why().name());
            }
        } else if (!fetching) {
            fetching = true; // de los lejanos, solo lo que falte
            tools.fetch().fetch(player, device, far, what, amount == Integer.MAX_VALUE ? amount : amount - r.moved(), this::fetched);
        } else {
            say(FarFetch.Why.BUSY.name());
        }
        build();
    }

    private void fetched(FarFetch.Result r) {
        fetching = false;
        say(r.why().name());
        session.refresh();
        if (GUIListener.getActiveGUI(player) == this) {
            build();
        }
    }

    private void say(String why) {
        if (!why.equals("OK")) {
            lang.send(player, "menu.indexer.why." + why.toLowerCase(Locale.ROOT));
        }
    }

    /** Vuelve desde la búsqueda o desde otro menú, quizá mucho después: se comprueba todo otra vez. Ver {@link TableMenu}. */
    private void reopen() {
        if (player.isConnected() && GUIListener.getActiveGUI(player) != this && (remote || DeviceMenu.inReach(player, device.pos)) && !gone()) {
            open();
        }
    }
}
