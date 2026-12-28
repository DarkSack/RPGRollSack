package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Un menú de un vehículo. Ningún clic del juego llega a las ranuras: todo se cancela, se vuelve a comprobar que el jugador
 * puede y lo mueve el código.
 */
public abstract class VehicleMenu extends InventoryGUI {
    public static final String MODULE = "vehicles";
    private static final int REACH = 8;

    protected final Vehicle v;
    protected final Menus menus;
    protected final LangManager lang;

    VehicleMenu(Player player, Vehicle v, Menus menus, String id, int size) {
        this(player, v, menus, id, id, size);
    }

    /** @param texts la sección de {@code menu} con su título, si no es la de su fondo */
    VehicleMenu(Player player, Vehicle v, Menus menus, String id, String texts, int size) {
        super(player, MenuSkin.get(MODULE).title(id, menus.lang().component("menu." + texts + ".title",
                "vehicle", UtilitiesItems.typeName(menus.lang(), v.def.id()))), size);
        this.v = v;
        this.menus = menus;
        this.lang = menus.lang();
    }

    /** Pinta lo que cambia; el resto ya está. */
    abstract void paint();

    abstract void click(int slot, InventoryClickEvent event);

    /** Clic en un ítem del inventario del jugador. */
    void own(InventoryClickEvent event) { }

    @Override public void build() {
        ItemStack filler = MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
        for (int i = 0; i < inventory.getSize(); i++) setItem(i, filler);
        paint();
    }

    /** Cada medio segundo: lo cierra si ya no vale y lo repinta si sí. */
    public final void refresh() {
        if (!gone()) paint();
    }

    private boolean gone() {
        if (menus.service().byId(v.id) == v && v.world != null && menus.access().test(player, v) && !player.isDead()
                && player.getWorld().getName().equals(v.world)
                && (menus.service().ridden(player) == v || player.getLocation().toVector().distanceSquared(new org.bukkit.util.Vector(v.x, v.y, v.z)) <= REACH * REACH)) {
            return false;
        }
        lang.send(player, "menu.gone");
        close();
        return true;
    }

    @Override public final void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getRawSlot() >= 0 && (event.getClick().isLeftClick() || event.getClick().isRightClick()) && !gone()) {
            click(event.getRawSlot(), event);
        }
    }

    @Override public final void handlePlayerInventoryClick(InventoryClickEvent event) {
        ItemStack s = event.getCurrentItem(); // GUIListener ya lo canceló
        if (s != null && !s.isEmpty() && (event.getClick().isLeftClick() || event.getClick().isRightClick()) && !gone()) own(event);
    }

    protected ItemStack icon(Material type, String drawing, String key, Object... pairs) {
        return drawn(drawing, new ItemBuilder(type).setName(lang.component("menu." + key + ".name", pairs))
                .setLore(lang.component("menu." + key + ".lore", pairs)).build());
    }

    /** Con el fondo dibujado del jar, el icono también es un dibujo ({@code menus/<drawing>}); sin él se ve su material. */
    protected static ItemStack drawn(String drawing, ItemStack item) {
        if (MenuSkin.get(MODULE).jar()) item.editMeta(m -> m.setItemModel(new NamespacedKey("rpgroll_vehicles", "menus/" + drawing)));
        return item;
    }

    protected ItemStack back() {
        return MenuSkin.get(MODULE).button(new ItemBuilder(Material.ARROW).setName(lang.component("menu.back")).build());
    }
}
