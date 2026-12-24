package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.gui.CombatText.Move;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Cómo se hace cada ataque y cada defensa: siete por fila. */
final class ControlsMenu extends CombatMenu {

    static final String ID = "controls";
    static final int SIZE = 45;
    static final int BACK_SLOT = 40;

    ControlsMenu(Menus menus, Player player) {
        super(menus, player, ID, SIZE, text(menus.lang().raw("gui.controls.title")));
    }

    static int slot(Move move) {
        return 10 + move.ordinal() / 7 * 9 + move.ordinal() % 7;
    }

    /** El icono sin el paquete. */
    static Material icon(Move move) {
        return switch (move) {
            case COMBO -> Material.IRON_SWORD;
            case DUAL -> Material.GOLDEN_SWORD;
            case HEAVY -> Material.IRON_AXE;
            case SPRINT -> Material.LEATHER_BOOTS;
            case JUMP -> Material.RABBIT_FOOT;
            case PLUNGE -> Material.ANVIL;
            case THROW -> Material.TRIDENT;
            case GUARD -> Material.SHIELD;
            case PARRY -> Material.NETHER_STAR;
            case DODGE -> Material.FEATHER;
            case COUNTER -> Material.DIAMOND_SWORD;
            case TECHNIQUE -> Material.BLAZE_POWDER;
            case RANGED -> Material.BOW;
            case MAGIC -> Material.BLAZE_ROD;
        };
    }

    @Override
    void paint() {
        for (Move move : Move.values()) {
            button(slot(move), icon(move), "&6" + menus.text().name(move),
                    lines("&e" + menus.text().how(move), gray(menus.text().what(move))));
        }
        back(BACK_SLOT);
    }

    @Override
    void click(int slot, InventoryClickEvent event) {
        if (slot == BACK_SLOT) {
            menus.hub(player);
        }
    }
}
