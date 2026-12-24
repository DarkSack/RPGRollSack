package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponCatalog;
import com.sack.rpgroll.combat.weapon.WeaponItems;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.lang.LangManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Lo que comparten los menús, y cómo se abre cada uno. Guardan ids y no familias ni armas: un {@code reload} con un menú
 * abierto lo deja con lo nuevo.
 *
 * @param active si Combat cuenta en el mundo y el modo de juego de ese jugador
 */
public record Menus(Supplier<Collection<Moveset>> families, WeaponCatalog catalog, WeaponResolver resolver,
        WeaponItems items, MasteryService mastery, LangManager lang, CombatText text, Predicate<Player> active) {

    static final String GIVE = "rpgcombat.admin.give";

    public void hub(Player player) {
        new HubMenu(this, player).open();
    }

    public void families(Player player) {
        new FamiliesMenu(this, player).open();
    }

    public void family(Player player, String family) {
        new FamilyMenu(this, player, family).open();
    }

    public void tree(Player player, String family) {
        new TreeMenu(this, player, family).open();
    }

    public void controls(Player player) {
        new ControlsMenu(this, player).open();
    }

    void arsenal(Player player) {
        new ArsenalMenu(this, player).open();
    }

    void weapon(Player player, String weapon, Runnable back) {
        new WeaponMenu(this, player, weapon, back).open();
    }

    Optional<Moveset> family(String id) {
        return families.get().stream().filter(f -> f.id().equals(id)).findFirst();
    }

    /** Las armas propias de Combat: las que tienen ítem. */
    List<Weapon> own() {
        return catalog.all().stream().filter(w -> w.def().item() != null).toList();
    }

    /** El ítem que representa a una familia: su primera arma normal, o el material con el que pelea. */
    ItemStack icon(Moveset family) {
        List<Weapon> weapons = catalog.all().stream().filter(w -> w.def().family().equals(family.id())).toList();
        return weapons.stream().filter(w -> w.def().item() != null && w.def().item().forge() == null).findFirst()
                .map(items::create)
                .orElseGet(() -> ItemStack.of(weapons.stream().flatMap(w -> w.def().materials().stream())
                        .filter(Material::isItem).min(Material::compareTo).orElse(Material.BLAZE_ROD)));
    }

    /** Un arma tal como sale de la mesa, con {@code hint} al final de su descripción. */
    ItemStack example(Weapon weapon, String hint) {
        ItemStack item = items.create(weapon);
        item.editMeta(meta -> {
            List<Component> lore = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
            CombatMenu.lines(hint).forEach(line -> lore.add(upright(line)));
            meta.lore(lore);
        });
        return item;
    }

    /** «Maestría: 4/30», o nada con las maestrías apagadas. */
    String level(Player player, String family) {
        return !mastery.settings().enabled() ? "" : lang.raw("gui.level", "level", mastery.level(player, family), "max",
                mastery.settings().curve().maxLevel());
    }

    /** Los puntos sin gastar, si los hay. */
    String points(Player player, String family) {
        int free = mastery.settings().enabled() ? mastery.freePoints(player, family) : 0;
        return free <= 0 ? "" : lang.raw("gui.points", "points", free);
    }

    /** El mismo ítem con otro nombre y otra descripción, y sin los números del juego. */
    static ItemStack label(ItemStack item, Component name, List<Component> lore) {
        item.editMeta(meta -> {
            meta.displayName(upright(name));
            meta.lore(lore.stream().map(Menus::upright).toList());
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }

    private static Component upright(Component line) {
        return line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
