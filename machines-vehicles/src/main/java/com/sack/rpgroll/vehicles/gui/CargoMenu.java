package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** La bodega: un clic saca la pila (el derecho, la mitad) y un clic en algo tuyo lo mete. */
public final class CargoMenu extends VehicleMenu {
    static final int BACK = 45, INFO = 49;

    public CargoMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, "cargo", 54);
    }

    @Override void paint() {
        ItemStack closed = drawn("closed", new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(lang.component("menu.cargo.closed")).build());
        for (int i = 0; i < Catalog.MAX_STORAGE; i++) setItem(i, i < v.cargo().size() ? v.cargo().get(i) : closed);
        setItem(BACK, back());
        setItem(INFO, icon(Material.CHEST, "help", "cargo_help", "used", v.cargoUsed(), "size", v.cargo().size()));
    }

    @Override void click(int slot, InventoryClickEvent event) {
        if (slot == BACK) {
            new PanelMenu(player, v, menus).open();
            return;
        }
        if (slot >= v.cargo().size()) return;
        ItemStack there = v.cargo().get(slot);
        if (there.isEmpty()) return;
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
        if (in == 0) return;
        event.setCurrentItem(in == mine.getAmount() ? null : mine.asQuantity(mine.getAmount() - in));
        done();
    }

    private void done() {
        menus.moved(player, v);
        paint();
    }
}
