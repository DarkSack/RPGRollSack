package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** El panel: energía, bodega, módulos y los dos ajustes. */
public final class PanelMenu extends VehicleMenu {
    static final int ENERGY = 10, CARGO = 12, MODULES = 13, LOOK = 15, PUSH = 16;

    public PanelMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, "panel", 27);
    }

    @Override void paint() {
        setItem(ENERGY, icon(Material.REDSTONE, "energy", "energy", "stored", UtilitiesItems.number(v.energy), "capacity", UtilitiesItems.number(v.def.battery()),
                "percent", v.energy * 100 / v.def.battery()));
        setItem(CARGO, icon(Material.CHEST, "cargo", "cargo", "used", v.cargoUsed(), "size", v.cargo().size()));
        setItem(MODULES, icon(Material.SMITHING_TABLE, "modules", "modules"));
        setItem(LOOK, v.option(Vehicle.LOOK) ? icon(Material.ENDER_EYE, "look_on", "look_on") : icon(Material.COMPASS, "look_off", "look_off"));
        setItem(PUSH, v.option(Vehicle.PUSH) ? icon(Material.LIME_DYE, "push_on", "push_on") : icon(Material.GRAY_DYE, "push_off", "push_off"));
    }

    @Override void click(int slot, InventoryClickEvent event) {
        switch (slot) {
            case CARGO -> new CargoMenu(player, v, menus).open();
            case MODULES -> new ModulesMenu(player, v, menus).open();
            case LOOK, PUSH -> {
                v.options ^= slot == LOOK ? Vehicle.LOOK : Vehicle.PUSH;
                menus.service().changed(v);
                player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
                paint();
            }
            default -> { }
        }
    }
}
