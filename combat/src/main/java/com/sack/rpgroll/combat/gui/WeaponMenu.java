package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponDef;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Cómo se hace un arma. La base de una forja se puede pulsar; la administración se da el arma con Mayús + clic. */
final class WeaponMenu extends CombatMenu {

    static final String ID = "weapon";
    static final int SIZE = 45;
    static final int GRID_FROM = 10;
    static final int TEMPLATE_SLOT = 19;
    static final int BASE_SLOT = 20;
    static final int ADDITION_SLOT = 21;
    static final int STATION_SLOT = 23;
    static final int RESULT_SLOT = 25;
    static final int BACK_SLOT = 40;

    private final String weapon;
    private final Runnable back;
    private String base;

    WeaponMenu(Menus menus, Player player, String weapon, Runnable back) {
        super(menus, player, ID, SIZE, text(menus.catalog().get(weapon).map(w -> menus.lang().raw("gui.weapon.title",
                "weapon", w.def().displayName())).orElse(weapon)));
        this.weapon = weapon;
        this.back = back;
    }

    /** La casilla de la letra {@code column} de la fila {@code row}, con las recetas estrechas centradas. */
    static int grid(int row, int column, int width) {
        return GRID_FROM + row * 9 + column + (width == 1 ? 1 : 0);
    }

    @Override
    void paint() {
        back(BACK_SLOT);
        base = null;
        Weapon shown = menus.catalog().get(weapon).filter(w -> w.def().item() != null).orElse(null);
        if (shown == null) { // la quitó un reload con el menú abierto
            return;
        }
        WeaponDef.Item item = shown.def().item();
        setItem(RESULT_SLOT, menus.example(shown, player.hasPermission(Menus.GIVE) ? lang.raw("gui.weapon.give") : ""));
        if (item.craft() != null) {
            List<String> shape = item.craft().shape();
            for (int row = 0; row < shape.size(); row++) {
                for (int column = 0; column < shape.get(row).length(); column++) {
                    Material material = item.craft().keys().get(shape.get(row).charAt(column));
                    if (material != null) {
                        setItem(grid(row, column, shape.get(row).length()), ItemStack.of(material));
                    }
                }
            }
            show(STATION_SLOT, ItemStack.of(Material.CRAFTING_TABLE), lang.raw("gui.weapon.craft"), lines());
        } else if (item.forge() != null) {
            setItem(TEMPLATE_SLOT, ItemStack.of(item.forge().template()));
            setItem(ADDITION_SLOT, ItemStack.of(item.forge().addition()));
            menus.catalog().get(item.forge().base()).filter(w -> w.def().item() != null).ifPresent(w -> {
                base = w.def().id();
                setItem(BASE_SLOT, menus.example(w, lang.raw("gui.arsenal.open")));
            });
            show(STATION_SLOT, ItemStack.of(Material.SMITHING_TABLE), lang.raw("gui.weapon.forge"),
                    lines(lang.raw("gui.weapon.forge_lore")));
        } else {
            show(STATION_SLOT, ItemStack.of(Material.BARRIER), lang.raw("gui.weapon.no_recipe"), lines());
        }
    }

    @Override
    void click(int slot, InventoryClickEvent event) {
        if (slot == BACK_SLOT) {
            back.run();
        } else if (slot == BASE_SLOT && base != null) {
            menus.weapon(player, base, this::open);
        } else if (slot == RESULT_SLOT && event.isShiftClick() && player.hasPermission(Menus.GIVE)) {
            menus.catalog().get(weapon).filter(w -> w.def().item() != null).ifPresent(w -> {
                menus.items().give(player, w, 1);
                sound(Sound.ENTITY_ITEM_PICKUP, 1);
            });
        }
    }
}
