package com.sack.rpgroll.machines.core;

import com.sack.rpgroll.gui.MenuSkin;

import org.bukkit.inventory.ItemStack;

/**
 * Menús dibujados de las máquinas: el skin que registra el plugin con {@code menus.pack} de config.yml
 * ({@code auto} = los fondos del jar). La cantera y las máquinas de área pueden poner otro en el
 * {@code menu.pack} de su archivo.
 */
public final class MachineMenus {

    public static final String MODULE = "machines";

    private MachineMenus() {
    }

    public static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return skin().filler(Ui.filler());
    }
}
