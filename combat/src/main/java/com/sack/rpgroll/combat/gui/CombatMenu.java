package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Lo común de los menús de Combat: el fondo, el relleno y los botones pintados. */
abstract class CombatMenu extends InventoryGUI {

    protected final Menus menus;
    protected final LangManager lang;

    CombatMenu(Menus menus, Player player, String id, int size, Component title) {
        super(player, CombatMenus.title(id, title), size);
        this.menus = menus;
        this.lang = menus.lang();
    }

    @Override
    public final void build() {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            setItem(slot, CombatMenus.filler());
        }
        paint();
    }

    abstract void paint();

    abstract void click(int slot, InventoryClickEvent event);

    @Override
    public final void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        // Un doble clic llega además como dos clics normales.
        if (event.getClick().isMouseClick() && event.getClick() != ClickType.DOUBLE_CLICK) {
            click(event.getSlot(), event);
        }
    }

    /** Un botón que el fondo ya dibuja; {@code icon} se ve sin él. */
    void button(int slot, Material icon, String name, List<Component> lore) {
        setItem(slot, CombatMenus.button(Menus.label(ItemStack.of(icon), text(name), lore)));
    }

    /** Uno que cambia: con el paquete lleva el modelo {@code model}. */
    void piece(int slot, Material icon, String model, int amount, String name, List<Component> lore) {
        ItemStack item = Menus.label(ItemStack.of(icon, Math.clamp(amount, 1, icon.getMaxStackSize())), text(name), lore);
        setItem(slot, CombatMenus.model(item, model));
    }

    void show(int slot, ItemStack item, String name, List<Component> lore) {
        setItem(slot, Menus.label(item, text(name), lore));
    }

    void back(int slot) {
        button(slot, Material.ARROW, lang.raw("gui.back"), List.of());
    }

    static Component text(String line) {
        return ComponentUtils.parse(line);
    }

    /** Una descripción de varias líneas; las que vengan vacías no salen. */
    static List<Component> lines(String... lines) {
        List<Component> out = new ArrayList<>();
        Arrays.stream(lines).filter(l -> !l.isBlank()).flatMap(String::lines).forEach(l -> out.add(text(l)));
        return out;
    }

    /** Todas las líneas en gris: el color de una no pasa a la siguiente. */
    static String gray(String text) {
        return "&7" + text.replace("\n", "\n&7");
    }

    void sound(Sound sound, float pitch) {
        player.playSound(player, sound, SoundCategory.PLAYERS, 0.6f, pitch);
    }
}
