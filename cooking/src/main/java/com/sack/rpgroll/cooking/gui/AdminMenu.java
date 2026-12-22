package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Todos los ítems, para dárselos con un clic, y los problemas del contenido. */
public final class AdminMenu extends PagedMenu<CookItem> {

    static final String ID = "admin";
    static final int PROBLEMS = 47;
    static final int SECTION = 51;

    /** Lo que se enseña, o null para todo. */
    private ItemKind kind;

    public AdminMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("admin.title"));
    }

    @Override
    List<CookItem> entries() {
        return s.content().items().stream().filter(i -> kind == null || i.kind() == kind).toList();
    }

    @Override
    ItemStack icon(CookItem item) {
        return MenuIcons.withLore(s.item(item.ref(), 1), List.of(text("admin.id", "id", item.id()), text("admin.take")));
    }

    @Override
    String empty() {
        return "book.empty";
    }

    @Override
    void extras() {
        button(PROBLEMS, Material.WRITABLE_BOOK, "admin.problems", text("problems.count", "count", s.content().problems().size()));
        setItem(SECTION, MenuIcons.icon(Material.CHEST, kind == null ? text("admin.all") : text("book.section", "section", kind),
                List.of(text("general.change"))));
    }

    @Override
    void extraClicked(int slot) {
        if (slot == PROBLEMS) {
            new ProblemsMenu(player, s).open();
        } else if (slot == SECTION) {
            int next = kind == null ? 0 : kind.ordinal() + 1;
            kind = next < ItemKind.values().length ? ItemKind.values()[next] : null;
            restart();
        }
    }

    /** El permiso se mira en cada clic: se le puede quitar con el menú abierto. */
    @Override
    void chosen(CookItem item) {
        if (player.hasPermission(CookingServices.ADMIN)) {
            s.kitchen().items().create(item.ref(), 1).ifPresent(i -> player.getInventory().addItem(i));
        }
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }
}
