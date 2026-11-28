package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.MenuSection;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Las secciones registradas (por {@code order}) que el jugador tiene permiso de ver. */
public final class MainMenu extends InventoryGUI {
    public static final String ID = "main";
    /** Módulo con el que se registra el {@link MenuSkin} de todos los menús de Utilities. */
    public static final String MODULE = "utilities";

    private final UtilitiesRegistry registry;
    private final LangManager lang;
    private List<MenuSection> shown = List.of();

    public MainMenu(Player player, LangManager lang, UtilitiesRegistry registry) {
        super(player, MenuSkin.get(MODULE).title(ID, lang.component("menu.main.title")), 54);
        this.registry = registry;
        this.lang = lang;
    }

    private boolean allowed(MenuSection s) {
        return s.permission() == null || s.permission().isEmpty() || player.hasPermission(s.permission());
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        // shortcut: sin páginas, caben 54 secciones; paginar si alguna vez hay más.
        shown = registry.sections().stream().filter(this::allowed).limit(inventory.getSize()).toList();
        for (int i = 0; i < shown.size(); i++) {
            setItem(i, skin.button(shown.get(i).icon()));
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= shown.size() || !(event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            return;
        }
        MenuSection s = shown.get(slot);
        if (allowed(s)) { // el permiso pudo cambiar con el menú abierto
            s.open().accept(player);
        }
    }
}
