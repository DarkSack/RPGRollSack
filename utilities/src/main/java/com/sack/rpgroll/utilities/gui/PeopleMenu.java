package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** La lista de personas de una terminal: una por fila, con lo que puede cada una. Solo para su dueño o un administrador. */
public final class PeopleMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "people";
    static final int ROWS = 5;
    /** En cada fila: quién, sus cuatro permisos y quitarla. */
    static final int HEAD = 1;
    static final int RIGHTS = 3;
    static final int REMOVE = 7;
    private static final int PREV = 45;
    private static final int BACK = 46;
    static final int ADD = 49;
    private static final int NEXT = 53;

    /** @param find por su nombre a alguien que ya entró al servidor; null si no hay nadie */
    public record Tools(TextDialog.Ask ask, Function<String, UUID> find) {}

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Tools tools;
    private final Runnable back;
    private int page;
    private List<UUID> shown = List.of();

    PeopleMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Tools tools, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.people.title")), 54);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.tools = tools;
        this.back = back;
    }

    @Override
    public Device device() {
        return device;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        Map<UUID, Set<Right>> all = TerminalAccess.people(device);
        page = Math.clamp(page, 0, Math.max(0, (all.size() - 1) / ROWS));
        shown = all.keySet().stream().skip((long) page * ROWS).limit(ROWS).toList();
        for (int row = 0; row < shown.size(); row++) {
            row(row * 9, shown.get(row), all.get(shown.get(row)));
        }
        if (page > 0) {
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.prev")).build());
        }
        if ((page + 1) * ROWS < all.size()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.table.next")).build());
        }
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.back")).build());
        setItem(ADD, new ItemBuilder(Material.NAME_TAG).setName(lang.component("menu.people.add"))
                .setLore(List.of(lang.component(all.isEmpty() ? "menu.people.empty" : "menu.people.add_hint"))).build());
    }

    private void row(int at, UUID who, Set<Right> rights) {
        List<Component> about = new ArrayList<>();
        if (trust.isTrusted(device.owner, who)) {
            about.add(lang.component("menu.people.trusted"));
            about.add(lang.component("menu.people.trusted_more"));
        }
        setItem(at + HEAD, new ItemBuilder(Material.PLAYER_HEAD).setName(lang.component("menu.people.who", "name", DeviceMenu.nameOf(who))).setLore(about).build());
        for (Right r : Right.values()) {
            String key = "menu.people." + r.name().toLowerCase(Locale.ROOT);
            boolean on = rights.contains(r);
            setItem(at + RIGHTS + r.ordinal(), new ItemBuilder(on ? icon(r) : Material.GRAY_DYE).setName(lang.component(key))
                    .setLore(List.of(lang.component(on ? "menu.people.allowed" : "menu.people.denied"), lang.component(key + "_hint"))).build());
        }
        setItem(at + REMOVE, new ItemBuilder(Material.BARRIER).setName(lang.component("menu.people.remove")).build());
    }

    private static Material icon(Right r) {
        return switch (r) {
            case SEE -> Material.ENDER_EYE;
            case PUT -> Material.CHEST;
            case TAKE -> Material.HOPPER;
            case ORDER -> Material.CRAFTING_TABLE;
        };
    }

    private boolean gone() {
        String why = DeviceMenu.invalid(player, device, index, AccessMenu::canChange);
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (gone() || !event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < shown.size() * 9) {
            UUID who = shown.get(raw / 9);
            int at = raw % 9;
            Set<Right> has = TerminalAccess.people(device).get(who);
            if (has == null) { // otro la quitó mientras tanto
                build();
                return;
            }
            if (at == REMOVE) {
                TerminalAccess.set(device, who, null);
            } else if (at >= RIGHTS && at < RIGHTS + Right.values().length) {
                Right r = Right.values()[at - RIGHTS];
                if (!has.remove(r)) has.add(r);
                TerminalAccess.set(device, who, has);
            } else {
                return;
            }
            build();
            return;
        }
        switch (raw) {
            case PREV -> page--;
            case NEXT -> page++;
            case BACK -> {
                back.run();
                return;
            }
            case ADD -> {
                tools.ask().text(player, "menu.people.ask", new ItemBuilder(Material.NAME_TAG).build(), "", this::add);
                return;
            }
            default -> {
                return;
            }
        }
        build();
    }

    /** Entra pudiéndolo todo: lo que no quieras se quita con un clic. */
    private void add(String name) {
        if (name.isEmpty() || gone()) {
            return;
        }
        UUID who = tools.find().apply(name);
        if (who == null) {
            lang.send(player, "menu.people.unknown", "name", name);
        } else if (who.equals(device.owner)) {
            lang.send(player, "menu.people.owner");
        } else if (!TerminalAccess.people(device).containsKey(who)) {
            if (TerminalAccess.set(device, who, EnumSet.allOf(Right.class))) {
                page = Integer.MAX_VALUE; // la última, donde sale
            } else {
                lang.send(player, "menu.people.many", "max", TerminalAccess.MAX);
            }
        }
        if (GUIListener.getActiveGUI(player) == this) {
            build();
        } else {
            open();
        }
    }
}
