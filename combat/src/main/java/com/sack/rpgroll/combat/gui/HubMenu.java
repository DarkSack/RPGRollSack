package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.weapon.Weapon;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** La portada: el arma de la mano y a dónde ir. */
final class HubMenu extends CombatMenu {

    static final String ID = "hub";
    static final int SIZE = 45;
    static final int HELD_SLOT = 4;
    static final int FAMILIES_SLOT = 20;
    static final int ARSENAL_SLOT = 22;
    static final int CONTROLS_SLOT = 24;
    static final int CLOSE_SLOT = 40;

    private String held;

    HubMenu(Menus menus, Player player) {
        super(menus, player, ID, SIZE, text(menus.lang().raw("gui.hub.title")));
    }

    @Override
    void paint() {
        Weapon weapon = menus.resolver().held(player).orElse(null);
        held = weapon == null ? null : weapon.family().id();
        if (weapon == null) {
            show(HELD_SLOT, ItemStack.of(Material.ARMOR_STAND), lang.raw("gui.hub.unarmed"),
                    lines(lang.raw("gui.hub.unarmed_lore")));
        } else {
            show(HELD_SLOT, menus.icon(weapon.family()), "&f" + weapon.def().displayName(), lines(
                    lang.raw("item.family", "family", weapon.family().displayName()), menus.level(player, held),
                    menus.active().test(player) ? "" : lang.raw("inspect.world_disabled"), lang.raw("gui.hub.held")));
        }
        button(FAMILIES_SLOT, Material.IRON_SWORD, lang.raw("gui.hub.families"), lines(lang.raw("gui.hub.families_lore")));
        button(ARSENAL_SLOT, Material.ANVIL, lang.raw("gui.hub.arsenal"), lines(lang.raw("gui.hub.arsenal_lore")));
        button(CONTROLS_SLOT, Material.BOOK, lang.raw("gui.hub.controls"), lines(lang.raw("gui.hub.controls_lore")));
        button(CLOSE_SLOT, Material.BARRIER, lang.raw("gui.close"), lines());
    }

    @Override
    void click(int slot, InventoryClickEvent event) {
        switch (slot) {
            case HELD_SLOT -> {
                if (held != null) {
                    menus.family(player, held);
                }
            }
            case FAMILIES_SLOT -> menus.families(player);
            case ARSENAL_SLOT -> menus.arsenal(player);
            case CONTROLS_SLOT -> menus.controls(player);
            case CLOSE_SLOT -> close();
            default -> {
            }
        }
    }
}
