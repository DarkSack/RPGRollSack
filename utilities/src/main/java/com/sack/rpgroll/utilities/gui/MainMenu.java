package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.MenuSection;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Las secciones registradas (por {@code order}) que el jugador tiene permiso de ver. */
public final class MainMenu extends InventoryGUI {
    public static final String ID = "main";
    /** Módulo con el que se registra el {@link MenuSkin} de todos los menús de Utilities. */
    public static final String MODULE = "utilities";
    /** Las casillas de las secciones, en orden: columnas 1 a 7 de las filas 1 a 4 (el marco del fondo dibujado). */
    static final int[] GRID = IntStream.range(0, 28).map(i -> (i / 7 + 1) * 9 + i % 7 + 1).toArray();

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
        // shortcut: sin páginas, caben 28 secciones; paginar si alguna vez hay más.
        shown = registry.sections().stream().filter(this::allowed).limit(GRID.length).toList();
        for (int i = 0; i < shown.size(); i++) {
            setItem(GRID[i], shown.get(i).icon()); // contenido: cambia con los permisos, se ve también con fondo
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int at = Arrays.binarySearch(GRID, event.getRawSlot());
        if (at < 0 || at >= shown.size() || !(event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            return;
        }
        MenuSection s = shown.get(at);
        if (allowed(s)) { // el permiso pudo cambiar con el menú abierto
            s.open().accept(player);
        }
    }
}
