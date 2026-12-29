package com.sack.rpgroll.vehicles.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.vehicles.vehicle.Marks;
import com.sack.rpgroll.vehicles.vehicle.Roller;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/** Qué pinta el rodillo y de qué color. */
public final class RollerMenu extends InventoryGUI {
    /** La primera de las marcas, que van en el orden de {@link Marks.Stamp}. */
    static final int FIRST = 10, ERASE = 21, COLOR = 23;

    private final Roller roller;
    private final LangManager lang;

    public RollerMenu(Player player, Roller roller, LangManager lang) {
        super(player, MenuSkin.get(VehicleMenu.MODULE).title("roller", lang.component("roller.title")), 27);
        this.roller = roller;
        this.lang = lang;
    }

    @Override public void build() {
        ItemStack held = player.getInventory().getItemInMainHand(), filler = MenuSkin.get(VehicleMenu.MODULE).filler(ItemBuilder.createFiller());
        for (int i = 0; i < inventory.getSize(); i++) setItem(i, filler);
        if (!Roller.is(held)) return;
        Marks.Stamp now = Roller.stamp(held);
        Marks.Paint paint = Roller.paint(held);
        for (Marks.Stamp s : Marks.Stamp.values()) {
            setItem(FIRST + s.ordinal(), button(paint.dye, "mark_" + key(s), "mark", s == now, "mark", lang.raw("roller.mark_" + key(s)), "width", s.width, "length", s.length, "dye", s.dye));
        }
        setItem(ERASE, button(Material.SPONGE, "mark_erase", "erase", now == null));
        setItem(COLOR, button(paint.dye, "paint_" + key(paint), "color", false, "color", lang.raw("roller.color_" + key(paint))));
    }

    private static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    private ItemStack button(Material type, String drawing, String key, boolean on, Object... pairs) {
        ItemStack i = VehicleMenu.drawn(drawing, new ItemBuilder(type).setName(lang.component("roller." + key + ".name", pairs)).setLore(lang.component("roller." + key + ".lore", pairs)).build());
        if (on) i.editMeta(m -> m.setEnchantmentGlintOverride(true));
        return i;
    }

    @Override public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ItemStack held = player.getInventory().getItemInMainHand();
        int slot = event.getRawSlot(), n = Marks.Stamp.values().length;
        if (!Roller.is(held) || !event.getClick().isLeftClick() && !event.getClick().isRightClick()) return;
        Marks.Paint paint = Roller.paint(held);
        if (slot == COLOR) {
            Marks.Paint[] all = Marks.Paint.values();
            roller.set(held, Roller.stamp(held), all[(paint.ordinal() + 1) % all.length]);
            build();
        } else if (slot == ERASE || slot >= FIRST && slot < FIRST + n) {
            roller.set(held, slot == ERASE ? null : Marks.Stamp.values()[slot - FIRST], paint);
            close();
        } else return;
        player.playSound(player, Sound.UI_BUTTON_CLICK, .4f, 1.3f);
    }
}
