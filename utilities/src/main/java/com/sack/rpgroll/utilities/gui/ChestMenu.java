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
 * El menú de un cofre mejorado, por páginas ({@link FreeSlots}), con buscador, orden y un botón para guardar lo que ya haya dentro.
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
    private final FreeSlots slots;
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
        this.slots = new FreeSlots(player, device, stacks, tools.saves(), PAGE, this::show);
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
        slots.first = page * PAGE;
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
        setItem(i, slots.draw(i));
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

    private void changed() {
        ((ChestType) device.type).changed(device);
        tools.show().accept(device);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone()) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < PAGE) {
            if (slots.click(event, raw)) {
                changed();
            }
            return;
        }
        if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT) {
            option(raw, event.getClick() == ClickType.LEFT);
        }
    }

    @Override
    public void handleDrag(InventoryDragEvent event) {
        if (!gone() && slots.drag(event, inventory.getSize())) {
            changed();
        }
    }

    /** Mayús en el inventario del jugador: a cualquier página. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && !gone() && slots.shift(event)) {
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
                slots.moved(has[i], in);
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
