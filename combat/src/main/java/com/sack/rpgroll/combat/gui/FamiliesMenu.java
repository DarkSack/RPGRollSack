package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.model.Moveset;

import org.bukkit.entity.Player;

import java.util.List;

/** Todas las familias, con el nivel del jugador. */
final class FamiliesMenu extends PagedMenu<Moveset> {

    static final String ID = "families";

    FamiliesMenu(Menus menus, Player player) {
        super(menus, player, ID, text(menus.lang().raw("gui.families.title")));
    }

    @Override
    List<Moveset> all() {
        return List.copyOf(menus.families().get());
    }

    @Override
    void entry(int slot, Moveset family) {
        show(slot, menus.icon(family), "&6" + family.displayName(), lines(
                family.twoHanded() ? lang.raw("item.two_handed") : "", menus.level(player, family.id()),
                menus.points(player, family.id()), lang.raw("gui.families.open")));
    }

    @Override
    void pick(Moveset family) {
        menus.family(player, family.id());
    }
}
