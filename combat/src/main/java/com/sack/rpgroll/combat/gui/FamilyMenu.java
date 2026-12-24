package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.gui.CombatText.Move;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.weapon.Weapon;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Una familia: sus ataques, su guardia y sus armas. Lo que no tiene sale tapado y lo que pide más nivel, con candado. */
final class FamilyMenu extends CombatMenu {

    static final String ID = "family";
    static final int SIZE = 54;
    static final int ICON_SLOT = 4;
    static final int WEAPONS_FROM = 37;
    static final int WEAPONS = 7;
    static final int TREE_SLOT = 49;
    static final int BACK_SLOT = 53;
    /** Los movimientos que dependen de la familia. El parry, la esquiva y la magia valen para todas. */
    static final Map<Move, Integer> SLOTS = new EnumMap<>(Map.ofEntries(Map.entry(Move.COMBO, 10),
            Map.entry(Move.DUAL, 11), Map.entry(Move.HEAVY, 12), Map.entry(Move.SPRINT, 13), Map.entry(Move.JUMP, 14),
            Map.entry(Move.PLUNGE, 15), Map.entry(Move.THROW, 16), Map.entry(Move.GUARD, 20), Map.entry(Move.COUNTER, 21),
            Map.entry(Move.TECHNIQUE, 23), Map.entry(Move.RANGED, 24)));

    private final String family;
    private List<Weapon> weapons = List.of();

    FamilyMenu(Menus menus, Player player, String family) {
        super(menus, player, ID, SIZE, text(menus.lang().raw("gui.family.title", "family",
                menus.family(family).map(Moveset::displayName).orElse(family))));
        this.family = family;
    }

    @Override
    void paint() {
        back(BACK_SLOT);
        Moveset moves = menus.family(family).orElse(null);
        if (moves == null) { // la quitó un reload con el menú abierto
            return;
        }
        int level = menus.mastery().level(player, family);
        show(ICON_SLOT, menus.icon(moves), "&6" + moves.displayName(), lines(
                moves.twoHanded() ? lang.raw("item.two_handed") : "", menus.level(player, family)));
        SLOTS.forEach((move, slot) -> move(slot, move, moves, level));

        weapons = menus.own().stream().filter(w -> w.def().family().equals(family)).limit(WEAPONS).toList();
        for (int i = 0; i < weapons.size(); i++) {
            setItem(WEAPONS_FROM + i, menus.example(weapons.get(i), lang.raw("gui.arsenal.open")));
        }
        button(TREE_SLOT, Material.OAK_SAPLING, lang.raw("gui.family.tree"), lines(menus.mastery().settings().enabled()
                ? lang.raw("gui.family.tree_lore") : lang.raw("mastery.disabled"), menus.points(player, family)));
    }

    private void move(int slot, Move move, Moveset moves, int level) {

        String name = menus.text().name(move);
        List<Component> lore = new ArrayList<>(lines("&e" + menus.text().how(move)));
        AttackDef attack = null;
        switch (move) {
            case COMBO -> lore.addAll(steps(moves.light(), level));
            case DUAL -> lore.addAll(steps(moves.dual(), level));
            case GUARD -> {
                if (moves.guard() != null) {
                    lore.addAll(lines(menus.text().guard(moves.guard())));
                }
            }
            case RANGED -> {
                if (moves.ranged() != null) {
                    lore.addAll(lines(menus.text().ranged(moves.ranged())));
                }
            }
            default -> {
                attack = moves.special().get(AttackKind.valueOf(move.name()));
                if (attack != null) {
                    lore.addAll(lines("&7" + menus.text().attack(attack), attack.chargeTicks() <= 0 ? ""
                            : lang.raw("gui.family.charge", "seconds", seconds(attack.chargeTicks()), "damage",
                                    attack.chargeDamage()), attack.cooldown() <= 0 ? ""
                            : lang.raw("gui.family.cooldown", "seconds", seconds(attack.cooldown()))));
                }
            }
        }
        if (lore.size() == 1) {
            piece(slot, Material.GRAY_DYE, "absent", 1, "&8" + name, lines(lang.raw("gui.family.absent")));
        } else if (attack != null && !attack.unlockedAt(level)) {
            lore.addAll(lines(lang.raw("gui.family.locked", "level", attack.mastery())));
            piece(slot, Material.IRON_BARS, "locked", 1, "&7" + name, lore);
        } else {
            button(slot, ControlsMenu.icon(move), "&6" + name, lore);
        }
    }

    private List<Component> steps(List<AttackDef> combo, int level) {
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < combo.size(); i++) {
            AttackDef step = combo.get(i);
            // El primero sale siempre (Moveset.combo).
            String key = i == 0 || step.unlockedAt(level) ? "gui.family.step" : "gui.family.step_locked";
            out.add(text(lang.raw(key, "number", i + 1, "attack", menus.text().attack(step), "level", step.mastery())));
        }
        return out;
    }

    private static double seconds(int ticks) {
        return Math.round(ticks / 2.0) / 10.0;
    }

    @Override
    void click(int slot, InventoryClickEvent event) {
        if (slot == BACK_SLOT) {
            menus.families(player);
        } else if (slot == TREE_SLOT && menus.mastery().settings().enabled() && menus.family(family).isPresent()) {
            menus.tree(player, family);
        } else if (slot >= WEAPONS_FROM && slot < WEAPONS_FROM + weapons.size()) {
            menus.weapon(player, weapons.get(slot - WEAPONS_FROM).def().id(), this::open);
        }
    }
}
