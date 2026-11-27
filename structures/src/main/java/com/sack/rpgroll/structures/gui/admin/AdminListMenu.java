package com.sack.rpgroll.structures.gui.admin;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.structures.StructuresPlugin;
import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.gui.StructuresMenus;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;

/** Editor de admin: todas las estructuras del catálogo, borradores primero y marcados, de 28 en 28. 6 filas. */
public final class AdminListMenu extends InventoryGUI {
    public static final int PAGE_SIZE = 28;
    public static final List<Integer> CONTENT = StructuresMenus.grid(1, 4);
    public static final int ANTERIOR = 45;
    public static final int CERRAR = 49;
    public static final int SIGUIENTE = 53;

    private final StructuresPlugin plugin;
    private final List<StructureDefinition> all;
    private final int page;

    public AdminListMenu(Player player, StructuresPlugin plugin, int page) {
        super(player, StructuresMenus.adminTitle(plugin, StructuresMenus.ADMIN_LISTA, "admin-list"), 54);
        this.plugin = plugin;
        // all() ya va por id: el orden estable deja los borradores delante y cada grupo por id.
        this.all = plugin.structures().all().stream().sorted(Comparator.comparing(d -> !d.draft())).toList();
        this.page = Math.max(0, Math.min(page, StructuresMenus.pageCount(all.size(), PAGE_SIZE) - 1));
    }

    @Override
    public void build() {
        StructuresMenus.ADMIN_LISTA.fill(inventory);
        var lang = plugin.lang();
        String language = plugin.settings().language();
        List<StructureDefinition> shown = StructuresMenus.pageOf(all, page, PAGE_SIZE);
        for (int i = 0; i < shown.size(); i++) {
            StructureDefinition def = shown.get(i);
            Component name = def.draft()
                    ? lang.component("admin.edit.draft-mark").append(Component.text(def.name(language)))
                    : Component.text(def.name(language));
            List<Component> lore = List.of(lang.component("admin.edit.id", "id", def.id()),
                    lang.component(def.draft() ? "admin.edit.state-draft" : "admin.edit.state-published"),
                    lang.component("menu.list.tier", "tier", StructuresMenus.tierName(plugin, def.tier())),
                    lang.component("admin.edit.open"));
            put(CONTENT.get(i), StructuresMenus.icon(plugin, def.icon(), def.iconModel(), name, lore));
        }
        if (page > 0) {
            put(ANTERIOR, StructuresMenus.item(Material.ARROW, lang.component("menu.previous"),
                    List.of(lang.component("menu.previous-lore"))));
        }
        if (page < StructuresMenus.pageCount(all.size(), PAGE_SIZE) - 1) {
            put(SIGUIENTE, StructuresMenus.item(Material.ARROW, lang.component("menu.next"),
                    List.of(lang.component("menu.next-lore"))));
        }
        put(CERRAR, StructuresMenus.item(Material.BARRIER, lang.component("menu.close"),
                List.of(lang.component("menu.close-lore"))));
    }

    private void put(int slot, ItemStack item) {
        setItem(slot, StructuresMenus.ADMIN_LISTA.dress(slot, item));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!AdminEditMenu.allowed(player)) {
            return;
        }
        int slot = event.getRawSlot();
        List<StructureDefinition> shown = StructuresMenus.pageOf(all, page, PAGE_SIZE);
        int i = CONTENT.indexOf(slot);
        if (i >= 0 && i < shown.size()) {
            new AdminEditMenu(player, plugin, shown.get(i).id()).open();
        } else if (slot == ANTERIOR && page > 0) {
            new AdminListMenu(player, plugin, page - 1).open();
        } else if (slot == SIGUIENTE && page < StructuresMenus.pageCount(all.size(), PAGE_SIZE) - 1) {
            new AdminListMenu(player, plugin, page + 1).open();
        } else if (slot == CERRAR) {
            close();
        }
    }
}
