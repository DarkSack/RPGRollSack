package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.pipe.Crossings.Why;
import com.sack.rpgroll.utilities.pipe.LinkType;
import com.sack.rpgroll.utilities.pipe.Links;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;

/** Los receptores del dueño de un extremo que envía, con dónde están: un clic enlaza o suelta. Solo para su dueño y administradores. */
public final class ReceiversMenu extends InventoryGUI implements DeviceGui {
    private static final int PAGE = 45;
    private static final int PREVIOUS = 45;
    private static final int BACK = 49;
    private static final int NEXT = 53;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final BiPredicate<Player, Device> access;
    private final CrossingMenu.Tools tools;
    private final List<DeviceRow> rows;
    private int page;

    /**
     * Uno de esos ahora mismo.
     *
     * @param at  dónde está; null si está en un ítem
     * @param why WORKING, UNLOADED (se puede enlazar) o por qué no vale; null si no se sabe
     */
    private record Entry(BlockPos at, boolean mine, Why why) {
        boolean linkable() { return mine && at != null && (why == Why.WORKING || why == Why.UNLOADED); }
    }

    /** @param rows los receptores de la base: los que puede elegir y los que ya tiene */
    public ReceiversMenu(Player player, Device device, LangManager lang, ChunkIndex index, BiPredicate<Player, Device> access,
            CrossingMenu.Tools tools, List<DeviceRow> rows) {
        super(player, MenuSkin.get(MainMenu.MODULE).title("receivers", lang.component("menu.receivers.title")), 54);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.access = access;
        this.tools = tools;
        List<UUID> linked = Links.of(device);
        this.rows = rows.stream().filter(r -> !r.id().equals(device.id) && tools.types().apply(r.type()).isPresent()
                && (r.pos() != null || linked.contains(r.id()))).toList();
        Set<UUID> known = rows.stream().map(DeviceRow::id).collect(Collectors.toSet());
        List<UUID> gone = linked.stream().filter(id -> !known.contains(id) && index.byId(id).isEmpty()).toList();
        gone.forEach(id -> Links.toggle(device, id)); // ya no existen
        if (!gone.isEmpty()) {
            tools.relink().accept(device);
        }
    }

    @Override
    public Device device() {
        return device;
    }

    private Entry entry(DeviceRow r) {
        Device d = index.byId(r.id()).orElse(null);
        if (d != null) {
            return new Entry(d.pos, d.owner.equals(device.owner), tools.links().why(device, d.id));
        }
        boolean mine = r.owner().equals(device.owner);
        if (r.pos() == null) {
            return new Entry(null, mine, null);
        }
        Device stored = Device.fromRow(r, tools.types().apply(r.type()).orElseThrow(), null);
        if (!(stored.type instanceof LinkType t) || !t.receives(stored)) {
            return new Entry(r.pos(), mine, Why.NOT_RECEIVING);
        }
        Why why = tools.links().why(device, r.pos());
        return new Entry(r.pos(), mine, why == Why.WORKING ? Why.UNLOADED : why);
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        List<UUID> linked = Links.of(device);
        int pages = Math.max(1, (rows.size() + PAGE - 1) / PAGE);
        for (int i = 0; i < PAGE && page * PAGE + i < rows.size(); i++) {
            DeviceRow r = rows.get(page * PAGE + i);
            setItem(i, icon(entry(r), linked.contains(r.id())));
        }
        if (page > 0) {
            setItem(PREVIOUS, new ItemBuilder(Material.ARROW).setName(lang.component("menu.receivers.previous")).build());
        }
        if (page < pages - 1) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.receivers.next")).build());
        }
        setItem(BACK, new ItemBuilder(Material.OAK_DOOR).setName(lang.component("menu.receivers.back")).setLore(List.of(rows.isEmpty()
                ? lang.component("menu.receivers.none") : lang.component("menu.receivers.count", "count", linked.size(), "max", Links.MAX))).build());
    }

    private ItemStack icon(Entry e, boolean linked) {
        List<Component> lore = new ArrayList<>(List.of(lang.component(linked ? "menu.receivers.linked" : "menu.receivers.free")));
        if (e.why() != null && e.why() != Why.WORKING) {
            lore.add(lang.component("menu.crossing.why." + e.why().id()));
        }
        if (linked || e.linkable()) {
            lore.add(lang.component(linked ? "menu.receivers.unlink_hint" : "menu.receivers.link_hint"));
        }
        // el sitio de lo de otro no se dice
        Component name = !e.mine() ? lang.component("menu.receivers.other_owner") : e.at() == null ? lang.component("menu.receivers.item")
                : lang.component("menu.receivers.at", "world", e.at().world(), "x", e.at().x(), "y", e.at().y(), "z", e.at().z());
        Material icon = !e.linkable() ? Material.GRAY_CONCRETE : e.why() == Why.UNLOADED ? Material.YELLOW_CONCRETE
                : linked ? Material.LIME_CONCRETE : Material.WHITE_CONCRETE;
        return new ItemBuilder(icon).setName(name).setLore(lore).build();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        String why = DeviceMenu.invalid(player, device, index, access);
        if (why == null && !AccessMenu.canChange(player, device)) {
            why = "menu.crossing.only_owner";
        }
        if (why != null) {
            lang.send(player, why);
            close();
            return;
        }
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        int i = page * PAGE + raw;
        if (raw == BACK) {
            tools.open().accept(player, device);
            return;
        } else if (raw == PREVIOUS && page > 0) {
            page--;
        } else if (raw == NEXT && (page + 1) * PAGE < rows.size()) {
            page++;
        } else if (raw >= 0 && raw < PAGE && i < rows.size()) {
            UUID id = rows.get(i).id();
            if (!Links.of(device).contains(id) && !entry(rows.get(i)).linkable()) {
                return;
            }
            if (!Links.toggle(device, id)) {
                lang.send(player, "menu.receivers.full");
                return;
            }
            tools.relink().accept(device);
        } else {
            return;
        }
        build();
    }
}
