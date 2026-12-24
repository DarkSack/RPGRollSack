package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.weapon.Weapon;


import org.bukkit.entity.Player;

import java.util.List;

/** Las armas propias de Combat. */
final class ArsenalMenu extends PagedMenu<Weapon> {

    static final String ID = "arsenal";

    ArsenalMenu(Menus menus, Player player) {
        super(menus, player, ID, text(menus.lang().raw("gui.arsenal.title")));
    }

    @Override
    List<Weapon> all() {
        return menus.own();
    }

    @Override
    void entry(int slot, Weapon weapon) {
        setItem(slot, menus.example(weapon, lang.raw("gui.arsenal.open")));
    }

    @Override
    void pick(Weapon weapon) {
        menus.weapon(player, weapon.def().id(), this::open);
    }
}
