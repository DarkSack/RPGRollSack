package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.ModuleDef;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/** Los módulos: un clic en uno tuyo lo pone en su ranura y te devuelve el que había. */
public final class ModulesMenu extends VehicleMenu {
    /** Tres filas: herramientas y chasis, máquina, y luces y accesorios. */
    static final Map<Integer, SlotType> SLOTS = Map.ofEntries(
            Map.entry(11, SlotType.FRONT), Map.entry(12, SlotType.TOOL), Map.entry(13, SlotType.REAR), Map.entry(14, SlotType.MOTION), Map.entry(15, SlotType.CHASSIS),
            Map.entry(20, SlotType.ENGINE), Map.entry(21, SlotType.BATTERY), Map.entry(22, SlotType.BOOST), Map.entry(23, SlotType.COOLING), Map.entry(24, SlotType.STORAGE),
            Map.entry(29, SlotType.LIGHTS_FRONT), Map.entry(30, SlotType.LIGHTS_REAR), Map.entry(31, SlotType.TOP), Map.entry(32, SlotType.SIDE), Map.entry(33, SlotType.ACCESSORY));
    static final int BACK = 36, INFO = 40;

    public ModulesMenu(Player player, Vehicle v, Menus menus) {
        super(player, v, menus, "modules", 45);
    }

    @Override void paint() {
        SLOTS.forEach((at, slot) -> {
            ModuleDef m = v.module(slot);
            if (m == null && !v.def.slots().containsKey(slot)) {
                setItem(at, drawn("closed", new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName(lang.component("menu.modules.none", "slot", lang.raw("slot." + slot.key()))).build()));
                return;
            }
            setItem(at, m != null ? menus.items().module(m) : drawn("empty_" + slot.key(),
                    new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE).setName(lang.component("menu.modules.empty", "slot", lang.raw("slot." + slot.key()))).build()));
        });
        setItem(BACK, back());
        setItem(INFO, icon(Material.BOOK, "help", "modules_help"));
    }

    @Override void click(int at, InventoryClickEvent event) {
        if (at == BACK) {
            new PanelMenu(player, v, menus).open();
            return;
        }
        SlotType slot = SLOTS.get(at);
        ModuleDef m = slot == null ? null : v.module(slot);
        if (m == null || moving()) return;
        if (slot.required() && v.def.slots().containsKey(slot)) {
            lang.send(player, "module.required");
            return;
        }
        if (!v.install(slot, null)) {
            lang.send(player, "module.cargo");
            return;
        }
        if (!player.getInventory().addItem(menus.items().module(m)).isEmpty()) {
            v.install(slot, m.id());
            lang.send(player, "menu.inventory_full");
            return;
        }
        done();
    }

    @Override void own(InventoryClickEvent event) {
        ItemStack mine = event.getCurrentItem();
        ModuleDef next = menus.items().moduleOf(mine);
        if (next == null || moving()) return;
        SlotType slot = next.slot();
        ModuleDef old = v.module(slot);
        if (next == old) return;
        var why = Catalog.incompatible(v.def, next);
        if (why.isPresent()) {
            lang.send(player, "module." + why.get());
            return;
        }
        if (!player.hasPermission("rpgutilities.tier." + next.tier())) {
            lang.send(player, "place.tier");
            return;
        }
        if (!v.install(slot, next.id())) {
            lang.send(player, "module.cargo");
            return;
        }
        event.setCurrentItem(mine.getAmount() == 1 ? null : mine.asQuantity(mine.getAmount() - 1));
        if (old != null && !player.getInventory().addItem(menus.items().module(old)).isEmpty()) {
            v.install(slot, old.id());
            event.setCurrentItem(mine);
            lang.send(player, "menu.inventory_full");
            return;
        }
        done();
    }

    private boolean moving() {
        if (v.speed == 0) return false;
        lang.send(player, "module.moving");
        return true;
    }

    private void done() {
        if (v.body != null) v.body.dress();
        player.getWorld().playSound(player, Sound.BLOCK_SMITHING_TABLE_USE, 1, 1.2f);
        menus.moved(player, v);
        paint();
    }
}
