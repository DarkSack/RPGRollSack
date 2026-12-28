package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.Pockets;
import com.sack.rpgroll.utilities.store.StorePriority;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * El menú de un cofre mejorado, por páginas. Lo que manda es el inventario del dispositivo: cada clic se resuelve aquí contra él, y si
 * la casilla ya no es la que veía el jugador (otro la tocó, o una tubería), solo se le repinta.
 */
public final class ChestMenu extends InventoryGUI implements DeviceGui {
    static final int PAGE = 45;
    static final int PREV = 45;
    static final int PRIORITY = 46;
    static final int SEARCH = 47;
    static final int SORT = 48;
    static final int INFO = 49;
    static final int STOW = 50;
    static final int ACCESS = 51;
    static final int NEXT = 53;
    private static final int HOTBAR = 9;

    /**
     * Lo que necesita de su plugin.
     *
     * @param text por lo que se busca y se ordena, en el idioma del jugador
     * @param show repinta los menús abiertos de ese cofre
     */
    public record Tools(Stacks stacks, PlayerSaves saves, IndexerMenu.Ask ask, Function<ItemStack, String> text, Consumer<Device> show) {}

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final Tools tools;
    private final Stacks stacks;
    /** Lo que ve en cada casilla. */
    private final ItemStack[] shown = new ItemStack[PAGE];
    private int page;
    private String query = "";
    /** El hueco del último hallazgo; -1 si nada. */
    private int found = -1;

    /** @param device uno de tipo {@link ChestType} */
    public ChestMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main,
            BiPredicate<Player, Device> access, Tools tools) {
        super(player, MenuSkin.get(MainMenu.MODULE).title("chest", lang.component("menu.machine.title",
                "type", UtilitiesItems.typeName(lang, device.type.id()))), PAGE + 9);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.tools = tools;
        this.stacks = tools.stacks();
    }

    @Override
    public Device device() {
        return device;
    }

    private int pages() {
        return (device.inventory.size() + PAGE - 1) / PAGE;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        refresh();
        if (page > 0) {
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        }
        if (page + 1 < pages()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        }
        setItem(PRIORITY, DrawerMenu.priorityItem(lang, StorePriority.of(device)));
        List<Component> search = new ArrayList<>();
        if (!query.isEmpty()) {
            search.add(lang.component("menu.table.search_current", "query", Component.text(query)));
            search.add(found < 0 ? lang.component("menu.chest.not_found")
                    : lang.component("menu.chest.found", "slot", found % PAGE + 1, "page", found / PAGE + 1));
        }
        search.add(lang.component("menu.chest.search_hint"));
        setItem(SEARCH, skin.button(new ItemBuilder(Material.SPYGLASS).setName(lang.component("menu.chest.search")).setLore(search).build()));
        setItem(SORT, skin.button(button(Material.HOPPER, "sort")));
        setItem(STOW, skin.button(button(Material.CHEST_MINECART, "stow")));
        if (AccessMenu.canChange(player, device)) {
            setItem(ACCESS, AccessMenu.button(lang, device));
        }
    }

    private ItemStack button(Material icon, String key) {
        return new ItemBuilder(icon).setName(lang.component("menu.chest." + key)).setLore(List.of(lang.component("menu.chest." + key + "_hint"))).build();
    }

    /** Lo de su página y cuánto lleva lleno, al día. */
    public void refresh() {
        for (int i = 0; i < PAGE; i++) {
            show(i);
        }
        int full = 0;
        for (int i = 0; i < device.inventory.size(); i++) {
            if (!stacks.empty(device.inventory.get(i))) {
                full++;
            }
        }
        setItem(INFO, new ItemBuilder(Material.BOOK).setName(lang.component("menu.chest.page", "page", page + 1, "pages", pages()))
                .setLore(List.of(lang.component("menu.chest.used", "used", full, "size", device.inventory.size()))).build());
    }

    private void show(int i) {
        int slot = page * PAGE + i;
        shown[i] = slot < device.inventory.size() ? device.inventory.get(slot) : stacks.air();
        setItem(i, shown[i]);
    }

    /** Lo que cambió una tubería. */
    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            refresh();
        }
    }

    private boolean gone() {
        String why = DeviceMenu.invalid(player, device, index, access);
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    /** Si esa casilla sigue como la ve; si no, se la repinta. */
    private boolean fresh(int i) {
        ItemStack now = device.inventory.get(page * PAGE + i);
        ItemStack saw = shown[i];
        boolean same = stacks.empty(now) ? stacks.empty(saw)
                : !stacks.empty(saw) && now.getAmount() == saw.getAmount() && stacks.similar(now, saw);
        if (!same) {
            show(i);
        }
        return same;
    }

    private void changed() {
        ((ChestType) device.type).changed(device);
        tools.show().accept(device);
    }

    private void moved(ItemStack what, int signed) {
        tools.saves().moved(player, device, what, signed);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone()) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < PAGE) {
            if (page * PAGE + raw < device.inventory.size() && fresh(raw) && content(event, page * PAGE + raw)) {
                changed();
            }
            return;
        }
        if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT) {
            option(raw, event.getClick() == ClickType.LEFT);
        }
    }

    /** Como en un cofre; dice si algo cambió. */
    private boolean content(InventoryClickEvent event, int slot) {
        ItemStack here = device.inventory.get(slot);
        return switch (event.getClick()) {
            case LEFT, RIGHT -> cursor(slot, here, event.getCursor(), event.getClick() == ClickType.LEFT);
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                int n = stacks.empty(here) ? 0 : Math.min(here.getAmount(), Pockets.room(player, here, stacks));
                if (n == 0) {
                    yield false;
                }
                device.inventory.extract(slot, n, false);
                Pockets.give(player, here, n, stacks);
                moved(here, -n);
                yield true;
            }
            case NUMBER_KEY -> {
                ItemStack mine = player.getInventory().getItem(event.getHotbarButton());
                if (stacks.empty(here) && stacks.empty(mine)) {
                    yield false;
                }
                device.inventory.set(slot, mine);
                player.getInventory().setItem(event.getHotbarButton(), stacks.empty(here) ? null : here);
                swapped(here, mine);
                yield true;
            }
            default -> false;
        };
    }

    private void swapped(ItemStack out, ItemStack in) {
        if (!stacks.empty(out)) {
            moved(out, -out.getAmount());
        }
        if (!stacks.empty(in)) {
            moved(in, in.getAmount());
        }
    }

    private boolean cursor(int slot, ItemStack here, ItemStack cursor, boolean left) {
        if (stacks.empty(cursor)) {
            if (stacks.empty(here)) {
                return false;
            }
            ItemStack got = device.inventory.extract(slot, left ? here.getAmount() : (here.getAmount() + 1) / 2, false);
            player.setItemOnCursor(got);
            moved(got, -got.getAmount());
            return true;
        }
        int max = stacks.maxStack(cursor);
        boolean empty = stacks.empty(here);
        if (!empty && !stacks.similar(here, cursor)) {
            if (cursor.getAmount() > max) {
                return false;
            }
            device.inventory.set(slot, cursor);
            player.setItemOnCursor(here);
            swapped(here, cursor);
            return true;
        }
        int there = empty ? 0 : here.getAmount();
        int n = Math.min(left ? cursor.getAmount() : 1, max - there);
        if (n <= 0) {
            return false;
        }
        device.inventory.set(slot, stacks.withAmount(cursor, there + n));
        player.setItemOnCursor(n == cursor.getAmount() ? null : stacks.withAmount(cursor, cursor.getAmount() - n));
        moved(cursor, n);
        return true;
    }

    /**
     * El reparto ya lo calculó el juego, también lo que queda en el cursor: aquí se apunta lo que cae en el cofre y se deja pasar. Si
     * toca algo que no es un hueco o que cambió, sigue cancelado.
     */
    @Override
    public void handleDrag(InventoryDragEvent event) {
        if (gone()) {
            return;
        }
        boolean ok = true;
        for (int raw : event.getNewItems().keySet()) {
            ok &= raw >= inventory.getSize() || raw < PAGE && page * PAGE + raw < device.inventory.size() && fresh(raw);
        }
        if (!ok) {
            return;
        }
        event.setCancelled(false);
        event.getNewItems().forEach((raw, now) -> {
            if (raw < PAGE) {
                int slot = page * PAGE + raw;
                int before = device.inventory.get(slot).getAmount();
                device.inventory.set(slot, now);
                moved(now, now.getAmount() - before);
            }
        });
        changed();
    }

    /** Mayús en el inventario del jugador: a cualquier página. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        ItemStack stack = event.getCurrentItem();
        if (SlotClicks.own(event) || event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY || stacks.empty(stack) || gone()) {
            return;
        }
        int in = device.inventory.insert(stack, false);
        if (in > 0) {
            event.setCurrentItem(in == stack.getAmount() ? null : stacks.withAmount(stack, stack.getAmount() - in));
            moved(stack, in);
            changed();
        }
    }

    private void option(int raw, boolean left) {
        switch (raw) {
            case PREV -> page = Math.max(0, page - 1);
            case NEXT -> page = Math.min(pages() - 1, page + 1);
            case PRIORITY -> StorePriority.cycle(device);
            case SEARCH -> {
                if (left) {
                    tools.ask().search(player, device, query, this::searched);
                    return;
                }
                next();
            }
            case SORT -> {
                sort();
                return;
            }
            case STOW -> {
                stow();
                return;
            }
            case ACCESS -> {
                if (AccessMenu.canChange(player, device)) {
                    new AccessMenu(player, device, lang, index, trust, main, this::reopen).open();
                }
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }

    private void reopen() {
        new ChestMenu(player, device, lang, index, trust, main, access, tools).open();
    }

    private void searched(String text) {
        if (gone()) {
            return;
        }
        ChestMenu to = this;
        if (com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(player) != this) { // la ventana de buscar cerró este menú
            to = new ChestMenu(player, device, lang, index, trust, main, access, tools);
            to.open();
        }
        to.query = text.trim();
        to.found = -1;
        to.next();
        to.build();
    }

    /** Salta al siguiente hueco que lo tenga, dando la vuelta. */
    private void next() {
        if (query.isEmpty()) {
            return;
        }
        String q = query.toLowerCase(Locale.ROOT);
        int size = device.inventory.size();
        for (int i = 1; i <= size; i++) {
            int slot = Math.floorMod(found + i, size);
            ItemStack s = device.inventory.get(slot);
            if (!stacks.empty(s) && tools.text().apply(s).toLowerCase(Locale.ROOT).contains(q)) {
                found = slot;
                page = slot / PAGE;
                return;
            }
        }
        found = -1;
    }

    /** Junta las pilas y las pone por nombre, sin huecos en medio. */
    private void sort() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < device.inventory.size(); i++) {
            ItemStack s = device.inventory.get(i);
            if (!stacks.empty(s)) {
                all.add(s);
            }
        }
        record Named(ItemStack item, String text) {}
        all = all.stream().map(s -> new Named(s, tools.text().apply(s)))
                .sorted(Comparator.comparing(Named::text).thenComparing(n -> -n.item().getAmount())).map(Named::item).toList();
        if (device.inventory.rearrange(all)) {
            changed();
        }
    }

    /** Guarda lo que lleva y ya está dentro, menos la barra. */
    private void stow() {
        ItemStack[] has = player.getInventory().getStorageContents();
        int all = 0;
        for (int i = HOTBAR; i < has.length; i++) {
            if (stacks.empty(has[i]) || !((ChestType) device.type).holds(device, has[i])) {
                continue;
            }
            int in = device.inventory.insert(has[i], false);
            if (in > 0) {
                player.getInventory().setItem(i, in == has[i].getAmount() ? null : stacks.withAmount(has[i], has[i].getAmount() - in));
                moved(has[i], in);
                all += in;
            }
        }
        if (all > 0) {
            changed();
        }
        Component said = all > 0 ? lang.component("device.drawer.stowed", "count", UtilitiesItems.number(all)) : lang.component("menu.chest.nothing_stowed");
        player.sendActionBar(said);
    }
}
