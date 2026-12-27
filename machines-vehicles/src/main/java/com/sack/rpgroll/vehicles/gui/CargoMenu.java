package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * La bodega: un clic saca la pila (el derecho, la mitad) y un clic en algo tuyo lo mete. La de una planta se parte: a la izquierda lo
 * que entra, a la derecha lo hecho y en medio cómo va.
 */
public final class CargoMenu extends VehicleMenu {
    static final int PAGE = 45, BACK = 45, PREVIOUS = 48, INFO = 49, NEXT = 50, STAFF = 53;
    /** Las columnas de cada mitad de una planta, y las casillas de en medio: líquido, flecha, energía y líquido hecho. */
    private static final int SIDE = 4, TANK = 4, ARROW = 22, POWER = 31, MADE = 40, STEPS = 6;
    private int page;

    public CargoMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, v.plant() ? "plant" : "cargo", 54);
    }

    /** Qué ranura de la bodega se ve en esa casilla; -1 si ninguna. */
    private int at(int slot) {
        if (!v.plant()) return page * PAGE + slot < v.cargo().size() ? page * PAGE + slot : -1;
        int column = slot % 9, i = page * SIDE * 5 + slot / 9 * SIDE + (column > SIDE ? column - SIDE - 1 : column);
        if (column == SIDE) return -1;
        if (column < SIDE) return i < v.inputs() ? i : -1;
        return v.inputs() + i < v.cargo().size() ? v.inputs() + i : -1;
    }

    private boolean more() { return (page + 1) * (v.plant() ? SIDE * 5 : PAGE) < (v.plant() ? v.inputs() : v.cargo().size()); }

    private void middle(ItemStack closed) {
        String status = lang.raw("status." + v.status);
        double part = v.progress();
        setItem(ARROW, icon(v.drill ? Material.LIME_DYE : Material.GRAY_DYE, "plant_" + (v.drill ? (int) Math.min(STEPS, 1 + part * STEPS) : 0), v.drill ? "plant_on" : "plant_off",
                "percent", Math.round(part * 100), "status", status));
        setItem(POWER, icon(Material.REDSTONE, "energy", "energy", "stored", UtilitiesItems.number(v.energy),
                "capacity", UtilitiesItems.number(v.battery()), "percent", v.energy * 100 / v.battery(), "heat", Math.round(v.heat)));
        setItem(TANK, v.tank() == 0 ? closed : tank("pump_in", "plant_tank", v.fluid, v.mB));
        setItem(MADE, v.tank() == 0 ? closed : tank("pump_out", "plant_made", v.made, v.madeMb));
        setItem(TANK + 9, closed);
    }

    /** Con RPGRoll-Workers, los cofres de quien la atiende. */
    private boolean staffed() { return menus.pick() != null && v.alone(); }

    private ItemStack staff() {
        ItemStack s = icon(Material.VILLAGER_SPAWN_EGG, "staff", "staff");
        List<Component> lore = new ArrayList<>(List.of(lang.component("menu.staff.lore"), chest("menu.staff.from", v.takeFrom)));
        if (v.plant()) lore.add(chest("menu.staff.to", v.leaveIn));
        lore.add(lang.component(v.plant() ? "menu.staff.how" : "menu.staff.how_sorter"));
        s.editMeta(m -> m.lore(lore));
        return s;
    }

    private Component chest(String key, BlockPos p) {
        return lang.component(key, "chest", p == null ? lang.raw("menu.staff.none") : p.x() + " " + p.y() + " " + p.z());
    }

    private ItemStack tank(String drawing, String key, String fluid, long mB) {
        return icon(Material.BUCKET, drawing, key, "fluid", fluid == null ? lang.raw("tank.empty") : menus.fluidName(fluid), "stored", PanelMenu.buckets(mB), "capacity", PanelMenu.buckets(v.tank()));
    }

    @Override void paint() {
        ItemStack closed = drawn("closed", new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(lang.component("menu.cargo.closed")).build());
        for (int i = 0; i < PAGE; i++) {
            if (!v.plant() || i % 9 != SIDE) setItem(i, at(i) >= 0 ? v.cargo().get(at(i)) : closed);
        }
        if (v.plant()) middle(closed);
        setItem(BACK, back());
        if (page > 0) setItem(PREVIOUS, icon(Material.SPECTRAL_ARROW, "previous", "cargo_previous"));
        else setItem(PREVIOUS, MenuSkin.get(MODULE).filler(ItemBuilder.createFiller()));
        if (more()) setItem(NEXT, icon(Material.SPECTRAL_ARROW, "next", "cargo_next"));
        else setItem(NEXT, MenuSkin.get(MODULE).filler(ItemBuilder.createFiller()));
        if (staffed()) setItem(STAFF, staff());
        setItem(INFO, icon(Material.CHEST, "help", v.plant() ? "plant_help" : "cargo_help", "used", v.cargoUsed(), "size", v.cargo().size()));
    }

    @Override void click(int slot, InventoryClickEvent event) {
        if (slot == BACK) {
            new PanelMenu(player, v, menus).open();
            return;
        }
        if (slot == PREVIOUS && page > 0 || slot == NEXT && more()) {
            page += slot == NEXT ? 1 : -1;
            paint();
            return;
        }
        if (slot == STAFF && staffed()) { // izquierdo, de dónde toma; derecho, dónde deja; con Mayús, ninguno
            if (event.isShiftClick()) {
                menus.pick().plants().forget(v);
                paint();
            } else if (v.plant() || event.isLeftClick()) {
                menus.pick().ask(player, v, event.isLeftClick());
                close();
            }
            return;
        }
        if (slot >= PAGE) return;
        if (v.plant() && slot == ARROW && v.body != null) {
            menus.service().toggleDrill(v, player);
            paint();
            return;
        }
        slot = at(slot);
        if (slot < 0) return;
        ItemStack there = v.cargo().get(slot);
        if (there.isEmpty()) return;
        if (Vehicle.lifted(there)) {
            lang.send(player, "menu.lifted");
            return;
        }
        int want = event.getClick().isLeftClick() ? there.getAmount() : (there.getAmount() + 1) / 2;
        int left = player.getInventory().addItem(there.asQuantity(want)).values().stream().mapToInt(ItemStack::getAmount).sum();
        if (left == want) {
            lang.send(player, "menu.inventory_full");
            return;
        }
        v.cargo().extract(slot, want - left, false);
        done();
    }

    @Override void own(InventoryClickEvent event) {
        ItemStack mine = event.getCurrentItem();
        int want = event.getClick().isLeftClick() ? mine.getAmount() : (mine.getAmount() + 1) / 2;
        int in = v.cargo().insert(mine.asQuantity(want), false);
        if (in == 0) {
            if (v.plant()) lang.send(player, "menu.plant.not_here");
            return;
        }
        event.setCurrentItem(in == mine.getAmount() ? null : mine.asQuantity(mine.getAmount() - in));
        done();
    }

    private void done() {
        menus.moved(player, v);
        paint();
    }
}
